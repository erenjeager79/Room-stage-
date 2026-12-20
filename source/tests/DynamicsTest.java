import in.roomstage.cinema.*;import java.util.*;import java.io.*;
/** Executes the same master module and Binaural.Processor used by app/demo/helper. */
public final class DynamicsTest {
 static int checks;static final MasterDynamics.Settings OFF=new MasterDynamics.Settings(false,false,1),LEVEL=new MasterDynamics.Settings(false,true,1),SAFE=new MasterDynamics.Settings(true,false,1),BOTH=MasterDynamics.Settings.defaults();
 static void ok(boolean b,String text){if(!b)throw new AssertionError(text);checks++;System.out.println("PASS dynamics: "+text);}
 static float[] run(MasterDynamics d,int rate,int channels,double seconds,float amplitude,float estimate,MasterDynamics.Settings s,boolean sine){int frames=(int)(seconds*rate);float[] b=new float[256*channels];for(int pos=0;pos<frames;pos+=256){int n=Math.min(256,frames-pos);for(int f=0;f<n;f++)for(int c=0;c<channels;c++)b[f*channels+c]=sine?(float)(amplitude*Math.sin(2*Math.PI*1000*(pos+f)/rate)):amplitude;d.process(b,0,n,estimate,s);}return b;}
 static double rms(float[] a){double e=0;for(float v:a)e+=v*v;return Math.sqrt(e/a.length);}
 static double diff(float[] a,float[] b){double e=0;for(int n=0;n<a.length;n++)e=Math.max(e,Math.abs(a[n]-b[n]));return e;}
 static float[][] diag(float v){float[][] h=new float[4][256];h[0][0]=h[3][0]=v;return h;}
 public static void main(String[] args)throws Exception{
  ok(BOTH.protection&&BOTH.leveler&&BOTH.strength==1,"pair ON / strength 100% defaults");
  ok(MasterDynamics.Settings.decode(BOTH.encode()).encode().equals(BOTH.encode()),"settings roundtrip");
  for(String bad:new String[]{null,"","x","DYN1,1,1,NaN","DYN1,no,1,.4","DYN1,0,1,2"}){MasterDynamics.Settings s=MasterDynamics.Settings.decode(bad);ok(Float.isFinite(s.strength)&&s.strength>=0&&s.strength<=1,"invalid settings bounded: "+bad);}
  for(int rate:new int[]{8000,44100,48000,96000})for(int channels:new int[]{1,2}){
   String tag=rate+"Hz/"+channels+"ch";MasterDynamics d=new MasterDynamics(rate,channels,LEVEL);
   float[] out=run(d,rate,channels,8,.03f,.5f,LEVEL,true);ok(d.levelerGain>1.90&&d.levelerGain<=2.00001,tag+" quiet content reaches +6dB cap");
   double expected=.03*Math.sqrt(.5)*2;ok(Math.abs(rms(out)-expected)<.004,tag+" quiet signal is raised, not merely a UI badge");
   d=new MasterDynamics(rate,channels,LEVEL);out=run(d,rate,channels,10,.125f,.5f,LEVEL,true);ok(Math.abs(20*Math.log10(rms(out)/MasterDynamics.TARGET_RMS))<1.2,tag+" reachable steady material is within 1.2dB of target (asymmetric detector)");
   d=new MasterDynamics(rate,channels,LEVEL);out=run(d,rate,channels,10,.8f,.5f,LEVEL,true);ok(Math.abs(20*Math.log10(rms(out)/MasterDynamics.TARGET_RMS))<1.2&&d.levelerGain<1,tag+" loud material attenuates within 1.2dB of target");
   d=new MasterDynamics(rate,channels,LEVEL);run(d,rate,channels,10,1,.5f,LEVEL,false);ok(d.levelerGain>=MasterDynamics.MIN_GAIN-.00001&&d.levelerGain<.186,tag+" attenuation never exceeds -15dB cap");
   d=new MasterDynamics(rate,channels,LEVEL);run(d,rate,channels,4,.03f,.5f,LEVEL,false);float gain=d.levelerGain,detector=d.detectorDb;run(d,rate,channels,4,0,.5f,LEVEL,false);ok(d.levelerGain>=1&&d.levelerGain<1.0001&&d.detectorDb==-120,tag+" sustained silence clears stale detector and retained boost");
   run(d,rate,channels,2,.0001f,.5f,LEVEL,false);ok(d.levelerGain>=1&&d.levelerGain<1.0001,tag+" subfloor noise does not raise gain");
   run(d,rate,channels,.7,.03f,.5f,OFF,false);ok(d.levelerGain==1,tag+" OFF returns to exact unity in <=0.6s");
   float[] normal=new float[256*channels];Random rng=new Random(47);for(int n=0;n<normal.length;n++)normal[n]=(rng.nextFloat()-.5f)*.3f;float[] copy=normal.clone();d.process(normal,0,256,.5f,OFF);ok(Arrays.equals(normal,copy),tag+" OFF settled float signal is bit-identical");
  }
  MasterDynamics d=new MasterDynamics(48000,2,LEVEL);float[] block=new float[64];Arrays.fill(block,.1f);d.process(block,0,32,.5f,LEVEL);Arrays.fill(block,.4f);for(int k=0;k<3000;k++){Arrays.fill(block,.4f);d.process(block,0,32,.5f,LEVEL);}double expectedPower=.16+(.01-.16)*Math.exp(-1);ok(Math.abs(d.detectorDb-10*Math.log10(expectedPower))<1e-4,"RMS EMA has measured 2s time constant");
  d=new MasterDynamics(48000,2,LEVEL);for(int k=0;k<1500;k++){for(int n=0;n<32;n++){block[2*n]=.05f;block[2*n+1]=.10f;}d.process(block,0,32,.5f,LEVEL);}double ratioError=0;for(int n=0;n<32;n++)ratioError=Math.max(ratioError,Math.abs(block[2*n+1]-2*block[2*n]));ok(ratioError<1e-7,"linked leveler preserves L/R ratio");
  MasterDynamics full=new MasterDynamics(48000,1,LEVEL),half=new MasterDynamics(48000,1,new MasterDynamics.Settings(false,true,.5f));run(full,48000,1,8,.1f,.5f,LEVEL,false);run(half,48000,1,8,.1f,.5f,new MasterDynamics.Settings(false,true,.5f),false);ok(Math.abs(half.levelerGain-(1+(full.levelerGain-1)*.5))<.045,"strength interpolates correction around unity");
  d=new MasterDynamics(48000,1,SAFE);run(d,48000,1,.1,4,4,SAFE,false);ok(Math.abs(d.autoPreampDb-20*Math.log10(.225))<1e-5,"auto-preamp uses chain gain estimate");ok(d.limitedSamples==0,"predictable gain overload handled by preamp without sample limiter duty");
  d=new MasterDynamics(48000,2,SAFE);Random rng=new Random(6201);float[] in=new float[512];for(int b=0;b<300;b++){for(int n=0;n<512;n++)in[n]=(rng.nextFloat()-.5f)*24;in[0]=Float.NaN;in[1]=Float.POSITIVE_INFINITY;in[2]=Float.MAX_VALUE;d.process(in,0,256,1,SAFE);for(float v:in)if(!Float.isFinite(v)||Math.abs(v)>.944001f)throw new AssertionError("sample ceiling");}ok(true,"hot/nonfinite input is finite and bounded by .944 ceiling");
  d=new MasterDynamics(48000,2,SAFE);in=new float[]{2,.5f};d.process(in,0,1,.5f,SAFE);ok(Math.abs(in[0]/in[1]-4)<1e-5&&Math.abs(in[0])<=.944001f,"soft knee and peak gain are stereo-linked");
  d=new MasterDynamics(48000,1,SAFE);float[] one={.949f};d.process(one,0,1,.5f,SAFE);double start=.944/.949;for(int n=0;n<3840;n++){one[0]=.1f;d.process(one,0,1,.5f,SAFE);}double expectedGain=1+(start-1)*Math.exp(-1);ok(Math.abs(one[0]/.1-expectedGain)<.00004,"limiter gain releases with 80ms time constant");
  d=new MasterDynamics(48000,1,LEVEL);float[] jump=new float[256];Arrays.fill(jump,.03f);d.process(jump,0,256,.5f,LEVEL);double maxJump=0;for(int n=1;n<256;n++)maxJump=Math.max(maxJump,Math.abs(jump[n]-jump[n-1]));ok(maxJump<.00001,"32-frame gain updates interpolate per sample without zipper steps");
  d=new MasterDynamics(48000,1,LEVEL);run(d,48000,1,4,.03f,.5f,LEVEL,false);float last=d.levelerGain*.03f;Arrays.fill(jump,.03f);d.process(jump,0,256,.5f,OFF);ok(Math.abs(jump[0]-last)<.00001,"leveler OFF starts a glide, not a gain jump");
  for(int channels:new int[]{1,2}){
   d=new MasterDynamics(48000,channels,OFF);short[] pcm=new short[256*channels],result=new short[pcm.length];for(int n=0;n<pcm.length;n++)pcm[n]=(short)(n*117);d.processPcm16(pcm,0,result,0,256,48000,channels,2,.5f,OFF);ok(Arrays.equals(pcm,result),"PCM16 "+channels+"ch OFF passthrough is exact");
   int format=d.processPcm16(pcm,0,result,0,256,48000,channels,4,.5f,BOTH);ok(format==MasterDynamics.NOT_SET&&Arrays.equals(pcm,result),"unsupported encoding returns NOT_SET, does not reinterpret data");
  }
  ok(MasterDynamics.pcm16Format(48000,6,2)==MasterDynamics.NOT_SET&&MasterDynamics.pcm16Format(48000,8,2)==MasterDynamics.NOT_SET,"multichannel format is NOT_SET");
  d=new MasterDynamics(48000,1,OFF);short[] six=new short[]{1,-2,3,-4,5,-6},sixOut=new short[6];ok(d.processPcm16(six,0,sixOut,0,1,48000,6,2,1,BOTH)==-1&&Arrays.equals(six,sixOut),"unsupported channel count passes original PCM words through");
  boolean rejected=false;try{d.process(new float[1],0,Integer.MAX_VALUE,1,OFF);}catch(IllegalArgumentException e){rejected=true;}ok(rejected,"oversized frame count is rejected without integer overflow");
  // Production integration: exact linear renderer + same master, not a parallel demo path.
  Binaural.Dataset dataset=new Binaural.Dataset(new FileInputStream(args[0]));
  for(int mode:new int[]{9,10}){
   Scene neutral=Scene.movie(mode);neutral.trim=0;Binaural.Bank bank=Binaural.Bank.prepare(dataset,neutral);Binaural.Processor actual=new Binaural.Processor(bank,BOTH),raw=new Binaural.Processor(bank);MasterDynamics reference=new MasterDynamics(48000,2,BOTH);float[] input=new float[512],out=new float[512],expected=new float[512];double err=0;
   for(int b=0;b<80;b++){for(int n=0;n<512;n++)input[n]=(rng.nextFloat()-.5f)*.03f;actual.process(input,out);raw.process(input,expected);reference.process(expected,0,256,bank.chainPeak,BOTH);err=Math.max(err,diff(out,expected));}
   ok(err<2e-6,"mode "+mode+" app constructor matches independent post-render master chain, error="+err);
   ok(actual.dynamics!=null&&actual.dynamics.processedFrames==80*256,"mode "+mode+" actually executes master dynamics");
   actual=new Binaural.Processor(bank,OFF);raw=new Binaural.Processor(bank);err=0;for(int b=0;b<12;b++){Arrays.fill(input,.01f);actual.process(input,out);raw.process(input,expected);err=Math.max(err,diff(out,expected));}ok(err<1e-7,"mode "+mode+" both OFF preserves spatial output below ceiling");
   Scene aggressive=Scene.movie(mode);aggressive.trim=0;Arrays.fill(aggressive.db,6);bank=Binaural.Bank.prepare(dataset,aggressive);actual.pending=bank;actual.dynamicsSettings=BOTH;for(int b=0;b<200;b++){for(int n=0;n<512;n++)input[n]=n%4<2?1:-1;actual.process(input,out);for(float v:out)if(!Float.isFinite(v)||Math.abs(v)>.944001f)throw new AssertionError("hot actual renderer");}ok(actual.settled(bank)&&actual.dynamics.autoPreampDb<0,"mode "+mode+" aggressive scene/source levels use auto-preamp and bounded output");
   actual.dynamicsSettings=OFF;for(int b=0;b<140;b++){Arrays.fill(input,.01f);actual.process(input,out);}ok(actual.dynamics.levelerGain==1&&actual.dynamics.autoPreampDb==0,"mode "+mode+" live OFF reaches exact unity without renderer restart");
   for(int b=0;b<160;b++){actual.dynamicsSettings=b%4==0?OFF:b%4==1?SAFE:b%4==2?LEVEL:BOTH;Arrays.fill(input,.03f);actual.process(input,out);float ceiling=actual.dynamicsSettings.protection?.944001f:1.000001f;for(float v:out)if(!Float.isFinite(v)||Math.abs(v)>ceiling)throw new AssertionError("toggle output");}ok(true,"mode "+mode+" rapid live toggles remain finite and sample-bounded");
  }
  Binaural.Bank unity=new Binaural.Bank(diag(1),1,true),gain4=new Binaural.Bank(diag(4),1,true);ok(Math.abs(unity.chainPeak-1)<1e-6&&Math.abs(gain4.chainPeak-4)<1e-6,"prepared filter response estimates known unity/fourfold chain gain");
  // All-muted spatial bypass must remain silent even with leveler maximum gain.
  Scene muted=Scene.movie(9);Arrays.fill(muted.mute,true);muted.enabled=false;Binaural.Processor silent=new Binaural.Processor(Binaural.Bank.prepare(dataset,muted),BOTH);float[] nonzero=new float[512],out=new float[512];Arrays.fill(nonzero,.1f);for(int n=0;n<30;n++)silent.process(nonzero,out);ok(rms(out)==0,"master dynamics never resurrects all-muted audio");
  System.out.println("PASS: "+checks+" Ship 1 current-dynamics/format/integration checks. No Android/device/listening/latency/battery validation.");
 }
}
