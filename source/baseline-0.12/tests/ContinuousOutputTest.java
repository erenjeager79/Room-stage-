import in.roomstage.cinema.*;import java.util.*;import java.io.*;
/** Dynamic output acceptance. Every 50ms output window is measured from actual samples.
 * Run same harness on the archived 0.11 class for comparison, not only steady tones. */
public final class ContinuousOutputTest {
 static int checks;static boolean baseline=Boolean.getBoolean("baseline");
 static void ok(boolean b,String s){if(!baseline&&!b)throw new AssertionError(s);checks++;System.out.println((b?"PASS continuous: ":"BASELINE FAIL: ")+s);}
 static double db(double rms){return 20*Math.log10(Math.max(1e-12,rms));}
 static class Feed {
  final int rate,ch;long frame;MasterDynamics d;float[] buf;MasterDynamics.Settings settings=MasterDynamics.Settings.defaults();
  ArrayList<Double> windows=new ArrayList<>(),meterWindows=new ArrayList<>();double energy=0;int count=0;int waveform=0;
  Feed(int r,int c){rate=r;ch=c;d=new MasterDynamics(r,c,settings);buf=new float[32*c];}
  double go(double seconds,double amp){int total=(int)Math.round(seconds*rate);double e=0;int k=0;windows.clear();meterWindows.clear();energy=0;count=0;
   for(int base=0;base<total;base+=32){int n=Math.min(32,total-base);for(int i=0;i<n;i++){
    double t=frame++/(double)rate;
    double wave=waveform==0?Math.sin(2*Math.PI*997*t):(Math.sin(2*Math.PI*181*t)+.4*Math.sin(2*Math.PI*733*t)+.25*Math.sin(2*Math.PI*2371*t))/1.1;
    double x=amp*wave;
    for(int c=0;c<ch;c++)buf[i*ch+c]=(float)(x*(c==0?1:.7));
   }
   d.process(buf,0,n,.5f,settings);
   for(int i=0;i<n;i++){
    for(int c=0;c<ch;c++){float x=buf[i*ch+c];if(!Float.isFinite(x)||Math.abs(x)>.944001)throw new AssertionError("finite ceiling");energy+=x*x;e+=x*x;k++;}count++;
    if(count>=rate/20){windows.add(db(Math.sqrt(energy/(count*ch))));meterWindows.add((double)d.outputRmsDb);energy=0;count=0;}
   }}return db(Math.sqrt(e/Math.max(1,k)));
  }
 }
 static double percentile(ArrayList<Double> a,double p){ArrayList<Double>x=new ArrayList<>(a);Collections.sort(x);return x.get(Math.min(x.size()-1,(int)Math.floor(p*(x.size()-1))));}
 public static void main(String[] args)throws Exception{
  for(int rate:new int[]{8000,44100,48000,96000})for(int ch:new int[]{1,2}){
   Feed f=new Feed(rate,ch);String tag=rate+"Hz/"+ch+"ch";f.go(2,.8);
   f.go(.6,.14);double worst=0;for(int i=4;i<f.windows.size();i++)worst=Math.max(worst,Math.abs(f.windows.get(i)+18));
   System.out.printf(Locale.US,"MEASURE screenshot-style %s output windows %s; gain %.4f control %.3f%n",tag,f.windows,f.d.levelerGain,f.d.feedbackTrimDb);
   ok(worst<2,tag+" loud-to-quiet: every 50ms window after 200ms within 2dB, worst="+worst);
   ok(f.d.levelerGain>1,tag+" removes stale attenuation and actually amplifies reachable quiet section");
   // No long settling segment: continuously repeat changing levels every 300-600ms.
   ArrayList<Double> errors=new ArrayList<>(),meterErrors=new ArrayList<>(),allErrors=new ArrayList<>();double min=100,max=-200;
   double[] amps={.7,.14,.4,.18,.6,.25,.8,.16};
   for(int cycle=0;cycle<6;cycle++)for(int segment=0;segment<amps.length;segment++){
    f.go(segment%2==0?.4:.6,amps[segment]);
    for(int i=0;i<f.windows.size();i++){allErrors.add(Math.abs(f.windows.get(i)+18));meterErrors.add(Math.abs(f.meterWindows.get(i)+18));}
    for(int i=2;i<f.windows.size();i++){double out=f.windows.get(i);errors.add(Math.abs(out+18));min=Math.min(min,out);max=Math.max(max,out);}
   }
   double p95=percentile(errors,.95);System.out.printf(Locale.US,"MEASURE changing %s windows %d p95 abs-error %.3f dB worst %.3f range %.3f dB%n",tag,errors.size(),p95,Collections.max(errors),max-min);
   System.out.printf(Locale.US,"MEASURE whole-timeline %s all-window p95 %.3f worst %.3f; visible200ms-meter p95 %.3f worst %.3f dB (NO transition exclusion)%n",tag,percentile(allErrors,.95),Collections.max(allErrors),percentile(meterErrors,.95),Collections.max(meterErrors));
   ok(percentile(allErrors,.95)<4.5,tag+" ALL independently measured 50ms windows including abrupt transitions have p95 abs error <4.5dB");
   ok(percentile(meterErrors,.95)<3,tag+" shared visible output meter p95 <3dB across ALL changing windows including transitions");
   ok(p95<3,tag+" changing passages p95 abs error <3dB outside first100ms; observed="+p95);
   ok(Collections.max(errors)<5,tag+" no sustained >5dB dip/overshoot beyond first100ms");
   // Unreachable content must not be excluded silently or force illegal gain.
   f.go(.8,.02);ok(f.d.levelerGain<=2.000001&&f.d.outputRmsDb<-25&&f.d.targetState==MasterDynamics.BOOST_LIMIT,tag+" genuinely unreachable quiet segment reports boost cap");
   float g=f.d.levelerGain;f.go(.2,0);ok(f.d.levelerGain==g,tag+" short true silence holds gain, never chases -18");
   f.go(1.8,0);ok(f.d.levelerGain>=1&&f.d.levelerGain<1.0002,tag+" sustained silence removes positive gain");
   f.go(.5,.7);ok(Math.abs(f.windows.get(f.windows.size()-1)+18)<2,tag+" restart recovers without stale gain");
   // Multi-tone changing envelope, including frequent downward changes.
   f.waveform=1;errors.clear();for(int cycle=0;cycle<6;cycle++)for(double amp:new double[]{.6,.14,.35,.18}){f.go(.5,amp);for(int i=3;i<f.windows.size();i++)errors.add(Math.abs(f.windows.get(i)+18));}
   System.out.printf(Locale.US,"MEASURE multi-tone %s p95 %.3f worst %.3f dB%n",tag,percentile(errors,.95),Collections.max(errors));
   ok(percentile(errors,.95)<3,tag+" multi-tone changing envelope p95 <3dB after150ms");
  }
  // Actual spatial path with target-reachable segments selected using dry processed RMS.
  Binaural.Dataset dataset=new Binaural.Dataset(new FileInputStream(args[0]));
  for(int mode:new int[]{9,10})for(boolean clarity:new boolean[]{false,true}){
   Binaural.Bank bank=Binaural.Bank.prepare(dataset,Scene.movie(mode));
   Binaural.Processor p=new Binaural.Processor(bank,MasterDynamics.Settings.defaults(),new DialogueClarity.Settings(clarity,.5f));
   float[] in=new float[512],out=new float[512];long frame=0;ArrayList<Double> errors=new ArrayList<>();
   // 15 cycles, each 1.28s; compare each independently measured 64ms window.
   for(int cycle=0;cycle<15;cycle++)for(float amp:new float[]{.8f,.35f,.65f,.4f}){
    double e=0;int count=0;
    for(int block=0;block<60;block++){
     for(int n=0;n<256;n++){float x=(float)(amp*Math.sin(2*Math.PI*997*(frame++)/48000.));in[2*n]=in[2*n+1]=x;}p.process(in,out);
     for(float x:out){if(!Float.isFinite(x)||Math.abs(x)>.944001)throw new AssertionError("production ceiling");e+=x*x;count++;}
     if(block%12==11){double level=db(Math.sqrt(e/count));if(block>=35)errors.add(Math.abs(level+18));e=0;count=0;}
    }
   }
   System.out.printf(Locale.US,"MEASURE actual mode %d clarity %s dynamic p95 %.3f worst %.3f dB%n",mode,clarity,percentile(errors,.95),Collections.max(errors));
   ok(percentile(errors,.95)<2.5,"actual mode "+mode+" clarity "+clarity+" dynamic p95 <2.5dB after128ms");
  }
  System.out.println((baseline?"BASELINE: ":"PASS: ")+checks+" continuous changing-output checks. Actual float output; NOT listening/device validation. Baseline mode="+baseline);
 }
}
