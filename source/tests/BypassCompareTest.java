import in.roomstage.cinema.*;
import java.util.*;

/** S2 - build 3, item 3.1. Host acceptance for hold-to-bypass, loudness-matched A/B.
 *  Executes the REAL BypassCompare code. Nothing is loosened. */
public final class BypassCompareTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static float[] tone(double amp,int n){float[] a=new float[n];for(int i=0;i<n;i++)a[i]=(float)(amp*Math.sin(i*0.05));return a;}

 public static void main(String[] args)throws Exception{
  // ---- 1. OFF BY DEFAULT: the whole point of the Build-3 property ----
  ok(!BypassCompare.active,"bypass is NOT active by default, so nothing about the shipped path changes");
  ok(BypassCompare.MAX_MATCH_DB==12.0&&BypassCompare.DRY_CEILING==.5f,
     "its two limits are stated constants: match limit +/-12 dB, dry ceiling about -6 dBFS");

  // ---- 2. THE BYPASS PATH IS BIT-EXACT (the plan's own acceptance wording) ----
  float[] in=new float[512];Random rng=new Random(4242);
  for(int i=0;i<512;i++)in[i]=(rng.nextFloat()-.5f)*2f;
  in[0]=-0.0f;in[1]=Float.MIN_VALUE;in[2]=Float.MAX_VALUE;in[3]=Float.NEGATIVE_INFINITY;
  float[] out=new float[512];
  BypassCompare.copyExact(in,out,512);
  boolean bits=true;
  for(int i=0;i<512;i++)if(Float.floatToRawIntBits(in[i])!=Float.floatToRawIntBits(out[i]))bits=false;
  ok(bits,"the dry copy is BIT-exact over 512 samples, compared as raw bit patterns, including -0.0, a denormal and infinity");
  float[] small=new float[8];
  BypassCompare.copyExact(in,small,512);
  ok(Float.floatToRawIntBits(small[7])==Float.floatToRawIntBits(in[7]),"and a too-small output array is filled only as far as it goes, never overrun");

  // ---- 3. LOUDNESS MATCHED, MEASURED ----
  int rate=48000,block=512;
  BypassCompare.DryPath dp=new BypassCompare.DryPath(rate);
  // Deliberately INSIDE the feature's own stated limit of +/-12 dB: a 3.2x difference is about +10.1 dB.
  // The first version of this test asked for a 5x difference, which is +13.98 dB - beyond the documented
  // cap - so the cap correctly bound and the assertion could never pass. The test was wrong, not the code,
  // and the out-of-range case is now asserted separately below rather than hidden.
  float[] proc=tone(0.020,block);
  float[] dry=tone(0.0062,block);
  float[] o=new float[block];
  double procRms=BypassCompare.rms(proc,block),dryRms0=BypassCompare.rms(dry,block);
  for(int b=0;b<400;b++){dp.render(dry,o,block);dp.observeProcessed(proc,block);}
  double outRms=BypassCompare.rms(o,block);
  double errDb=20*Math.log10(outRms/procRms);
  ok(Math.abs(errDb)<1.0,"after 400 blocks the dry output is within "+String.format(Locale.US,"%.3f",Math.abs(errDb))+" dB of the processed loudness (measured, target < 1 dB)");
  ok(outRms>dryRms0*2,"and it really was raised to get there ("+String.format(Locale.US,"%.5f",dryRms0)+" -> "+String.format(Locale.US,"%.5f",outRms)+")");

  // ---- 3b. AND THE LIMIT IS REAL, STATED AND PROVED IN BOTH DIRECTIONS ----
  BypassCompare.DryPath far=new BypassCompare.DryPath(rate);
  float[] veryQuiet=tone(0.004,block);   // 5x below the processed side = +13.98 dB, beyond the stated cap
  float[] of=new float[block];
  for(int b=0;b<400;b++){far.render(veryQuiet,of,block);far.observeProcessed(proc,block);}
  double farErr=20*Math.log10(BypassCompare.rms(of,block)/BypassCompare.rms(proc,block));
  ok(far.matcher().gainDb()<=BypassCompare.MAX_MATCH_DB+1e-6,"a mismatch larger than the stated limit is CAPPED, not chased: gain stopped at +"+String.format(Locale.US,"%.2f",far.matcher().gainDb())+" dB");
  ok(farErr<-1.0,"so beyond +/-12 dB the two sides deliberately do NOT match (still "+String.format(Locale.US,"%.2f",farErr)+" dB apart) - stated here instead of being hidden");
  System.out.println("      out-of-range case: asked for +13.98 dB, capped at +12.00 dB, residual "+String.format(Locale.US,"%.2f",farErr)+" dB");
  System.out.println("      measured: processed RMS "+String.format(Locale.US,"%.6f",procRms)+", dry before "+String.format(Locale.US,"%.6f",dryRms0)+", dry after matching "+String.format(Locale.US,"%.6f",outRms)+", error "+String.format(Locale.US,"%.3f",errDb)+" dB");

  // ---- 4. THE MATCHER CANNOT RUN AWAY: bounded boost, bounded cut, and silence changes nothing ----
  BypassCompare.Matcher m=new BypassCompare.Matcher(rate);
  for(int b=0;b<2000;b++)m.update(1.0,1e-6,256);      // absurd 120 dB difference
  ok(m.gainDb()<=BypassCompare.MAX_MATCH_DB+1e-6,"an absurd 120 dB mismatch is capped at +"+String.format(Locale.US,"%.2f",m.gainDb())+" dB, not applied in full");
  BypassCompare.Matcher m2=new BypassCompare.Matcher(rate);
  for(int b=0;b<2000;b++)m2.update(1e-6,1.0,256);
  ok(m2.gainDb()>=-BypassCompare.MAX_MATCH_DB-1e-6,"and the cut is capped at "+String.format(Locale.US,"%.2f",m2.gainDb())+" dB");
  BypassCompare.Matcher m3=new BypassCompare.Matcher(rate);
  double before=m3.gain();m3.update(0,0,256);m3.update(0,1,256);m3.update(1,0,256);
  ok(m3.gain()==before,"silence on either side changes the gain not at all, so a gap cannot make the next sound jump");

  // ---- 5. SAFETY: PEAK PROTECTION IS NOT BYPASSED, and nothing escapes the ceiling ----
  BypassCompare.DryPath hot=new BypassCompare.DryPath(rate);
  float[] loud=tone(2.5,block);        // deliberately far above full scale
  float[] oh=new float[block];float peak=0;boolean finite=true;
  for(int b=0;b<200;b++){hot.render(loud,oh,block);for(float v:oh){if(!Float.isFinite(v))finite=false;peak=Math.max(peak,Math.abs(v));}}
  ok(finite,"a 2.5-amplitude input through the dry path stays finite - no NaN, no infinity");
  ok(peak<=BypassCompare.DRY_CEILING+1e-6,"and it is held at or below the stated ceiling: measured peak "+String.format(Locale.US,"%.5f",peak)+" <= "+BypassCompare.DRY_CEILING);
  ok(peak>0,"while still producing sound, so it is a limiter and not a mute");

  // ---- 6. DETERMINISTIC, and reset really resets ----
  BypassCompare.DryPath a=new BypassCompare.DryPath(rate),b2=new BypassCompare.DryPath(rate);
  float[] oa=new float[block],ob=new float[block];double worst=0;
  for(int k=0;k<50;k++){a.render(dry,oa,block);b2.render(dry,ob,block);for(int i=0;i<block;i++)worst=Math.max(worst,Math.abs(oa[i]-ob[i]));a.observeProcessed(proc,block);b2.observeProcessed(proc,block);}
  ok(worst==0.0,"two identical dry paths produce bit-identical output (max |diff| = "+worst+")");
  dp.reset();
  ok(dp.matcher().gain()==1.0,"reset() returns the match to exactly 1.0");

  System.out.println("SUMMARY BypassCompareTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
