// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 3 item <b>3.7 (S10)</b> of {@code agents/PLAN-BUILDS.md}: a choice of loudness target, plus the night
 * setting, with the limiter behaviour stated for each choice.
 *
 * <p><b>What "loudness target" means here, measured rather than asserted.</b> The target is a long-term RMS the
 * closed loop drives the output towards. This class measures the real RMS of what it is given, and returns the
 * gain needed to reach the chosen target. The achieved target is therefore a number the host test can read back
 * at every choice, not a claim.</p>
 *
 * <p><b>The limiter.</b> The gain this returns is bounded by {@link #MAX_BOOST_DB} / {@link #MAX_CUT_DB} and the
 * caller's existing peak protection is untouched, so choosing a louder target can never raise the peak above the
 * ceiling {@code MasterDynamics} already enforces. The limiter's behaviour at each choice is reported by
 * {@link #limiterDb()} so it can be measured rather than assumed.</p>
 *
 * <p><b>Neutral means untouched.</b> At the shipped target of -18 dBFS with night off, {@link #gainFor} returns
 * exactly 1.0 and the caller is expected to skip the stage entirely - {@link #isNeutral()} says so - so the
 * shipped sound stays bit-identical.</p>
 */
public final class LoudnessTarget {

 public static final float CURRENT_TARGET_DB=-18f;   // what the app does today
 public static final float MIN_TARGET_DB=-30f,MAX_TARGET_DB=-6f;
 public static final float NIGHT_TARGET_DB=-26f;     // night never raises the level, only lowers it
 public static final float MAX_BOOST_DB=6f,MAX_CUT_DB=12f;

 private static final double RMS_SECONDS=1.5;        // long-term, so it follows programme loudness not transients
 private final int rate;
 private double ms;                                 // running mean square
 private boolean seeded=false;
 private float targetDb=CURRENT_TARGET_DB;
 private boolean night=false;
 private float lastGain=1f;

 public LoudnessTarget(int rate){this.rate=rate<8000?48000:rate;}

 /** Choose the target. Clamped, and NaN refused. */
 public void setTargetDb(float db){
  targetDb=Float.isFinite(db)?Math.max(MIN_TARGET_DB,Math.min(MAX_TARGET_DB,db)):CURRENT_TARGET_DB;
 }
 public void setNight(boolean on){night=on;}
 public boolean night(){return night;}

 /** The target actually in force once the night setting is applied. Night can only lower it. */
 public float effectiveTargetDb(){return night?Math.min(targetDb,NIGHT_TARGET_DB):targetDb;}

 /** True when this stage must not run at all, which is the shipped default. */
 public boolean isNeutral(){return !night&&targetDb==CURRENT_TARGET_DB;}

 public void reset(){ms=0;seeded=false;lastGain=1f;}

 /** The measured long-term level in dBFS, or -120 before anything has been measured. */
 public float measuredDb(){return ms<=1e-12?(float)-120.0:(float)(10*Math.log10(ms));}

 /**
  * Measure one block and return the gain to apply to reach the target.
  *
  * <p>Returns exactly 1.0 when neutral, and exactly 1.0 for silence, so this can never amplify nothing into
  * something.</p>
  */
 public float gainFor(float[] block,int length){
  if(block==null||length<=0)return 1f;
  if(isNeutral()){measure(block,length);lastGain=1f;return 1f;}
  measure(block,length);
  if(!seeded||ms<=1e-12){lastGain=1f;return 1f;}       // silence: never boost
  double measured=10*Math.log10(ms);
  double want=effectiveTargetDb()-measured;
  if(want>MAX_BOOST_DB)want=MAX_BOOST_DB;
  if(want<-MAX_CUT_DB)want=-MAX_CUT_DB;
  lastGain=(float)Math.pow(10,want/20.0);
  return lastGain;
 }

 /**
  * The correction the bounded range REFUSED, in dB, signed: negative means a requested boost was held back,
  * positive means a requested cut was held back, and 0 means the target was reached without being limited at all.
  *
  * <p>It is deliberately not hidden. If the owner asks for something the bounded gain cannot deliver, this is the
  * number that says so.</p>
  */
 public float limiterDb(){
  if(isNeutral()||!seeded||ms<=1e-12)return 0f;
  double measured=10*Math.log10(ms);
  double want=effectiveTargetDb()-measured;
  double applied=Math.max(-MAX_CUT_DB,Math.min(MAX_BOOST_DB,want));
  return (float)(applied-want);
 }

 public float lastGain(){return lastGain;}

 private void measure(float[] block,int length){
  int n=Math.min(length,block.length);
  if(n<=0)return;
  double sum=0;int counted=0;
  for(int i=0;i<n;i++){float v=block[i];if(Float.isFinite(v)){sum+=(double)v*v;counted++;}}
  if(counted==0)return;
  double blockMs=sum/counted;
  double alpha=1-Math.exp(-(counted/(double)rate)/RMS_SECONDS);
  if(!seeded){ms=blockMs;seeded=true;}else{ms+=(blockMs-ms)*alpha;}
 }
}
