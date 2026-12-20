import in.roomstage.cinema.*;import java.io.*;import java.util.*;import java.lang.management.ManagementFactory;
/** Host allocation/throughput, not device battery or latency measurement. */
public final class BalancedPerfSmoke {
 static long run(Binaural.Processor p,float[] in,float[] out,int blocks){long start=System.nanoTime();for(int n=0;n<blocks;n++)p.process(in,out);return System.nanoTime()-start;}
 public static void main(String[] args)throws Exception{
  Binaural.Dataset d=new Binaural.Dataset(new FileInputStream(args[0]));Scene scene=Scene.movie(10);scene.topEnabled=true;Binaural.Bank bank=Binaural.Bank.prepare(d,scene);Binaural.Processor off=new Binaural.Processor(bank,MasterDynamics.Settings.defaults(),DialogueClarity.Settings.defaults()),on=new Binaural.Processor(bank,MasterDynamics.Settings.defaults(),new DialogueClarity.Settings(true,1));
  float[] in=new float[512],out=new float[512];for(int n=0;n<256;n++)in[2*n]=in[2*n+1]=(float)(.05*Math.sin(2*Math.PI*3000*n/48000.));run(off,in,out,5000);run(on,in,out,5000);
  double offMs=run(off,in,out,10000)/1e6,onMs=run(on,in,out,10000)/1e6;System.out.printf(Locale.US,"HOST top ON mode7.1 10000 blocks / 53.33s audio: clarity OFF %.2fms; ON %.2fms. Host timing only, not Android cost/latency/battery.%n",offMs,onMs);
  com.sun.management.ThreadMXBean bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();if(!bean.isThreadAllocatedMemorySupported()){System.out.println("Allocation measurement unavailable");return;}bean.setThreadAllocatedMemoryEnabled(true);long tid=Thread.currentThread().getId(),first=bean.getThreadAllocatedBytes(tid),overhead=bean.getThreadAllocatedBytes(tid)-first;
  for(int pass=0;pass<3;pass++){long before=bean.getThreadAllocatedBytes(tid);for(int n=0;n<10000;n++)on.process(in,out);long observed=bean.getThreadAllocatedBytes(tid)-before,net=observed-overhead;System.out.println("HOST top+clarity ON 10000 blocks pass "+pass+": observed "+observed+", probe overhead "+overhead+", net "+net+" bytes.");if(net!=0)throw new AssertionError("active dialogue DSP allocation");}
  System.out.println("PASS: active top+clarity balanced host allocation smoke check. Does not establish device CPU, lip sync, thermal or battery behavior.");
 }
}
