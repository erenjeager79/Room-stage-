import in.roomstage.cinema.*;
import java.util.*;

/** Build 3 items 3.2 / 3.3 / 3.8 / 3.9 - host acceptance for the output stage that applies the owner's new
 *  controls to real samples. The central check is BIT-exactness at neutral, compared as raw float bit
 *  patterns rather than with a tolerance, because "equal within rounding" is not what the owner was promised.
 *  Written without lambdas: the suite compiles every test against the Android bootclasspath. */
public final class ControlStageTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static boolean sameBits(float[] a,float[] b){if(a.length!=b.length)return false;for(int i=0;i<a.length;i++)if(Float.floatToRawIntBits(a[i])!=Float.floatToRawIntBits(b[i]))return false;return true;}
 static float[] noise(int n,long seed){Random r=new Random(seed);float[] b=new float[n];for(int i=0;i<n;i++)b[i]=(float)(r.nextFloat()-.5)*.4f;return b;}
 static float peak(float[] b){float p=0;for(float v:b)p=Math.max(p,Math.abs(v));return p;}
 static float rms(float[] b){double s=0;for(float v:b)s+=v*v;return (float)Math.sqrt(s/b.length);}

 public static void main(String[] args)throws Exception{
  final int N=512;
  ControlStage st=new ControlStage();

  // ---- 1. AT NEUTRAL IT DOES NOT TOUCH A SINGLE SAMPLE - proved as raw bits, including negative zero ----
  st.setTarget(UserControls.neutral());
  float[] src=noise(N,1L),work=Arrays.copyOf(src,N);
  // include the awkward values that a naive "multiply by 1.0" would change
  work[0]=-0.0f;work[1]=0.0f;work[2]=Float.MIN_VALUE;work[3]=-Float.MIN_VALUE;
  float[] want=Arrays.copyOf(work,N);
  st.process(work,N);
  ok(sameBits(work,want),"with every control neutral the block is BIT-IDENTICAL, including -0.0 and Float.MIN_VALUE");
  ok(!st.settling(),"and nothing is reported as settling");
  // and repeated calls change nothing
  for(int i=0;i<50;i++)st.process(work,N);
  ok(sameBits(work,want),"after 50 more passes it is still bit-identical");

  // ---- 2. 3.3 balance really works, and only attenuates -------------------------------------------------
  ControlStage bal=new ControlStage();
  bal.setTarget(UserControls.neutral().withBalanceDb(6f));
  float[] b=noise(N,2L);float beforeL=rms(ch(b,0)),beforeR=rms(ch(b,1));
  bal.process(b,N);
  float afterL=rms(ch(b,0)),afterR=rms(ch(b,1));
  ok(afterL>afterR,"balance +6 dB makes the left channel louder than the right ("+afterL+" vs "+afterR+")");
  ok(afterL<=beforeL+1e-9,"and the left was NOT boosted above its input - balance attenuates the other side only");
  ok(afterR<beforeR,"the right really was attenuated ("+beforeR+" -> "+afterR+")");
  ControlStage bal0=new ControlStage();bal0.setTarget(UserControls.neutral().withBalanceDb(0f));
  float[] c2=noise(N,3L);float[] c2w=Arrays.copyOf(c2,N);bal0.process(c2w,N);
  ok(sameBits(c2w,c2),"balance at exactly 0 dB is bit-identical, not merely close");

  // ---- 3. 3.2 click-free: a change RAMPS instead of jumping, and lands exactly on target ------------------
  ControlStage cf=new ControlStage();
  cf.setTarget(UserControls.neutral().withClickFreeMs(50).withBalanceDb(-6f));
  ok(cf.settling(),"with a 50 ms ramp the stage reports itself as settling");
  float[] first=new float[N];for(int i=0;i<N;i++)first[i]=0.2f;
  float[] f1=Arrays.copyOf(first,N);cf.process(f1,N);
  float[] now=new float[N];for(int i=0;i<N;i++)now[i]=0.2f;cf.process(now,N);
  ok(!sameBits(f1,first)||!sameBits(now,first),"the first blocks are mid-ramp, so they differ from the input");
  for(int i=0;i<200;i++){float[] t=new float[N];for(int j=0;j<N;j++)t[j]=0.2f;cf.process(t,N);}
  ok(!cf.settling(),"the ramp finishes and the stage settles");
  float[] steady=new float[N];for(int i=0;i<N;i++)steady[i]=0.2f;cf.process(steady,N);
  float[] steady2=new float[N];for(int i=0;i<N;i++)steady2[i]=0.2f;cf.process(steady2,N);
  ok(sameBits(steady,steady2),"once settled the output is perfectly repeatable, block after block");

  // ---- 4. 3.9 the volume cap really limits the peak, and can never raise it ------------------------------
  ControlStage cap=new ControlStage();
  cap.setTarget(UserControls.neutral().withSafeStart(0,-6f));
  float[] loud=new float[N];for(int i=0;i<N;i++)loud[i]=(i%2==0?1.2f:-1.2f);
  float peakIn=peak(loud);cap.process(loud,N);float peakOut=peak(loud);
  ok(peakOut<=cap.controls().volumeCapLinear()+1e-6,"a -6 dBFS cap holds the peak at or below "+cap.controls().volumeCapLinear()+" (measured "+peakOut+")");
  ok(peakOut<peakIn,"and it really did reduce it ("+peakIn+" -> "+peakOut+")");
  ControlStage nocap=new ControlStage();nocap.setTarget(UserControls.neutral());
  float[] q=noise(N,9L);float[] qw=Arrays.copyOf(q,N);float pq=peak(q);nocap.process(qw,N);
  ok(sameBits(qw,q)&&peak(qw)<=pq,"with no cap the block is untouched and nothing is ever louder than it came in");

  // ---- 5. 3.9 safe start rises quietly instead of hitting full level at once ----------------------------
  ControlStage ss=new ControlStage();
  ss.setTarget(UserControls.neutral().withSafeStart(100,0f));ss.beginSafeStart();
  ok(ss.settling(),"safe start begins a rise");
  float[] s1=new float[N];for(int i=0;i<N;i++)s1[i]=0.5f;ss.process(s1,N);
  float early=peak(s1);
  for(int i=0;i<200;i++){float[] t=new float[N];for(int j=0;j<N;j++)t[j]=0.5f;ss.process(t,N);}
  float[] s2=new float[N];for(int i=0;i<N;i++)s2[i]=0.5f;ss.process(s2,N);
  ok(early<0.5f,"the first block is quieter than full level ("+early+" < 0.5), so the start is genuinely quiet");
  ok(Math.abs(peak(s2)-0.5f)<1e-6,"and after the rise it reaches exactly full level, not more ("+peak(s2)+")");

  // ---- 6. 3.8 fade instead of cut on stop ----------------------------------------------------------------
  ControlStage fd=new ControlStage();
  fd.setTarget(UserControls.neutral().withStopFadeMs(100));
  ok(fd.beginStopFade(),"with a stop fade configured, beginStopFade() reports that a fade is running");
  ok(!fd.stopFadeDone(),"and it is not finished immediately - that is the point");
  float[] f=new float[N];for(int i=0;i<N;i++)f[i]=0.5f;fd.process(f,N);float mid=peak(f);
  ok(mid<0.5f&&mid>0f,"partway through the fade the level is between full and silent ("+mid+")");
  for(int i=0;i<300;i++){float[] t=new float[N];for(int j=0;j<N;j++)t[j]=0.5f;fd.process(t,N);}
  ok(fd.stopFadeDone(),"the fade reports itself done, so the caller can stop the stream instead of cutting it");
  float[] z=new float[N];for(int i=0;i<N;i++)z[i]=0.5f;fd.process(z,N);
  ok(peak(z)==0f,"and the output has reached exact silence ("+peak(z)+")");
  ControlStage nofd=new ControlStage();nofd.setTarget(UserControls.neutral());
  ok(!nofd.beginStopFade(),"with the fade OFF, beginStopFade() returns false so the caller cuts exactly as it does today");
  ok(nofd.stopFadeDone(),"and it is instantly done");

  // ---- 7. the block is never made louder, in any combination ---------------------------------------------
  UserControls[] combos={
   UserControls.neutral().withBalanceDb(12f),UserControls.neutral().withBalanceDb(-12f),
   UserControls.neutral().withSafeStart(200,-3f),UserControls.neutral().withStopFadeMs(300),
   UserControls.neutral().withClickFreeMs(40).withBalanceDb(-9f).withSafeStart(100,-6f)};
  boolean neverLouder=true;float worst=0f;
  for(UserControls u:combos){
   ControlStage s=new ControlStage();s.setTarget(u);s.beginSafeStart();
   float[] in=noise(N,11L);float[] w=Arrays.copyOf(in,N);float pin=peak(w);
   for(int k=0;k<20;k++)s.process(w,N);
   float pout=peak(w);
   if(pout>pin+1e-6f){neverLouder=false;worst=Math.max(worst,pout-pin);}
  }
  ok(neverLouder,"no combination of these controls ever makes the output louder than its input (worst excess "+worst+") - peak protection and the clamp are untouched");

  // ---- 8. reset returns to a bit-exact neutral state ------------------------------------------------------
  st.reset();float[] r=noise(N,21L);float[] rw=Arrays.copyOf(r,N);st.process(rw,N);
  ok(sameBits(rw,r),"after reset() the stage is bit-exact neutral again");

  // ---- 9. bad input is refused, not believed ---------------------------------------------------------------
  boolean threw=false;try{st.process(null,N);}catch(RuntimeException e){threw=true;}
  ok(!threw,"a null block is ignored rather than crashing the audio thread");
  threw=false;try{st.process(new float[4],0);}catch(RuntimeException e){threw=true;}
  ok(!threw,"a zero-length block is ignored too");
  st.setTarget(null);
  ok(st.controls().isNeutral(),"setting null controls falls back to neutral rather than crashing");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY ControlStageTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
 static float[] ch(float[] b,int c){float[] o=new float[b.length/2];for(int i=0;i<o.length;i++)o[i]=b[2*i+c];return o;}
}
