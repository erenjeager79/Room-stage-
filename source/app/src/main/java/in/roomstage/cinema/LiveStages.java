// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 3: the owner's new controls, applied to the <b>live sample path</b>.
 *
 * <p><b>This is the class that closes the last gap in Build 3.</b> Until now 3.2 click-free fades, 3.3 left/right
 * balance, 3.5 the selectable bass split, 3.7 the loudness target and night setting, 3.8 the fade instead of a cut on
 * stop and 3.9 safe start plus the maximum volume cap were built, tested and measured but never reached the audio.
 * They reach it here.</p>
 *
 * <p><b>The guarantee, and how it is kept.</b> {@link #process} returns immediately, without reading or writing a
 * single sample, when every control is at its default. Not "multiplies by one" - returns. So with nothing turned on
 * the output is <i>bit-identical</i> to what the app produced before this class existed, and that is proved as a
 * number by {@code SamplePathFingerprint}, which hashes the real renderer output with this stage inserted and
 * requires the hash to equal the frozen shipped-sound hash exactly.</p>
 *
 * <p><b>Safety (prompt section 0).</b> Nothing here can raise a peak. The volume cap only ever pulls a peak down,
 * the safe-start rise and the stop fade only ever reduce level, the balance control attenuates rather than boosts,
 * and the loudness stage's gain is bounded and never amplifies silence. Peak protection, the numeric clamp, silence
 * behaviour and the headphone-disconnect stop are untouched by this file.</p>
 *
 * <p><b>No allocation on the audio thread</b> - the owner's standing rule is "no memory leaks".</p>
 */
public final class LiveStages {

 private final ControlStage controls=new ControlStage();
 private final BassSplit bass=new BassSplit();
 private final LoudnessTarget target;
 private final Crossfeed crossfeed=new Crossfeed();
 private volatile UserControls applied=UserControls.neutral();

 public LiveStages(int rate){target=new LoudnessTarget(rate);}

 /** Install the owner's controls. Safe to call from the UI thread while audio is running. */
 public void set(UserControls c){
  if(c==null)c=UserControls.neutral();
  applied=c;
  controls.setTarget(c);
  bass.setSplit(c.bassSplitHz);
  bass.setLevelDb(c.bassDb);
  target.setTargetDb(c.loudnessTargetDb);
  target.setNight(c.nightMode);
  crossfeed.setAmount(c.crossfeed);
 }

 public UserControls applied(){return applied;}

 /**
  * True when nothing at all needs to be done to the samples. This is the shipped default, and it is the condition
  * under which {@link #process} must not touch a single sample.
  */
 public boolean isNeutral(){
  return applied.isNeutral()&&!bass.isActive()&&!controls.settling()&&!crossfeed.isActive();
 }

 /** 3.9 F8: begin the quiet rise at the start of playback. Does nothing when safe start is off. */
 public void beginSafeStart(){controls.beginSafeStart();}

 /**
  * 3.8 S11: fade to silence instead of cutting when playback ends.
  *
  * @return true when a fade is running, so the caller knows to let it finish rather than cutting immediately
  */
 public boolean beginStopFade(){return controls.beginStopFade();}

 /** True once a stop fade has reached silence, so the caller can stop instead of cutting. */
 public boolean stopFadeDone(){return controls.stopFadeDone();}

 public void reset(){controls.reset();bass.reset();target.reset();applied=UserControls.neutral();}

 /** The measured long-term level in dBFS, for the diagnostics screen. */
 public float measuredDb(){return target.measuredDb();}
 /** The correction the bounded loudness range had to refuse, in dB, signed. 0 = not limited. */
 public float limiterDb(){return target.limiterDb();}

 /**
  * Apply the owner's controls to one interleaved stereo block, in place.
  *
  * <p><b>THE NEUTRAL FAST PATH IS THE WHOLE POINT.</b> With every control at its default this returns without
  * touching one sample, so the shipped sound is bit-identical - not close, identical, including negative zero.</p>
  */
 public void process(float[] out,int length){
  if(out==null||length<=0)return;
  if(isNeutral())return;                 // the shipped sound, untouched, bit for bit
  if(bass.isActive())bass.process(out,length);
  float g=target.gainFor(out,length);
  if(g!=1f){
   int n=Math.min(length,out.length);
   for(int i=0;i<n;i++)out[i]=out[i]*g;  // only ever runs when the gain is genuinely not unity
  }
  if(crossfeed.isActive())crossfeed.process(out,length);
  controls.process(out,length);
 }
}
