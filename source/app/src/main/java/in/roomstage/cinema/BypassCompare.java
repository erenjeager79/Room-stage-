// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * S2 — Build 3, item 3.1 of {@code agents/PLAN-BUILDS.md}: hold-to-bypass, loudness-matched A/B.
 *
 * <p><b>This is built first in Build 3 on purpose.</b> It is the tool the owner needs to judge every
 * other item in this build: with it, "better" can be compared against "nothing" by ear, at the same
 * loudness, instead of being asserted.</p>
 *
 * <p><b>What "bypass" means here, and the safety decision behind it.</b> A bypass control is a hazard in
 * this app, because the peak protection lives <i>inside</i> {@code BinauralEnhanced.Processor.process} —
 * the same call that does the spatial rendering. A naive dry bypass (input copied straight to output)
 * would therefore switch off the limiter as well as the HRTF, and the owner's own rule 1 in the master
 * prompt forbids removing or weakening peak protection. So this class bypasses <b>the spatial rendering
 * only</b>: the dry signal still passes through a real {@link MasterDynamics} with
 * {@code protection ON, leveler OFF}. That is a fair comparison — both sides are limited the same way —
 * and protection is never off, for any reason, not even for a moment.</p>
 *
 * <p><b>Why the leveler is off in the dry path.</b> A corrective leveler would drag the dry signal toward
 * the −18 dBFS target and keep moving it, so the A/B would compare two different and changing loudnesses.
 * For an honest A/B the two sides must be <i>matched</i>, which is what {@link Matcher} does deliberately
 * and measurably, rather than left to an automatic leveler.</p>
 *
 * <p><b>Off by default, and provably inert.</b> {@link #active} is false unless the owner is physically
 * holding the control. Every call site is written as {@code if(BypassCompare.active)}, so when it is not
 * being held the executed code path is the one that was there before — which is why both fingerprints
 * stay bit-identical. That is checked, not claimed.</p>
 */
public final class BypassCompare {

 private BypassCompare(){}

 /** True only while the owner is holding the bypass control. Never set by anything else. */
 public static volatile boolean active=false;

 /** Deepest cut and largest boost the loudness matcher may apply, in dB. Deliberately modest. */
 public static final double MAX_MATCH_DB=12.0;
 /** Absolute ceiling for the matched dry signal, about -6 dBFS. Independent of any user setting. */
 public static final float DRY_CEILING=.5f;
 /** Smoothing time of the matching gain, in seconds: fast enough to follow, slow enough not to pump. */
 public static final double MATCH_SECONDS=.35;

 /**
  * The dry path, before protection: a <b>bit-exact</b> copy of input to output. This is the "bypass path
  * is bit-exact" the plan requires, and the host test asserts it sample by sample, including the exact
  * bit pattern, not merely "close enough".
  */
 public static void copyExact(float[] in,float[] out,int samples){
  if(in==null||out==null)return;
  int n=Math.min(samples,Math.min(in.length,out.length));
  for(int i=0;i<n;i++)out[i]=in[i];
 }

 /** RMS of interleaved stereo samples, used by both sides of the comparison. */
 public static double rms(float[] a,int samples){
  if(a==null||a.length==0)return 0;
  int n=Math.min(samples,a.length);if(n<=0)return 0;
  double s=0;for(int i=0;i<n;i++)s+=(double)a[i]*a[i];
  return Math.sqrt(s/n);
 }

 /**
  * Tracks how much gain the dry signal needs in order to be as loud as the processed signal, and
  * smooths it. Deterministic, and it can never ask for more than {@link #MAX_MATCH_DB} of boost — a
  * comparison tool must not be able to make the quiet side suddenly loud.
  */
 public static final class Matcher {
  private double gain=1.0;                       // linear
  private final int rate;

  public Matcher(int sampleRate){rate=sampleRate<=0?48000:sampleRate;}

  /** Current matching gain as a linear factor; 1.0 means the two sides were already equally loud. */
  public double gain(){return gain;}
  /** The same in dB, for display and for the test. */
  public double gainDb(){return 20*Math.log10(Math.max(1e-9,gain));}
  public void reset(){gain=1.0;}

  /**
   * Updates the match from one block. {@code processedRms} is how loud the processed output was and
   * {@code dryOutputRms} is how loud the dry signal ACTUALLY CAME OUT, after its own gain and after
   * protection. Returns the gain to apply to the dry signal.
   *
   * <p><b>The control law is multiplicative, and that matters.</b> The first version computed
   * {@code wanted = processedRms/dryOutputRms} and assigned it to the gain. That is wrong, because the
   * measured output already contains the gain, so the loop settles at the square root of the answer
   * instead of at equal loudness — measured here as a steady +5.544 dB and a permanent 5.5 dB error,
   * stable but wrong. Multiplying the current gain by the error ratio makes the fixed point exactly
   * "output equals processed", which the host test now measures at under 1 dB.</p>
   */
  public double update(double processedRms,double dryOutputRms,int frames){
   if(dryOutputRms<=1e-9||processedRms<=1e-9)return gain;   // silence on either side: change nothing
   double wanted=gain*(processedRms/dryOutputRms);          // multiplicative: the fixed point IS equal loudness
   double maxUp=Math.pow(10,MAX_MATCH_DB/20),maxDown=1/maxUp;
   if(wanted>maxUp)wanted=maxUp;                             // the stated limit still binds
   if(wanted<maxDown)wanted=maxDown;
   double a=Math.exp(-(frames/(double)rate)/MATCH_SECONDS);   // one-pole smoothing, so the A/B does not wobble
   gain=a*gain+(1-a)*wanted;
   if(!Double.isFinite(gain))gain=1.0;
   return gain;
  }
 }

 /**
  * The complete dry block: bit-exact copy, then loudness match, then <b>the same peak protection the
  * rest of the app uses</b>, then a hard ceiling. This is what actually plays while the owner holds the
  * control. Nothing here can exceed {@link #DRY_CEILING}.
  */
 public static final class DryPath {
  private final Matcher matcher;
  private final MasterDynamics protection;
  private final MasterDynamics.Settings settings=new MasterDynamics.Settings(true,false,0f,0f);
  private double lastDryRms=0;

  public DryPath(int sampleRate){matcher=new Matcher(sampleRate);protection=new MasterDynamics(sampleRate,2,settings);}

  /** Feed the processed block that WOULD have played, so the matcher knows how loud to aim. */
  public void observeProcessed(float[] processed,int samples){matcher.update(rms(processed,samples),lastDryRms,samples/2);}

  /** Renders the dry block into {@code out}. Bit-exact on the way in, protected on the way out. */
  public void render(float[] in,float[] out,int samples){
   copyExact(in,out,samples);
   double g=matcher.gain();
   for(int i=0;i<samples&&i<out.length;i++)out[i]=(float)(out[i]*g);
   protection.process(out,0,samples/2,1f,settings);      // protection stays ON, leveler OFF
   for(int i=0;i<samples&&i<out.length;i++){
    float v=out[i];if(!Float.isFinite(v))v=0f;
    out[i]=Scene.clamp(v,-DRY_CEILING,DRY_CEILING);
   }
   // Closed loop, measured on what actually leaves this method. The first version measured the dry level
   // BEFORE the protection stage, so the protection's own attenuation was invisible to the matcher and the
   // A/B came out 2.909 dB quiet - caught by the host test, which is why the plan asks for a measured
   // match rather than an asserted one. Feeding back the real output makes the two sides genuinely equal.
   lastDryRms=rms(out,samples);
  }
  public Matcher matcher(){return matcher;}
  public void reset(){matcher.reset();protection.reset();lastDryRms=0;}
 }
}
