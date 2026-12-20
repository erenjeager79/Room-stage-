import in.roomstage.cinema.*;import java.util.*;
/** Same harness runs against original and fixed module; no Android or listening claims. */
public final class LevelerSequenceProbe {
 static final int RATE=48000;static final MasterDynamics.Settings LEVEL=new MasterDynamics.Settings(false,true,1),BOTH=MasterDynamics.Settings.defaults();
 static long time;static void feed(MasterDynamics d,double seconds,float amplitude,MasterDynamics.Settings s){float[] b=new float[512];int total=(int)(seconds*RATE);for(int base=0;base<total;base+=32){int n=Math.min(32,total-base);for(int f=0;f<n;f++){float v=(float)(amplitude*Math.sin(2*Math.PI*1000*(time++)/RATE));b[2*f]=b[2*f+1]=v;}d.process(b,0,n,.5f,s);}}
 static double window(MasterDynamics d,int firstMs,int lastMs,float amplitude,MasterDynamics.Settings s){float[] b=new float[64];double e=0;int samples=0,total=lastMs*RATE/1000,first=firstMs*RATE/1000;for(int base=0;base<total;base+=32){int n=Math.min(32,total-base);for(int f=0;f<n;f++){float v=(float)(amplitude*Math.sin(2*Math.PI*1000*(time++)/RATE));b[2*f]=b[2*f+1]=v;}d.process(b,0,n,.5f,s);for(int f=0;f<n;f++)if(base+f>=first){e+=(double)b[2*f]*b[2*f];samples++;}}return Math.sqrt(e/samples);}
 static double loudWindow(int from,int to,MasterDynamics.Settings s){time=0;MasterDynamics d=new MasterDynamics(RATE,2,s);feed(d,10,.03f,s);return window(d,from,to,.8f,s);}
 public static void main(String[] args){
  for(MasterDynamics.Settings s:new MasterDynamics.Settings[]{LEVEL,BOTH}){String label=s.protection?"protection-on":"protection-off";
   for(int[] w:new int[][]{{0,20},{20,50},{50,100},{100,200},{200,500}}){double rms=loudWindow(w[0],w[1],s);System.out.printf(Locale.US,"%s quiet10s->loud RMS %d-%dms = %.6f (%+.2f dB relative to -18dBFS target)%n",label,w[0],w[1],rms,20*Math.log10(rms/MasterDynamics.TARGET_RMS));}
  }
  time=0;MasterDynamics d=new MasterDynamics(RATE,2,LEVEL);feed(d,10,.03f,LEVEL);System.out.printf(Locale.US,"gain after quiet = %.6f%n",d.levelerGain);feed(d,2,0,LEVEL);System.out.printf(Locale.US,"gain after 2s silence = %.6f detector=%.2f dBFS%n",d.levelerGain,d.detectorDb);double rms=window(d,50,100,.8f,LEVEL);System.out.printf(Locale.US,"after silence loud 50-100ms RMS = %.6f (%+.2f dB relative target)%n",rms,20*Math.log10(rms/MasterDynamics.TARGET_RMS));
 }
}
