import in.roomstage.cinema.*;
import java.io.*;
import java.lang.management.*;
import java.util.*;
/** Stage-2 category D: host throughput and steady-state allocation for the full
 * production DSP path (Top ON, Clarity ON, dynamics ON), baseline vs enhanced OFF
 * vs enhanced ON. Host numbers only — not Android scheduling/battery/thermal evidence. */
public final class AmbiencePerfSmoke {
 static final int WARM=600,MEAS=4000;
 interface Runner{void run(float[] in,float[] o);}
 public static void main(String[] args)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));
  Scene scene=Scene.movie(10);scene.topEnabled=true;
  MasterDynamics.Settings dyn=MasterDynamics.Settings.defaults();
  DialogueClarity.Settings cl=new DialogueClarity.Settings(true,.5f);
  AmbienceSteerer.Settings amOn=new AmbienceSteerer.Settings(true),amOff=AmbienceSteerer.Settings.defaults();
  Binaural.Processor base=new Binaural.Processor(Binaural.Bank.prepare(data,scene.copy()),dyn,cl);
  BinauralEnhanced.Processor off=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,scene.copy(),false),dyn,cl,amOff);
  BinauralEnhanced.Processor on=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,scene.copy(),true),dyn,cl,amOn);
  Random r=new Random(3);float[] in=new float[512],o=new float[512];
  // Steady broadband content with some side energy so the detector is active on ON.
  class Fill{void go(int block){for(int n=0;n<256;n++){in[2*n]=(float)((r.nextDouble()-.5)*.4);in[2*n+1]=(float)((r.nextDouble()-.5)*.4);}}}
  Fill fill=new Fill();
  Runner[] runners={
   (i2,o2)->base.process(i2,o2),
   (i2,o2)->off.process(i2,o2),
   (i2,o2)->on.process(i2,o2)};
  double[][] trials=new double[3][3]; // [trial][variant]
  long[][] alloc=new long[3][3];
  ThreadMXBean tm=ManagementFactory.getThreadMXBean();
  boolean allocOk=tm instanceof com.sun.management.ThreadMXBean;
  for(int t=0;t<3;t++){
   for(int v=0;v<3;v++){
    r.setSeed(3);
    for(int b=0;b<WARM;b++){fill.go(b);runners[v].run(in,o);}
    long a0=allocOk?((com.sun.management.ThreadMXBean)tm).getThreadAllocatedBytes(Thread.currentThread().getId()):0;
    long t0=System.nanoTime();
    for(int b=0;b<MEAS;b++){fill.go(b);runners[v].run(in,o);}
    long t1=System.nanoTime();
    long a1=allocOk?((com.sun.management.ThreadMXBean)tm).getThreadAllocatedBytes(Thread.currentThread().getId()):0;
    trials[t][v]=(t1-t0)/1e6/MEAS;
    alloc[t][v]=a1-a0;
   }
  }
  String[] names={"baseline","enhanced-OFF","enhanced-ON"};
  // variant: 0 baseline, 1 enhanced-OFF, 2 enhanced-ON (separate types share no base class)
  for(int v=0;v<3;v++){
   double avg=0;for(int t=0;t<3;t++)avg+=trials[t][v];avg/=3;
   long al=0;for(int t=0;t<3;t++)al=Math.max(al,alloc[t][v]);
   System.out.printf(Locale.US,"PERF %-14s %.4f ms/block (avg of 3) ; max steady alloc over %d blocks = %d bytes%s%n",
    names[v],avg,MEAS,allocOk?al:-1,allocOk?"":" (ThreadMXBean unavailable)");
  }
  double b=0,oN=0;for(int t=0;t<3;t++){b+=trials[t][0];oN+=trials[t][2];}b/=3;oN/=3;
  double offA=0;for(int t=0;t<3;t++)offA+=trials[t][1];offA/=3;
  System.out.printf(Locale.US,"PERF enhanced-OFF vs baseline: %+.2f%% ; enhanced-ON vs baseline: %+.2f%% (host)%n",
   100*(offA/b-1),100*(oN/b-1));
  boolean okAlloc=true;
  if(!allocOk){System.out.println("FAIL  allocation measurement unavailable (ThreadMXBean) — not verified");okAlloc=false;}
  else for(int v=0;v<3;v++)for(int t=0;t<3;t++){
   if(alloc[t][v]>4096){System.out.println("NOTE  alloc over tolerance: "+names[v]+" trial "+t+" = "+alloc[t][v]+" bytes");okAlloc=false;}
  }
  System.out.println(okAlloc?"PASS  steady-state allocation within 4096-byte measurement tolerance (no per-block allocation pattern)":
   "FAIL  steady-state allocation not verified or above tolerance");
  System.out.println("NOTE  host benchmark only: no Android scheduling, battery, thermal, capture or lip-sync evidence.");
  if(!okAlloc)System.exit(1);
 }
}
