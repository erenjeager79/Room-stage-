import in.roomstage.cinema.*;
import java.io.*;
import java.util.*;

/** 0.2.0 probe: measures exact divergence classes so test bounds can be set with disclosed derivation.
 *  D1 baseline vs enhanced-OFF            (weight recalibration only)
 *  D2 baseline vs enhanced-ON(gainDb=0, forcedG=1)   (weights at neutral steering)
 *  D3 baseline vs enhanced-ON(gainDb=+1, forcedG=1)  (weights + approved default offset)
 *  D4 enhanced-OFF vs enhanced-ON(gainDb=0, forcedG=1) (law-neutrality: must be bit-identical) */
public class Probe020{
 static abstract class Sig{abstract void fill(float[] in,int block);void rewind(){}}
 static final class Sine extends Sig{final double hz,amp;final int mode;
  Sine(double hz,double amp,int mode){this.hz=hz;this.amp=amp;this.mode=mode;}
  void fill(float[] in,int block){for(int n=0;n<256;n++){double t=(block*256+n)/48000.,v=amp*Math.sin(2*Math.PI*hz*t);
   float l,r;
   if(mode==1){l=(float)v;r=(float)-v;}else if(mode==2){l=(float)v;r=0f;}
   else if(mode==3){l=0f;r=(float)v;}else if(mode==4){l=(float)v;r=(float)(amp*Math.sin(2*Math.PI*hz*1.31*t));}
   else{l=(float)v;r=(float)v;}
   in[2*n]=l;in[2*n+1]=r;}}}
 static final class Noise extends Sig{final Random a,b;final long seed;final double amp;final boolean mono;
  Noise(long seed,double amp,boolean mono){this.seed=seed;a=new Random(seed);b=new Random(seed+99991);this.amp=amp;this.mono=mono;}
  public void rewind(){a.setSeed(seed);b.setSeed(seed+99991);}
  void fill(float[] in,int block){for(int n=0;n<256;n++){float l=(float)((a.nextDouble()-.5)*amp),r=mono?l:(float)((b.nextDouble()-.5)*amp);in[2*n]=l;in[2*n+1]=r;}}}
 static final class Mix extends Sig{final Sig[] parts;Mix(Sig...p){parts=p;}
  public void rewind(){for(Sig s:parts)s.rewind();}
  void fill(float[] in,int block){java.util.Arrays.fill(in,0);float[] tmp=new float[512];for(Sig s:parts){s.fill(tmp,block);for(int i=0;i<512;i++)in[i]+=tmp[i];}}}
 static float[] run(BinauralEnhanced.Processor p,Sig s,int blocks){s.rewind();float[] out=new float[blocks*512];float[] in=new float[512],o=new float[512];
  for(int b=0;b<blocks;b++){java.util.Arrays.fill(in,0);s.fill(in,b);p.process(in,o);System.arraycopy(o,0,out,b*512,512);}return out;}
 static float[] run(Binaural.Processor p,Sig s,int blocks){s.rewind();float[] out=new float[blocks*512];float[] in=new float[512],o=new float[512];
  for(int b=0;b<blocks;b++){java.util.Arrays.fill(in,0);s.fill(in,b);p.process(in,o);System.arraycopy(o,0,out,b*512,512);}return out;}
 static double maxDiff(float[] a,float[] b){double m=0;for(int i=0;i<a.length;i++)m=Math.max(m,Math.abs(a[i]-b[i]));return m;}
 static boolean bitsEqual(float[] a,float[] b){if(a.length!=b.length)return false;for(int i=0;i<a.length;i++)if(Float.floatToIntBits(a[i])!=Float.floatToIntBits(b[i]))return false;return true;}
 public static void main(String[] args)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));
  MasterDynamics.Settings both=MasterDynamics.Settings.defaults(),none=new MasterDynamics.Settings(false,false,1);
  DialogueClarity.Settings clOff=DialogueClarity.Settings.defaults(),clOn=new DialogueClarity.Settings(true,.5f);
  AmbienceSteerer.Settings off=AmbienceSteerer.Settings.defaults(),onZero=new AmbienceSteerer.Settings(true,0f),onDef=new AmbienceSteerer.Settings(true);
  Sig[] corpus={new Sine(1000,.05,0),new Sine(1000,.05,1),new Sine(900,.05,2),new Noise(3,.4,false),new Noise(4,.3,true),new Mix(new Sine(600,.04,0),new Noise(5,.2,false))};
  String[] cn={"sine-eq","anti","hardL","stereo-noise","mono-noise","sine+noise"};
  double d1=0,d2=0,d3=0,d4=0,d5=0;int d4bad=0;String t1="",t2="",t3="",t4="",t5="";
  for(int mode:new int[]{9,10})for(boolean top:new boolean[]{false,true})for(int ci=0;ci<2;ci++)for(int di=0;di<2;di++)for(int si=0;si<corpus.length;si++){
   Scene s=Scene.movie(mode);s.topEnabled=top;
   Binaural.Processor base=new Binaural.Processor(Binaural.Bank.prepare(data,s.copy()),di==0?both:none,ci==0?clOff:clOn);
   BinauralEnhanced.Processor eOff=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,s.copy(),false),di==0?both:none,ci==0?clOff:clOn,off);
   BinauralEnhanced.Processor eZ=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,s.copy(),true),di==0?both:none,ci==0?clOff:clOn,onZero);eZ.steerer.forcedG=1f;
   BinauralEnhanced.Processor eD=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,s.copy(),true),di==0?both:none,ci==0?clOff:clOn,onDef);eD.steerer.forcedG=1f;
   float[] rb=run(base,corpus[si],60),rOff=run(eOff,corpus[si],60),rZ=run(eZ,corpus[si],60),rD=run(eD,corpus[si],60);
   double a=maxDiff(rb,rOff);if(a>d1){d1=a;t1="mode"+mode+" top"+top+" cl"+ci+" dyn"+di+" "+cn[si];}
   double b=maxDiff(rb,rZ);if(b>d2){d2=b;t2=t1;}
   double c=maxDiff(rb,rD);if(c>d3){d3=c;t3=t1;}
   double e=maxDiff(rOff,rZ);if(e>d4){d4=e;t4="mode"+mode+" top"+top+" cl"+ci+" dyn"+di+" "+cn[si];}
   if(!bitsEqual(rOff,rZ))d4bad++;
   double f=maxDiff(rZ,rD);if(f>d5){d5=f;t5=t4;}
  }
  System.out.printf(Locale.US,"D1 weights-only vs baseline:  max %.4e  (%s)%n",d1,t1);
  System.out.printf(Locale.US,"D2 weights@neutral vs base:   max %.4e  (%s)%n",d2,t2);
  System.out.printf(Locale.US,"D3 weights+offset vs base:    max %.4e  (%s)%n",d3,t3);
  System.out.printf(Locale.US,"D5 offset-only (def vs g0):   max %.4e  (%s)%n",d5,t5);
  System.out.printf(Locale.US,"D4 OFF vs ON(g0,forced1):     max %.4e  (%s); non-bit-identical combos = %d%n",d4,t4,d4bad);
 }
}
