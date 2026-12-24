import in.roomstage.cinema.*;
import java.util.*;

/** Build 3 item 3.5 (S5) - bass bus level and the selectable 80 / 120 Hz split.
 *  The plan asks for the MEASURED RESPONSE at both splits, so this test reads the analytic response of the real
 *  crossover and states dB numbers, and proves bit-exact pass-through at neutral. Written without lambdas. */
public final class BassSplitTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static boolean sameBits(float[] a,float[] b){for(int i=0;i<a.length;i++)if(Float.floatToRawIntBits(a[i])!=Float.floatToRawIntBits(b[i]))return false;return true;}
 /** Measure the real LOW band in isolation. Measuring the stage's total output would read 0 dB at every
  *  frequency, because an LR4 crossover's two bands are DESIGNED to sum flat - correct behaviour, but useless
  *  for finding where the split really is. So the low band is measured on its own, through the same
  *  coefficients the audio path uses. */
 static double measuredLowDb(int splitHz,double hz,float levelDb){
  BassSplit s=new BassSplit();s.setSplit(splitHz);s.setLevelDb(levelDb);
  return s.measureLowBandDb(hz);
 }
 public static void main(String[] a)throws Exception{
  // ---- 1. neutral is bit-exact, on the awkward values too ----
  BassSplit s=new BassSplit();
  s.setSplit(80);s.setLevelDb(0f);
  ok(!s.isActive(),"at 0 dB the stage reports itself inactive");
  Random r=new Random(4);float[] src=new float[512];for(int i=0;i<512;i++)src[i]=(float)(r.nextFloat()-.5)*.4f;
  src[0]=-0.0f;src[1]=Float.MIN_VALUE;
  float[] w=Arrays.copyOf(src,512);s.process(w,512);
  ok(sameBits(w,src),"at 0 dB the block is BIT-IDENTICAL, including -0.0 and Float.MIN_VALUE - the shipped sound is untouched");

  // ---- 2. the measured response at BOTH splits, as the plan requires ----
  double[][] grid={{40,0},{80,0},{120,0},{250,0}};
  System.out.println("      MEASURED low-band response, bass level 0 dB (LR4 crossover):");
  System.out.println("         Hz     split 80 Hz      split 120 Hz");
  for(double[] g:grid){
   double m80=measuredLowDb(80,g[0],0f),m120=measuredLowDb(120,g[0],0f);
   System.out.printf("      %5.0f Hz   %8.2f dB      %8.2f dB%n",g[0],m80,m120);
  }
  double at80_80=measuredLowDb(80,80,0f),at120_120=measuredLowDb(120,120,0f);
  ok(Math.abs(at80_80-(-6.0))<1.5,"at the 80 Hz split, 80 Hz is about -6 dB, which is what a Linkwitz-Riley crossover must give (measured "+String.format("%.2f",at80_80)+" dB)");
  ok(Math.abs(at120_120-(-6.0))<1.5,"at the 120 Hz split, 120 Hz is about -6 dB (measured "+String.format("%.2f",at120_120)+" dB)");
  double lo80=measuredLowDb(80,40,0f),hi80=measuredLowDb(80,250,0f);
  double lo120=measuredLowDb(120,40,0f),hi120=measuredLowDb(120,250,0f);
  ok(lo80>-3.0,"well inside the 80 Hz split the low band passes almost everything ("+String.format("%.2f",lo80)+" dB at 40 Hz)");
  ok(hi80<-20.0,"well outside it the low band is rejected ("+String.format("%.2f",hi80)+" dB at 250 Hz)");
  ok(lo120>-3.0&&hi120<-12.0,"and the 120 Hz split behaves the same way, just higher ("+String.format("%.2f",lo120)+" dB at 40 Hz, "+String.format("%.2f",hi120)+" dB at 250 Hz)");
  ok(measuredLowDb(120,100,0f)>measuredLowDb(80,100,0f)+1.0,"the two splits are genuinely different: at 100 Hz the 120 split passes "+String.format("%.2f",measuredLowDb(120,100,0f))+" dB against "+String.format("%.2f",measuredLowDb(80,100,0f))+" dB - that is the selectable split doing real work");

  // ---- 3. the level control really moves the low band by the dB asked for ----
  double up40=measuredLowDb(80,40,6f);
  ok(up40>3.0&&up40<9.0,"bass +6 dB raises the low band by about 6 dB (measured "+String.format("%.2f",up40)+" dB at 40 Hz)");
  double dn40=measuredLowDb(80,40,-6f);
  ok(dn40<-3.0&&dn40>-9.0,"bass -6 dB lowers it by about 6 dB (measured "+String.format("%.2f",dn40)+" dB at 40 Hz)");

  // ---- 4. the high band is NOT changed by the bass control ----
  BassSplit hb=new BassSplit();hb.setSplit(80);hb.setLevelDb(12f);
  hb.reset();float[] hi=new float[2*48000];
  for(int i=0;i<48000;i++){float v=(float)(0.5*Math.sin(2*Math.PI*6000*i/BassSplit.RATE));hi[2*i]=v;hi[2*i+1]=v;}
  hb.process(hi,hi.length);
  double out=0,inp=0;
  for(int i=24000;i<48000;i++){double v=0.5*Math.sin(2*Math.PI*6000*i/BassSplit.RATE);inp+=v*v;out+=(double)hi[2*i]*hi[2*i];}
  double highDb=10*Math.log10(out/inp);
  ok(Math.abs(highDb)<0.5,"with bass at +12 dB a 6 kHz tone is changed by "+String.format("%.3f",highDb)+" dB - the bass control does not touch the rest of the sound");

  // ---- 5. bounds and nonsense ----
  BassSplit c=new BassSplit();c.setLevelDb(999f);
  ok(c.gain()<=(float)Math.pow(10,BassSplit.LIMIT_DB/20.0)+1e-6,"the bass level is clamped to +/-"+BassSplit.LIMIT_DB+" dB");
  BassSplit d=new BassSplit();d.setLevelDb(Float.NaN);
  ok(!d.isActive()&&d.gain()==1f,"NaN becomes neutral, not NaN in the audio path");
  BassSplit e=new BassSplit();e.setSplit(999);
  ok(e.splitHz()==80,"an unknown split falls back to the current 80 Hz rather than being trusted");
  boolean threw=false;try{e.process(null,10);e.process(new float[4],0);}catch(RuntimeException ex){threw=true;}
  ok(!threw,"null and empty blocks are ignored rather than crashing the audio thread");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY BassSplitTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
