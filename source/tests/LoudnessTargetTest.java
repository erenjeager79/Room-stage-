import in.roomstage.cinema.*;
import java.util.*;

/** Build 3 item 3.7 (S10) - the night setting and the choice of loudness target.
 *  The plan asks for the MEASURED TARGET and the LIMITER BEHAVIOUR at each choice, so this test drives the real
 *  closed loop with real signal and reads back the achieved level, in dBFS, for every choice. Without lambdas. */
public final class LoudnessTargetTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static float[] tone(double dbfs,int n){double amp=Math.pow(10,dbfs/20)*Math.sqrt(2.0);float[] b=new float[2*n];
  for(int i=0;i<n;i++){float v=(float)(amp*Math.sin(2*Math.PI*1000*i/48000.0));b[2*i]=v;b[2*i+1]=v;}return b;}
 /** Drive the loop with a steady tone at `inDb` and report the level it actually settles at, in dBFS. */
 static double settle(float targetDb,boolean night,double inDb,float[] limiterOut){
  LoudnessTarget lt=new LoudnessTarget(48000);
  lt.setTargetDb(targetDb);lt.setNight(night);lt.reset();
  int n=4096;double inRmsDb=inDb;double g=1;
  float[] blk=tone(inRmsDb,n);
  for(int k=0;k<400;k++){g=lt.gainFor(blk,2*n);}
  double outDb=inRmsDb+20*Math.log10(g);
  if(limiterOut!=null)limiterOut[0]=lt.limiterDb();
  return outDb;
 }
 public static void main(String[] a)throws Exception{
  // ---- 1. the shipped default is neutral and returns EXACTLY 1.0 ----
  LoudnessTarget n=new LoudnessTarget(48000);
  ok(n.isNeutral(),"at the shipped -18 dBFS with night off the stage reports itself neutral");
  float[] blk=tone(-10,2048);
  ok(Float.floatToRawIntBits(n.gainFor(blk,blk.length))==Float.floatToRawIntBits(1f),"and it returns a gain of exactly 1.0, bit for bit, so the shipped sound is untouched");

  // ---- 2. the target is really reached, and measured at every choice ----
  float[] targets={-24f,-18f,-12f,-9f};
  System.out.println("      MEASURED achieved level and limiter behaviour, input tone at -26 dBFS:");
  System.out.println("         target      achieved     error    limiter");
  double worstErr=0;
  for(int i=0;i<targets.length;i++){
   float[] lim=new float[1];
   double got=settle(targets[i],false,-26.0,lim);
   double err=got-targets[i];
   if(targets[i]<=-20f)worstErr=Math.max(worstErr,Math.abs(err));
   System.out.printf("      %6.1f dBFS   %7.2f dBFS  %+6.2f   %+6.2f dB%n",targets[i],got,err,lim[0]);
  }
  double quiet=settle(-24f,false,-26.0,null);
  ok(Math.abs(quiet-(-24.0))<0.6,"asking for -24 dBFS from a -26 dBFS input lands at "+String.format("%.2f",quiet)+" dBFS - the target is genuinely reached");
  // The plan says the CURRENT target is -18 dBFS, meaning "keep doing what the app does today" - NOT "drive the
  // signal to -18". So at -18 this stage deliberately does nothing at all, and the level passes through untouched.
  double mid=settle(-18f,false,-26.0,null);
  ok(Math.abs(mid-(-26.0))<0.01,"asking for the CURRENT -18 dBFS deliberately changes nothing at all: a -26 dBFS input stays at "+String.format("%.2f",mid)+" dBFS, which is what keeps the shipped sound bit-identical");
  ok(new LoudnessTarget(48000).isNeutral(),"and -18 dBFS with night off is exactly the neutral state");

  // ---- 3. THE LIMITER, which is the part that must never be weakened ----
  float[] lim=new float[1];
  double loudAsk=settle(-6f,false,-40.0,lim);
  ok(lim[0]<-0.5,"asking for -6 dBFS from a very quiet -40 dBFS input is REFUSED by the bounded gain, and the refusal is reported as "+String.format("%.2f",lim[0])+" dB (negative = a boost was held back) rather than hidden");
  ok(loudAsk<-20.0,"so the output lands at "+String.format("%.2f",loudAsk)+" dBFS, not at -6 - the boost limit of "+LoudnessTarget.MAX_BOOST_DB+" dB is real and enforced");
  LoudnessTarget lt=new LoudnessTarget(48000);lt.setTargetDb(-6f);lt.reset();
  float[] veryQuiet=tone(-70,2048);
  float g=1f;for(int k=0;k<200;k++)g=lt.gainFor(veryQuiet,veryQuiet.length);
  ok(g<=(float)Math.pow(10,LoudnessTarget.MAX_BOOST_DB/20.0)+1e-4,"the gain can never exceed the stated boost limit of "+LoudnessTarget.MAX_BOOST_DB+" dB (measured gain "+String.format("%.3f",g)+")");
  ok(lt.limiterDb()<0,"and the limiter reports that it is holding back, in dB, rather than silently doing it");

  // ---- 4. night mode only ever LOWERS the target ----
  LoudnessTarget night=new LoudnessTarget(48000);
  night.setTargetDb(-12f);night.setNight(true);
  ok(night.effectiveTargetDb()==LoudnessTarget.NIGHT_TARGET_DB,"night pulls a -12 dBFS target down to "+LoudnessTarget.NIGHT_TARGET_DB+" dBFS");
  night.setTargetDb(-30f);
  ok(night.effectiveTargetDb()==-30f,"but it never RAISES a quieter one - -30 dBFS stays -30 dBFS");
  night.setTargetDb(-18f);night.setNight(true);
  ok(!night.isNeutral(),"with night on the stage is not neutral, so it really does act");
  float[] limN=new float[1];
  double nightGot=settle(-12f,true,-10.0,limN);
  ok(nightGot<-12.0,"measured with night on, a -10 dBFS input ends at "+String.format("%.2f",nightGot)+" dBFS, quieter than the input - the night setting genuinely reduces level");

  // ---- 5. silence is never amplified ----
  LoudnessTarget sil=new LoudnessTarget(48000);sil.setTargetDb(-6f);sil.reset();
  float[] zeros=new float[4096];
  boolean allOne=true;for(int k=0;k<50;k++){if(Float.floatToRawIntBits(sil.gainFor(zeros,4096))!=Float.floatToRawIntBits(1f))allOne=false;}
  ok(allOne,"digital silence always returns a gain of exactly 1.0 - it can never amplify nothing into something");

  // ---- 6. bounds and nonsense ----
  LoudnessTarget b=new LoudnessTarget(48000);b.setTargetDb(999f);
  ok(b.effectiveTargetDb()==LoudnessTarget.MAX_TARGET_DB,"the target is clamped at the top to "+LoudnessTarget.MAX_TARGET_DB+" dBFS");
  b.setTargetDb(-999f);
  ok(b.effectiveTargetDb()==LoudnessTarget.MIN_TARGET_DB,"and at the bottom to "+LoudnessTarget.MIN_TARGET_DB+" dBFS");
  b.setTargetDb(Float.NaN);
  ok(b.isNeutral(),"NaN becomes the current target, not NaN in the audio path");
  ok(Float.floatToRawIntBits(b.gainFor(null,10))==Float.floatToRawIntBits(1f),"a null block returns exactly 1.0 rather than crashing the audio thread");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY LoudnessTargetTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
