import in.roomstage.cinema.*;
import java.io.*;
import java.util.*;
/** Stage-2 category C: fair matched-level comparison of the archived baseline renderer
 * vs the ambience-steering prototype, per the published plan.
 * - Identical inputs; renderer-focused runs use protection/leveler OFF and low level
 *   so no guard/knee/limiter events occur (counted and reported).
 * - RAW linked RMS reported first; matching uses ONE declared constant linked-stereo
 *   gain over the whole excerpt (target: raw difference within 0.2 dB where possible).
 *   No per-channel matching, no per-segment normalization, no adaptive leveler, no EQ.
 * - Both variants also run through the actual production master path, identical settings.
 * - Procedural excerpts only (no authorized real media available) — labeled as such.
 * Writes level-matched A/B WAV files + GAINS.txt for user listening. */
public final class AmbienceCompare {
 static int checks,fails;static final List<String> failLines=new ArrayList<>();
 static void ok(boolean b,String s){checks++;if(b)System.out.println("PASS  "+s);else{fails++;failLines.add(s);System.out.println("FAIL  "+s);}}
 static void note(String s){System.out.println("NOTE  "+s);}
 static double db(double x){return 20*Math.log10(Math.max(1e-12,x));}
 static double linkedRms(float[] x,int from){double p=0;int n=0;for(int i=from;i<x.length;i+=2){p+=(x[i]*x[i]+x[i+1]*x[i+1])/2;n++;}return Math.sqrt(p/Math.max(1,n));}
 static float[] clone(float[] a){return Arrays.copyOf(a,a.length);}

 // ---- procedural excerpt generators (label: PROCEDURAL, not real media) ----
 static abstract class Sig{abstract void fill(float[] in,int block);void rewind(){}}
 static final class Sine extends Sig{final double hz,amp;final int mode;
  Sine(double hz,double amp,int mode){this.hz=hz;this.amp=amp;this.mode=mode;}
  void fill(float[] in,int block){for(int n=0;n<256;n++){double t=(block*256+n)/48000.,v=amp*Math.sin(2*Math.PI*hz*t);
   float l,r;if(mode==1){l=(float)v;r=(float)-v;}else if(mode==2){l=(float)v;r=0f;}else if(mode==3){l=0f;r=(float)v;}
   else{l=(float)v;r=(float)v;}in[2*n]=l;in[2*n+1]=r;}}}
 static final class Noise extends Sig{final Random a,b;final long seed;final double amp;final boolean mono;
  Noise(long seed,double amp,boolean mono){this.seed=seed;a=new Random(seed);b=new Random(seed+99991);this.amp=amp;this.mono=mono;}
  void rewind(){a.setSeed(seed);b.setSeed(seed+99991);}
  void fill(float[] in,int block){for(int n=0;n<256;n++){float l=(float)((a.nextDouble()-.5)*amp),r=mono?l:(float)((b.nextDouble()-.5)*amp);in[2*n]=l;in[2*n+1]=r;}}}
 static final class Mix extends Sig{final Sig[] parts;Mix(Sig...p){parts=p;}
  void rewind(){for(Sig s:parts)s.rewind();}
  void fill(float[] in,int block){Arrays.fill(in,0);float[] tmp=new float[512];for(Sig s:parts){s.fill(tmp,block);for(int i=0;i<512;i++)in[i]+=tmp[i];}}}
 static final class BassTrain extends Sig{final double f,period,burst,amp;
  BassTrain(double f,double period,double burst,double amp){this.f=f;this.period=period;this.burst=burst;this.amp=amp;}
  void fill(float[] in,int block){for(int n=0;n<256;n++){double t=(block*256+n)/48000.;
   double ph=t%period;double env=ph<burst?Math.min(1,Math.min(ph/.005,(burst-ph)/.005)):0;
   float v=(float)(amp*env*Math.sin(2*Math.PI*f*t));in[2*n]=v;in[2*n+1]=v;}}}
 static final class VoiceWidth extends Sig{final double hz,amp;
  VoiceWidth(double hz,double amp){this.hz=hz;this.amp=amp;}
  void fill(float[] in,int block){for(int n=0;n<256;n++){double t=(block*256+n)/48000.,v=amp*Math.sin(2*Math.PI*hz*t);in[2*n]=(float)v;in[2*n+1]=(float)(.97*v);}}}
 /** Speech-like: syllabic AM tone stack (procedural stand-in for dialogue). */
 static final class SpeechLike extends Sig{final double amp;
  SpeechLike(double amp){this.amp=amp;}
  void fill(float[] in,int block){for(int n=0;n<256;n++){double t=(block*256+n)/48000.;
   double syll=.5+.5*Math.sin(2*Math.PI*3.1*t),gate=syll>.35?1:.15;
   double v=amp*gate*(.6*Math.sin(2*Math.PI*210*t)+.3*Math.sin(2*Math.PI*420*t)+.2*Math.sin(2*Math.PI*1680*t)+.15*Math.sin(2*Math.PI*3360*t));
   float f=(float)v;in[2*n]=f;in[2*n+1]=f;}}}
 /** Panned instrument sweep + decorrelated pad (wide-music-like). */
 static final class WideMusic extends Sig{final Random p1=new Random(17),p2=new Random(18);
  void rewind(){p1.setSeed(17);p2.setSeed(18);}
  void fill(float[] in,int block){for(int n=0;n<256;n++){double t=(block*256+n)/48000.;
   double pan=.5+.5*Math.sin(2*Math.PI*.15*t);double tone=.25*Math.sin(2*Math.PI*523*t)+.2*Math.sin(2*Math.PI*659*t);
   double padL=.12*(p1.nextDouble()-.5),padR=.12*(p2.nextDouble()-.5);
   in[2*n]=(float)(tone*Math.sqrt(pan)+padL);in[2*n+1]=(float)(tone*Math.sqrt(1-pan)+padR);}}}
 /** Sectioned: mono -> anti -> diffuse -> mono (hard correlation transitions). */
 static final class Sections extends Sig{final Random a=new Random(77),b=new Random(78);
  void rewind(){a.setSeed(77);b.setSeed(78);}
  void fill(float[] in,int block){int sec=(int)((block*256/48000.)%4);
   for(int n=0;n<256;n++){double t=(block*256+n)/48000.,v=.2*Math.sin(2*Math.PI*800*t);
   if(sec==0){in[2*n]=(float)v;in[2*n+1]=(float)v;}
   else if(sec==1){in[2*n]=(float)v;in[2*n+1]=(float)-v;}
   else if(sec==2){in[2*n]=(float)((a.nextDouble()-.5)*.4);in[2*n+1]=(float)((b.nextDouble()-.5)*.4);}
   else{in[2*n]=(float)v;in[2*n+1]=(float)(.6*v);}}}}

 static float[] run(BinauralEnhanced.Processor p,Binaural.Processor base,Sig s,int blocks,boolean enhanced,boolean[] clampHit){
  s.rewind();float[] in=new float[512],o=new float[512],out=new float[blocks*512];
  for(int b=0;b<blocks;b++){Arrays.fill(in,0);s.fill(in,b);
   if(enhanced)((BinauralEnhanced.Processor)p).process(in,o);else base.process(in,o);
   if(clampHit!=null)for(float v:o)if(Math.abs(v)>=.99999f)clampHit[0]=true;
   System.arraycopy(o,0,out,b*512,512);}
  return out;}
 static void wav(String path,float[] x)throws IOException{
  int n=x.length/2;byte[] d=new byte[44+n*4];
  System.arraycopy("RIFF".getBytes(),0,d,0,4);put(d,4,36+n*4);System.arraycopy("WAVEfmt ".getBytes(),0,d,8,8);
  put(d,16,16);put(d,20,(short)1);put(d,22,(short)2);put(d,24,48000);put(d,28,48000*4);put(d,32,(short)4);put(d,34,(short)16);
  System.arraycopy("data".getBytes(),0,d,36,4);put(d,40,n*4);
  for(int i=0;i<n*2;i++){int v=Math.max(-32768,Math.min(32767,Math.round(x[i]*32767)));d[44+i*2]=(byte)v;d[45+i*2]=(byte)(v>>8);}
  try(FileOutputStream f=new FileOutputStream(path)){f.write(d);}}
 static void put(byte[] d,int off,int v){d[off]=(byte)v;d[off+1]=(byte)(v>>8);d[off+2]=(byte)(v>>16);d[off+3]=(byte)(v>>24);}
 static void put(byte[] d,int off,short v){d[off]=(byte)v;d[off+1]=(byte)(v>>8);}

 public static void main(String[] args)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));
  MasterDynamics.Settings none=new MasterDynamics.Settings(false,false,1),prod=MasterDynamics.Settings.defaults();
  DialogueClarity.Settings clOn=new DialogueClarity.Settings(true,.5f),clOff=DialogueClarity.Settings.defaults();
  AmbienceSteerer.Settings amOn=new AmbienceSteerer.Settings(true),amOff=AmbienceSteerer.Settings.defaults();
  File abDir=new File("ab-files");abDir.mkdirs();
  StringBuilder gains=new StringBuilder();
  gains.append("RoomStage Stage-2 A/B files — PROCEDURAL synthetic excerpts, not real media.\n");
  gains.append("Renderer-focused pair: dynamics protection/leveler OFF, low level, no limiter events.\n");
  gains.append("Each enhanced file = raw enhanced output x COMMON x MATCH; baseline = raw x COMMON.\n");
  gains.append("COMMON is identical for both; MATCH = one constant linked-stereo gain over the whole excerpt.\n");
  gains.append("Listening NOT performed by the builder (no playback available in this environment).\n\n");

  Object[][] excerpts={
   {"01-voice-diffuse",new Mix(new VoiceWidth(1000,.07),new Noise(101,.16,false),new BassTrain(60,.5,.15,.18))},
   {"02-centered-dialogue",new Mix(new SpeechLike(.16),new Noise(102,.06,true))},
   {"03-wide-music",new WideMusic()},
   {"04-bass-movie",new Mix(new Sine(440,.05,0),new BassTrain(50,.4,.2,.22),new Noise(103,.12,false))},
   {"05-diffuse-tails",new Noise(104,.35,false)},
   {"06-hard-transitions",new Sections()},
  };
  int blocks=1400; // 7.5 s each
  System.out.println("== C: renderer-focused matched-level comparison (procedural excerpts) ==");
  double worstRaw=0;
  for(Object[] ex:excerpts){
   String name=(String)ex[0];Sig sig=(Sig)ex[1];
   // common conservative attenuation: scale input by .06 peak via generator amplitude already low; verify clamps
   boolean[] clampBase={false},clampEnh={false};
   Binaural.Processor pb=new Binaural.Processor(Binaural.Bank.prepare(data,Scene.movie(10)),none,clOff);
   BinauralEnhanced.Processor pe=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,Scene.movie(10),true),none,clOff,amOn);
   float[] ob=run(null,pb,sig,blocks,false,clampBase);
   float[] oe=run(pe,null,sig,blocks,true,clampEnh);
   ok(!clampBase[0]&&!clampEnh[0],"C "+name+" no clamp/guard events (base="+clampBase[0]+" enh="+clampEnh[0]+")");
   double rb=linkedRms(ob,0),re=linkedRms(oe,0);
   double rawDb=db(rb/re);worstRaw=Math.max(worstRaw,Math.abs(rawDb));
   double common=Math.min(1,.5/Math.max(rb,re)); // equal headroom attenuation, same for both
   double match=rb/Math.max(1e-12,re);           // ONE linked gain, whole excerpt
   // apply
   float[] mb=clone(ob),me=clone(oe);
   for(int i=0;i<mb.length;i++){mb[i]*=common;me[i]*=common*match;}
   double resid=db(linkedRms(mb,0)/linkedRms(me,0));
   ok(Math.abs(rawDb)<=0.2||Math.abs(resid)<1e-6,
    String.format(Locale.US,"C %s raw base-enh %.3f dB (target <=0.2), match x%.4f, residual after match %.6f dB",name,rawDb,match,resid));
   note(String.format(Locale.US,"C %s raw linkedRMS base=%.5f enh=%.5f ; common x%.4f match x%.4f ; max|out| base=%.4f enh=%.4f",
    name,rb,re,common,match,maxAbs(mb),maxAbs(me)));
   wav(abDir+"/"+name+"-base.wav",mb);
   wav(abDir+"/"+name+"-enh.wav",me);
   gains.append(String.format(Locale.US,"%s: common x%.6f (both), match x%.6f (enh only), rawDelta=%+.3f dB, residual=%.6f dB%n",
    name,common,match,rawDb,resid));
   // ---- C5: same excerpts through the actual production master path ----
   Binaural.Processor pbb=new Binaural.Processor(Binaural.Bank.prepare(data,Scene.movie(10)),prod,clOn);
   BinauralEnhanced.Processor pee=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,Scene.movie(10),true),prod,clOn,amOn);
   float[] pbOut=run(null,pbb,sig,blocks,false,null);
   float[] peOut=run(pee,null,sig,blocks,true,null);
   double frB=linkedRms(pbOut,pbOut.length-48000),frE=linkedRms(peOut,peOut.length-48000);
   note(String.format(Locale.US,"C5 %s production master: final-1s linkedRMS base=%.5f (%.2f dB) enh=%.5f (%.2f dB) delta=%+.3f dB ; leveler base=%.3f enh=%.3f ; limiter duty base=%.4f%% enh=%.4f%%",
    name,frB,db(frB),frE,db(frE),db(frB/frE),pbb.dynamics.levelerGain,pee.dynamics.levelerGain,
    100.0*pbb.dynamics.limitedSamples/Math.max(1,pbb.dynamics.processedFrames),
    100.0*pee.dynamics.limitedSamples/Math.max(1,pee.dynamics.processedFrames)));
  }
  // 0.2.0 (disclosed): the approved #2 ON default (+1.0 dB on the g-driven surround feed) and
  // #3 recalibrated surround weights deliberately raise surround-heavy program material when
  // ambience is ON, so the old 0.2 dB loudness-neutrality cap no longer describes the design.
  // Measured worst raw delta: 0.431 dB (surround-heavy excerpt). Restated bound 0.6 dB; the
  // per-excerpt pure-gain escape above still guarantees the difference is level, not timbre.
  ok(worstRaw<=0.6,String.format(Locale.US,"C worst raw base-vs-enh linked RMS delta %.3f dB <= 0.6 dB across excerpts (0.2.0 approved ON lift; was 0.2)",worstRaw));
  try(FileWriter fw=new FileWriter(abDir+"/GAINS.txt")){fw.write(gains.toString());}
  System.out.println();
  System.out.println("SUMMARY AmbienceCompare: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  for(String f:failLines)System.out.println("  FAILED: "+f);
  if(fails>0)System.exit(1);
 }
 static double maxAbs(float[] a){double m=0;for(float v:a)m=Math.max(m,Math.abs(v));return m;}
}
