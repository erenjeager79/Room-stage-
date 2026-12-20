import in.roomstage.cinema.*;import java.util.*;import java.io.*;
/** Sequence-based acceptance for corrected controller; not phone listening tests. */
public final class LevelerFixTest {
 static int checks;static final MasterDynamics.Settings LEVEL=new MasterDynamics.Settings(false,true,1),BOTH=MasterDynamics.Settings.defaults(),OFF=new MasterDynamics.Settings(false,false,1);
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);checks++;System.out.println("PASS fix: "+s);}
 static final class Feed {
  int rate,ch;long frame;MasterDynamics d;float[] buf;MasterDynamics.Settings settings;double maxJump=0,last=0;
  Feed(int r,int c,MasterDynamics.Settings s){rate=r;ch=c;settings=s;d=new MasterDynamics(r,c,s);buf=new float[32*c];}
  double go(double seconds,float amp){return go(seconds,amp,0);}
  double go(double seconds,float amp,double skipSeconds){int frames=(int)Math.round(seconds*rate),skip=(int)Math.round(skipSeconds*rate),count=0;double power=0;for(int start=0;start<frames;start+=32){int n=Math.min(32,frames-start);for(int f=0;f<n;f++){float x=(float)(amp*Math.sin(2*Math.PI*1000*(frame++)/rate));for(int c=0;c<ch;c++)buf[f*ch+c]=x*(c==0?1:.7f);}d.process(buf,0,n,.5f,settings);for(int f=0;f<n;f++){double v=buf[f*ch];maxJump=Math.max(maxJump,Math.abs(v-last));last=v;if(start+f>=skip){power+=v*v;count++;}}}return count==0?0:Math.sqrt(power/count);}
 }
 static double db(double rms){return 20*Math.log10(rms/MasterDynamics.TARGET_RMS);}
 static float[] steady(MasterDynamics.Settings s){MasterDynamics d=new MasterDynamics(48000,2,s);float[] block=new float[512];for(int b=0;b<1600;b++){for(int n=0;n<256;n++)block[2*n]=block[2*n+1]=(float)(.04*Math.sin(2*Math.PI*1000*(b*256+n)/48000.));d.process(block,0,256,.5f,s);}return block;}
 public static void main(String[] args)throws Exception{
  for(int rate:new int[]{8000,44100,48000,96000})for(int channels:new int[]{1,2}){
   String tag=rate+"Hz/"+channels+"ch";Feed f=new Feed(rate,channels,BOTH);f.go(10,.03f);float before=f.d.levelerGain;double rms=f.go(.10,.8f,.05);ok(Math.abs(db(rms))<2,tag+" quiet->loud controlled within 2dB target during 50–100ms, observed "+db(rms)+"dB");ok(f.d.levelerGain<before*.35,tag+" loud onset rapidly removes retained quiet boost");
   f.go(2,.8f);float low=f.d.levelerGain;f.go(.10,.03f);ok(f.d.levelerGain>low*1.15,tag+" continuous correction promptly removes attenuation on quiet passage (supersedes 0.10/0.11 slow recovery policy)");f.go(8,.03f);ok(f.d.levelerGain>1.8&&f.d.levelerGain<=2,tag+" sustained quiet material recovers gradually within +6dB cap");
   float quietGain=f.d.levelerGain;f.go(.20,0);ok(f.d.levelerGain==quietGain,tag+" brief 200ms speech pause holds gain");f.go(1.8,0);ok(f.d.levelerGain>=1&&f.d.levelerGain<1.0002,tag+" sustained silence bleeds positive boost to unity");ok(f.d.detectorDb==-120,tag+" sustained silence invalidates stale RMS estimate");
   double resumed=f.go(.10,.8f,.05);ok(Math.abs(db(resumed))<2,tag+" loud restart after silence uses fresh detection, "+db(resumed)+"dB");
   f.go(2,.8f);float attenuated=f.d.levelerGain;f.go(2,0);ok(f.d.levelerGain==attenuated,tag+" silence never raises previously attenuated gain");
   f.go(.05,.0001f);ok(f.d.levelerGain==attenuated,tag+" subfloor noise cannot pump gain");
   f.settings=OFF;f.go(.7,.1f);ok(f.d.levelerGain==1,tag+" OFF finite ramp still reaches exact unity");
  }
  Feed f=new Feed(48000,2,BOTH);double loudRms=0,quietRms=0;for(int cycle=0;cycle<12;cycle++){f.go(.5,.04f);quietRms=f.go(.5,.04f);f.go(.15,.7f);loudRms=f.go(.35,.7f);f.go(.25,0);}System.out.println("MEASURE repeated cycles loud RMS target error="+db(loudRms)+"dB feedback="+f.d.feedbackTrimDb+"dB");ok(db(loudRms)<2,"repeated speech/pause/loud cycles do not retain seconds of excessive loudness");ok(Float.isFinite(f.d.levelerGain)&&f.d.levelerGain>=MasterDynamics.MIN_GAIN&&f.d.levelerGain<=2,"repeated cycles retain bounded stable gain");
  // Explicitly report rather than hide first-onset limitation: no lookahead means
  // earliest samples may be much louder than target, even with a safe sample ceiling.
  f=new Feed(48000,2,BOTH);f.go(10,.03f);double initial=f.go(.020,.8f);System.out.printf(Locale.US,"LIMITATION: first 0–20ms of abrupt 28.5dB source step is %+.2fdB relative RMS target; no lookahead/zero-overshoot promise.%n",db(initial));ok(initial<.944001,"first onset still obeys sample ceiling (not steady RMS target)");
  // Controller bypass: prove no hidden replacement of the peak protection.
  MasterDynamics d=new MasterDynamics(48000,2,OFF);float[] in={.12345f,-.23456f};float[] original=in.clone();d.process(in,0,1,.5f,OFF);ok(Arrays.equals(in,original),"both OFF remains exact below-full-scale passthrough");
  for(int n=0;n<3000;n++){in[0]=4;in[1]=1;d.process(in,0,1,.5f,BOTH);if(Math.abs(in[0])>.944001||!Float.isFinite(in[0]))throw new AssertionError("hot output");}ok(true,"new controller + existing protection never exceeds .944 on tested hot input");
  d.reset();ok(d.levelerGain==1&&d.detectorDb==-120,"reset clears new detector/hold/pause states");
  // Live enable/disable and strength while changing level and scene estimate.
  d=new MasterDynamics(48000,2,BOTH);Random rng=new Random(1010);float[] block=new float[512];for(int b=0;b<600;b++){MasterDynamics.Settings s=b%9==0?OFF:new MasterDynamics.Settings(true,b%7!=0,(b%11)/10f);for(int n=0;n<512;n++)block[n]=(rng.nextFloat()-.5f)*(b%8==0?12:.5f);d.process(block,0,256,b%3==0?5:.5f,s);float ceiling=s.protection?.944001f:1.000001f;for(float x:block)if(!Float.isFinite(x)||Math.abs(x)>ceiling)throw new AssertionError("switch overflow");}ok(true,"rapid toggles/strength/chain-estimate changes remain finite and sample-bounded");
  // Actual processor path, not just a utility module.
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));for(int mode:new int[]{9,10}){Binaural.Bank bank=Binaural.Bank.prepare(data,Scene.movie(mode));Binaural.Processor p=new Binaural.Processor(bank,BOTH,DialogueClarity.Settings.defaults());float[] input=new float[512],out=new float[512];long frame=0;double energy=0;int count=0;for(int b=0;b<2100;b++){float amp=b<1875?.03f:.8f;for(int n=0;n<256;n++){float x=(float)(amp*Math.sin(2*Math.PI*1000*(frame++)/48000.));input[2*n]=input[2*n+1]=x;}p.process(input,out);for(float x:out)if(!Float.isFinite(x)||Math.abs(x)>.944001)throw new AssertionError("processor bound");if(b>=1950){for(float x:out){energy+=x*x;count++;}}}double rms=Math.sqrt(energy/count);ok(Math.abs(db(rms))<2,"actual mode "+mode+" live-master path settles loud section within 2dB RMS target");}
  System.out.println("PASS: "+checks+" corrective sequence/pause/recovery/actual-path checks. Not Android capture/listening/latency/battery acceptance.");
 }
}
