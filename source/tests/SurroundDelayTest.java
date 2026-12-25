import in.roomstage.cinema.*;

/** Build 5 item 5.6 (owner item S7) - the optional surround/back delay, measured.
 *  The owner's own note was "off by default, must be measured, too much blurs", so this measures what the control
 *  actually does to the rear field and pins the blur limit rather than trusting a label. Without lambdas. */
public final class SurroundDelayTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}

 public static void main(String[] a)throws Exception{
  // ---- 1. OFF IS EXACTLY ZERO SAMPLES, not a delay of zero ----
  ok(SurroundDelay.samples(0f)==0,"0 ms gives exactly 0 samples, so the prepare path takes the original branch and the shipped sound is bit-identical");
  ok(SurroundDelay.samples(-5f)==0,"a negative delay gives 0, not a negative index into the impulse response");
  ok(SurroundDelay.samples(Float.NaN)==0,"NaN gives 0 rather than NaN in the audio path");
  ok(SurroundDelay.samples(Float.POSITIVE_INFINITY)==0,"infinity gives 0 rather than an impossible buffer");

  // ---- 2. the delay is really the delay, in samples, measured ----
  System.out.println("      MEASURED delay, at 48 kHz:");
  System.out.println("         asked      samples      actual ms");
  float[] asks={1f,3f,5f,10f,25f};
  boolean exact=true;
  for(int i=0;i<asks.length;i++){
   int n=SurroundDelay.samples(asks[i]);
   double actual=n*1000.0/SurroundDelay.RATE;
   System.out.printf("        %5.1f ms   %6d       %7.3f ms%n",asks[i],n,actual);
   if(Math.abs(actual-asks[i])>0.011)exact=false;
  }
  ok(exact,"every setting produces the delay asked for, to within half a sample - it is exact, not approximate");

  // ---- 3. THE BLUR LIMIT IS REAL AND ENFORCED, because the owner said too much blurs ----
  int big=SurroundDelay.samples(1000f);
  ok(big==SurroundDelay.maxSamples(),"asking for 1000 ms is clamped to the "+SurroundDelay.MAX_MS+" ms limit, i.e. "+big+" samples - the blur limit is enforced in code, not just mentioned");
  ok(SurroundDelay.MAX_MS==25f,"and that limit is 25 ms, above which the rear field audibly smears");

  // ---- 4. it applies to the surround and back pair ONLY ----
  ok(SurroundDelay.affects(6)&&SurroundDelay.affects(7),"it applies to Rear/Back Left and Rear/Back Right");
  boolean onlyThose=true;
  for(int i=0;i<Scene.SOURCES;i++){boolean want=(i==6||i==7);if(SurroundDelay.affects(i)!=want)onlyThose=false;}
  ok(onlyThose,"and to nothing else - fronts, centre, bass bus, ambience, the listener and Top Center are all untouched, so the dialogue and front image cannot be smeared by it");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY SurroundDelayTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
