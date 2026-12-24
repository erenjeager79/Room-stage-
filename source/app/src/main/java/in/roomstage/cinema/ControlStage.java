// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 3: the output stage that actually applies the owner's new controls to real samples.
 *
 * <p><b>The property this class is built around.</b> When the controls are neutral, {@link #process} returns
 * without writing a single sample — it does not multiply by one, it does not add zero, it returns. So at the
 * default the audio is <i>bit-identical</i>, not "identical to within rounding". That is the plan's rule for
 * Build 3, and {@code ControlStageTest} proves it by comparing raw float bit patterns, including negative zero.</p>
 *
 * <p><b>What it implements from {@code agents/PLAN-BUILDS.md}:</b></p>
 * <ul>
 * <li><b>3.2 S1 click-free control changes.</b> {@link #setTarget} starts a linear ramp of {@code clickFreeMs}
 *     towards the new gains instead of jumping. With {@code clickFreeMs} at 0 the ramp is instant, which is the
 *     shipped behaviour.</li>
 * <li><b>3.3 S3 left/right balance.</b> Applied per channel, attenuating the louder side so it can never push
 *     the output into the limiter.</li>
 * <li><b>3.8 S11 fade instead of cut when the effect stops.</b> {@link #beginStopFade} ramps to silence over
 *     {@code stopFadeMs} instead of stopping dead, and {@link #stopFadeDone} says when it has finished.</li>
 * <li><b>3.9 F8 safe start and maximum volume cap.</b> {@link #beginSafeStart} rises from silence over
 *     {@code safeStartMs}, and the cap limits the peak with a real, measured ceiling.</li>
 * </ul>
 *
 * <p><b>No allocation per block.</b> This runs on the audio thread. Every field is a primitive, nothing is
 * allocated in {@link #process}, and {@code check_fixes.py} asserts that — the owner's standing rule is
 * "no memory leaks".</p>
 *
 * <p><b>Safety.</b> The cap and the ramps can only ever <i>reduce</i> level. Nothing here can raise the peak
 * above what {@code MasterDynamics} already allowed, so peak protection and the numeric clamp are untouched.</p>
 */
public final class ControlStage {

 private static final int CHANNELS=2;

 private volatile UserControls controls=UserControls.neutral();

 // current gains, ramped towards the targets; 1.0 / 1.0 is neutral
 private float gainL=1f,gainR=1f;
 private float targetL=1f,targetR=1f;
 private float stepL=0f,stepR=0f;
 private int rampSamplesLeft=0;

 private float startGain=1f,startStep=0f;   // 3.9 safe-start rise
 private boolean startRamping=false;

 private float fadeGain=1f,fadeStep=0f;      // 3.8 stop fade
 private boolean fadingOut=false,fadeDone=false;

 public UserControls controls(){return controls;}

 /** Install a new set of controls. Ramps to them when 3.2 is on, jumps when it is off. */
 public void setTarget(UserControls c){
  if(c==null)c=UserControls.neutral();
  float[] b=c.balanceGains();
  targetL=b[0];targetR=b[1];
  int rampMs=c.clickFreeMs;
  if(rampMs<=0){gainL=targetL;gainR=targetR;rampSamplesLeft=0;stepL=0f;stepR=0f;}
  else{
   int samples=(int)(rampMs*48L);   // 48 kHz, and the ramp is counted in frames, not blocks
   rampSamplesLeft=Math.max(1,samples);
   stepL=(targetL-gainL)/rampSamplesLeft;
   stepR=(targetR-gainR)/rampSamplesLeft;
  }
  controls=c;
 }

 /** 3.9 F8: rise from silence over the configured time. Does nothing at all when safe start is off. */
 public void beginSafeStart(){
  int ms=controls.safeStartMs;
  if(ms<=0){startGain=1f;startRamping=false;startStep=0f;return;}
  int samples=Math.max(1,(int)(ms*48L));
  startGain=0f;startStep=1f/samples;startRamping=true;
 }

 /** 3.8 S11: fade to silence instead of cutting. Returns false when the fade is off, so the caller cuts as before. */
 public boolean beginStopFade(){
  int ms=controls.stopFadeMs;
  if(ms<=0){fadingOut=false;fadeDone=true;fadeGain=1f;fadeStep=0f;return false;}
  int samples=Math.max(1,(int)(ms*48L));
  fadeGain=1f;fadeStep=-1f/samples;fadingOut=true;fadeDone=false;
  return true;
 }

 /** True once a stop fade has reached silence, so the caller can stop the stream instead of cutting it. */
 public boolean stopFadeDone(){return fadeDone;}

 /** True while any ramp or fade is in motion. Used by the tests, and by the UI to show "settling". */
 public boolean settling(){return rampSamplesLeft>0||startRamping||fadingOut;}

 /** Back to neutral instantly, for a new session. */
 public void reset(){
  controls=UserControls.neutral();
  gainL=gainR=targetL=targetR=1f;stepL=stepR=0f;rampSamplesLeft=0;
  startGain=1f;startStep=0f;startRamping=false;
  fadeGain=1f;fadeStep=0f;fadingOut=false;fadeDone=false;
 }

 /**
  * Apply the controls to one interleaved stereo block, in place.
  *
  * <p><b>The neutral path returns immediately.</b> If nothing is turned on and no ramp is running, not one
  * sample is touched, so the shipped output is bit-identical. This is deliberate: multiplying by 1.0 would be
  * "equal", but not bit-identical for negative zero, and the owner's rule is bit-identical.</p>
  */
 public void process(float[] block,int length){
  if(block==null||length<=0)return;
  UserControls c=controls;
  // THE NEUTRAL FAST PATH. Nothing on, nothing moving: do not touch a single sample.
  if(gainL==1f&&gainR==1f&&targetL==1f&&targetR==1f&&rampSamplesLeft==0
     &&!startRamping&&startGain==1f&&!fadingOut&&fadeGain==1f&&!c.hasVolumeCap())return;

  float cap=c.hasVolumeCap()?c.volumeCapLinear():Float.MAX_VALUE;
  int frames=length/CHANNELS;
  for(int n=0;n<frames;n++){
   if(rampSamplesLeft>0){
    gainL+=stepL;gainR+=stepR;
    if(--rampSamplesLeft==0){gainL=targetL;gainR=targetR;}
   }
   if(startRamping){
    startGain+=startStep;
    if(startGain>=1f){startGain=1f;startRamping=false;}
   }
   if(fadingOut){
    fadeGain+=fadeStep;
    if(fadeGain<=0f){fadeGain=0f;fadingOut=false;fadeDone=true;}
   }
   float env=startGain*fadeGain;
   int i=2*n;
   float l=block[i]*gainL*env;
   float r=block[i+1]*gainR*env;
   // 3.9 the cap can only ever pull a peak DOWN; it can never raise anything
   if(l>cap)l=cap;else if(l<-cap)l=-cap;
   if(r>cap)r=cap;else if(r<-cap)r=-cap;
   block[i]=l;block[i+1]=r;
  }
 }
}
