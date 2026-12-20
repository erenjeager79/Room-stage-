import in.roomstage.cinema.*;import java.io.*;import java.util.*;import java.lang.management.ManagementFactory;
/** HOST-only allocation/throughput smoke check, NOT phone battery/latency measurement. */
public final class DynamicsPerfSmoke {
 static long measure(Binaural.Processor p,int blocks){float[] in=new float[512],out=new float[512];long t=System.nanoTime();for(int n=0;n<blocks;n++){Arrays.fill(in,.03f);p.process(in,out);}return System.nanoTime()-t;}
 public static void main(String[] args)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));Binaural.Bank bank=Binaural.Bank.prepare(data,Scene.movie(9));
  Binaural.Processor raw=new Binaural.Processor(bank),ship=new Binaural.Processor(bank,MasterDynamics.Settings.defaults());
  measure(raw,6000);measure(ship,6000);int blocks=10000;
  double rawMs=measure(raw,blocks)/1e6,shipMs=measure(ship,blocks)/1e6;System.out.printf(Locale.US,"HOST throughput %d blocks / %.2f seconds audio: raw spatial %.2f ms, Ship1 %.2f ms. Not Android timing or battery data.%n",blocks,blocks*256/48000.,rawMs,shipMs);
  com.sun.management.ThreadMXBean bean=(com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
  if(!bean.isThreadAllocatedMemorySupported()){System.out.println("Allocation instrumentation unavailable");return;}
  bean.setThreadAllocatedMemoryEnabled(true);long tid=Thread.currentThread().getId();float[] in=new float[512],out=new float[512];Arrays.fill(in,.03f);long probe=bean.getThreadAllocatedBytes(tid),overhead=bean.getThreadAllocatedBytes(tid)-probe;System.out.println("Allocation-counter empty-probe overhead: "+overhead+" bytes.");
  long allocated=0;for(int pass=0;pass<3;pass++){long before=bean.getThreadAllocatedBytes(tid);
  for(int n=0;n<10000;n++)ship.process(in,out);
  long observed=bean.getThreadAllocatedBytes(tid)-before;allocated=observed-overhead;System.out.println("HOST production Ship1 process loop across 10000 blocks, pass "+pass+": observed "+observed+" bytes, minus probe overhead = "+allocated+" bytes.");}if(allocated!=0)throw new AssertionError("steady-state DSP allocation");
  System.out.println("PASS: Ship1 host steady-state allocation smoke check. Does not establish OEM scheduling, underruns, thermal/battery cost or lip sync.");
 }
}
