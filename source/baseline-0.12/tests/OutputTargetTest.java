import in.roomstage.cinema.*;import java.io.*;import java.util.*;
/** Output-window tracking tests, actual-sample metering, cap/limiter anti-windup.
 * No Android/player/listening conclusions. */
public final class OutputTargetTest {
 static int checks;static final MasterDynamics.Settings BOTH=MasterDynamics.Settings.defaults(),LEVEL=new MasterDynamics.Settings(false,true,1),OFF=new MasterDynamics.Settings(false,false,1);
 static void ok(boolean b,String t){if(!b)throw new AssertionError(t);checks++;System.out.println("PASS target: "+t);}
 static final class Feed {
  final int rate,ch;long time=0;final MasterDynamics d;MasterDynamics.Settings settings;float[] block;double independentPower=0;boolean ready=false;double lastRms=0;
  Feed(int rate,int ch,MasterDynamics.Settings s){this.rate=rate;this.ch=ch;settings=s;d=new MasterDynamics(rate,ch,s);block=new float[32*ch];}
  double run(double seconds,float amp,float chain,int kind){int total=(int)Math.round(rate*seconds);double energy=0;int samples=0;
   for(int base=0;base<total;base+=32){int n=Math.min(32,total-base);double raw=0;for(int i=0;i<n;i++){double x=kind==0?Math.sin(2*Math.PI*1000*time/rate):kind==1?1:(Math.sin(2*Math.PI*137*time/rate)+.35*Math.sin(2*Math.PI*1703*time/rate))/1.35;time++;for(int c=0;c<ch;c++){float v=(float)(amp*x*(c==0?1:.7));block[i*ch+c]=v;raw+=(double)v*v;}}
    boolean audible=raw/(n*ch)>=(double)MasterDynamics.SILENCE*MasterDynamics.SILENCE;
    d.process(block,0,n,chain,settings);double p=0;for(int i=0;i<n*ch;i++){float v=block[i];if(!Float.isFinite(v)||Math.abs(v)>(settings.protection?.944001:1.000001))throw new AssertionError("sample ceiling");p+=(double)v*v;}
    p/=n*ch;if(!ready&&audible){ready=true;independentPower=p;}else if(ready)independentPower+=(p-independentPower)*(1-Math.exp(-n/(rate*.20)));if(independentPower<1e-12)independentPower=0;
    if(base>=Math.max(0,total-rate/2)){energy+=p*n; samples+=n;}
   }lastRms=Math.sqrt(energy/Math.max(1,samples));return lastRms;
  }
 }
 static double db(double rms){return 20*Math.log10(Math.max(1e-12,rms));}
 public static void main(String[] args)throws Exception{
  for(int rate:new int[]{8000,44100,48000,96000})for(int ch:new int[]{1,2}){
   String tag=rate+"Hz/"+ch+"ch";Feed f=new Feed(rate,ch,BOTH);
   for(float amplitude:new float[]{.12f,.25f,.7f}){double output=f.run(12,amplitude,.5f,0);double error=-18-db(output);System.out.printf(Locale.US,"MEASURE %s inputAmp %.3f output %.3fdBFS target -18 error %+.3fdB feedback %+.3fdB status %d%n",tag,amplitude,db(output),error,f.d.feedbackTrimDb,f.d.targetState);
    ok(Math.abs(error)<.35,tag+" reachable output within .35dB of fixed target at amplitude "+amplitude);
    ok(Math.abs(f.d.outputRmsDb-db(Math.sqrt(f.independentPower)))<.0001,tag+" meter matches independent final-output sample EMA");
    ok(Math.abs(f.d.targetErrorDb-(-18-f.d.outputRmsDb))<.0001,tag+" error sign/magnitude are target minus measured output");
    ok(f.d.targetState==MasterDynamics.TRACKING,tag+" reports actual target tracking");
   }
   f.run(8,.02f,.5f,0);ok(f.d.targetState==MasterDynamics.BOOST_LIMIT,tag+" unreachable quiet signal explicitly reports BOOST LIMIT");ok(f.d.levelerGain<=2.000001&&f.d.outputRmsDb<-25,tag+" quiet target does not override +6dB cap");
   float trim=f.d.feedbackTrimDb;f.run(8,.02f,.5f,0);ok(Math.abs(f.d.feedbackTrimDb-trim)<.0001,tag+" boost-cap anti-windup holds feedback trim");
   f.run(2,0,.5f,0);ok(f.d.targetState==MasterDynamics.SILENT&&f.d.feedbackTrimDb==0,tag+" silence freezes/rearms feedback instead of chasing target");
   f.run(12,.3f,2,0);ok(Math.abs(f.d.outputRmsDb+18)<.35,tag+" target closes over applied auto-preamp gain, not raw input meter");
   ok(f.d.autoPreampDb<0,tag+" actual filter-headroom attenuation remains active");
  }
  Feed f=new Feed(48000,2,BOTH);f.run(15,.35f,.5f,2);ok(Math.abs(f.d.outputRmsDb+18)<.4,"measured-output tracking works on two-tone speech-like envelope, not just one sine");
  ok(Math.abs(f.d.feedbackTrimDb)>.015,"real measured-output servo controls full level correction");
  // Exact output meter when safety limiter engages: final actual samples, not pre-limiter estimate.
  f=new Feed(48000,2,OFF);f.run(1,0,.5f,1);f.settings=BOTH;f.run(3,32,.5f,1);ok(f.d.targetState==MasterDynamics.PEAK_LIMITED,"overloaded source explicitly reports PEAK LIMITED");
  ok(Math.abs(f.d.outputRmsDb-db(Math.sqrt(f.independentPower)))<.0001,"post-limiter meter verified during heavy limiting");
  float trim=f.d.feedbackTrimDb;f.run(3,32,.5f,1);ok(f.d.feedbackTrimDb<=trim+.0001,"positive feedback cannot chase safety-limiter attenuation");
  // Too-loud material can hit lower leveler gain bound without peak limiting.
  f=new Feed(48000,1,BOTH);f.run(12,2,.5f,1);ok(f.d.targetState==MasterDynamics.CUT_LIMIT,"unreachable loud target explicitly reports CUT LIMIT");ok(f.d.levelerGain>=MasterDynamics.MIN_GAIN-.000001,"output target respects minimum .178 level gain");
  trim=f.d.feedbackTrimDb;f.run(5,2,.5f,1);ok(Math.abs(f.d.feedbackTrimDb-trim)<.0001,"cut-limit anti-windup prevents runaway negative integration");
  f=new Feed(48000,2,new MasterDynamics.Settings(true,true,.5f));f.run(12,.3f,.5f,0);ok(f.d.targetState==MasterDynamics.PARTIAL_STRENGTH&&f.d.feedbackTrimDb==0,"partial strength honestly reports fixed target not enforced");
  f.settings=OFF;f.run(.8,.1f,.5f,0);ok(f.d.targetState==MasterDynamics.DISABLED&&f.d.levelerGain==1,"OFF still returns to exact unity with measured meter active");
  f.d.reset();ok(f.d.outputRmsDb==-120&&f.d.feedbackTrimDb==0&&f.d.targetErrorDb==0,"reset clears output detector/servo state");
  // Target tracking stability; no continuing drift/hunting on stable material.
  f=new Feed(48000,2,BOTH);f.run(15,.2f,.5f,0);double min=10,max=-150;for(int second=0;second<20;second++){f.run(1,.2f,.5f,0);min=Math.min(min,f.d.outputRmsDb);max=Math.max(max,f.d.outputRmsDb);}ok(max-min<.25,"stable signal output variation over 20s remains below .25dB in test");
  // Dynamic sequence including possible target-limit sections. Peak bound always holds.
  f=new Feed(48000,2,BOTH);for(int cycle=0;cycle<8;cycle++){f.run(1,.02f,.5f,0);f.run(.2,0,.5f,0);f.run(.3,.8f,.5f,0);f.run(1,.18f,.5f,2);}ok(Float.isFinite(f.d.outputRmsDb)&&f.d.feedbackTrimDb>=20*Math.log10(MasterDynamics.MIN_GAIN)-.001&&f.d.feedbackTrimDb<=20*Math.log10(MasterDynamics.MAX_GAIN)+.001,"repeated changing passages retain full-authority correction within gain bounds");
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));for(int mode:new int[]{9,10})for(boolean clarity:new boolean[]{false,true}){
   Binaural.Bank bank=Binaural.Bank.prepare(data,Scene.movie(mode));Binaural.Processor p=new Binaural.Processor(bank,BOTH,new DialogueClarity.Settings(clarity,.5f));float[] input=new float[512],output=new float[512];long frame=0;double energy=0;int count=0;
   for(int block=0;block<3000;block++){float amplitude=block<800?.02f:block<1500?.7f:.35f;for(int n=0;n<256;n++){float x=(float)(amplitude*Math.sin(2*Math.PI*1000*(frame++)/48000.));input[2*n]=input[2*n+1]=x;}p.process(input,output);for(float x:output)if(!Float.isFinite(x)||Math.abs(x)>.944001)throw new AssertionError("production ceiling");if(block>=2800){for(float x:output){energy+=x*x;count++;}}}
   double measured=db(Math.sqrt(energy/count));ok(Math.abs(measured+18)<.4,"actual mode "+mode+" clarity "+clarity+" measured final samples track fixed target: "+measured+"dBFS");
   ok(p.dynamics.targetState==MasterDynamics.TRACKING,"actual mode "+mode+" exposes tracking status");
  }
  System.out.println("PASS: "+checks+" output-target/meter/anti-windup/strength/stability/actual-path checks. NOT Android, acoustic SPL, listening or latency validation.");
 }
}
