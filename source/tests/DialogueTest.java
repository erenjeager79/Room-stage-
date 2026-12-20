import in.roomstage.cinema.*;import java.util.*;import java.io.*;
/** Independent response, automation, pre-render reference and source-isolation tests. */
public final class DialogueTest {
 static int checks;static final DialogueClarity.Settings OFF=DialogueClarity.Settings.defaults(),ON=new DialogueClarity.Settings(true,1),HALF=new DialogueClarity.Settings(true,.5f);
 static final MasterDynamics.Settings DYN_OFF=new MasterDynamics.Settings(false,false,1);
 static void ok(boolean b,String text){if(!b)throw new AssertionError(text);checks++;System.out.println("PASS dialogue: "+text);}
 static double max(float[] a,float[] b){double e=0;for(int n=0;n<a.length;n++)e=Math.max(e,Math.abs(a[n]-b[n]));return e;}
 static double rms(float[] a,int from){double e=0;for(int n=from;n<a.length;n++)e+=a[n]*a[n];return Math.sqrt(e/(a.length-from));}
 static final class RefBiquad {
  double b0,b1,b2,a1,a2,x1,x2,y1,y2;
  RefBiquad(double hz,double db,double q){double A=Math.pow(10,db/40),w=2*Math.PI*hz/48000,alpha=Math.sin(w)/(2*q),a0=1+alpha/A;b0=(1+alpha*A)/a0;b1=(-2*Math.cos(w))/a0;b2=(1-alpha*A)/a0;a1=(-2*Math.cos(w))/a0;a2=(1-alpha/A)/a0;}
  double sample(double x){double y=b0*x+b1*x1+b2*x2-a1*y1-a2*y2;x2=x1;x1=x;y2=y1;y1=y;return y;}
 }
 static double responseDb(int hz,float strength){double[] h=new double[2];DialogueClarity.response(hz,h);return 20*Math.log10(Math.hypot(1+strength*(h[0]-1),strength*h[1]));}
 static double runTone(int hz,float strength){DialogueClarity d=new DialogueClarity();DialogueClarity.Settings s=new DialogueClarity.Settings(true,strength);float[] in=new float[256],delta=new float[256];double x=0,y=0;for(int b=0;b<100;b++){for(int n=0;n<256;n++)in[n]=(float)(.05*Math.sin(2*Math.PI*hz*(b*256+n)/48000.));d.process(in,delta,256,s);if(b>40)for(int n=0;n<256;n++){x+=in[n]*in[n];double v=in[n]+delta[n];y+=v*v;}}return 10*Math.log10(y/x);}
 static float[] render(Binaural.Bank bank,DialogueClarity.Settings clarity,int kind,int hz){Binaural.Processor p=new Binaural.Processor(bank,DYN_OFF,clarity);float[] input=new float[512],out=new float[512],result=new float[512*80];for(int b=0;b<80;b++){for(int n=0;n<256;n++){float l=(float)(.03*Math.sin(2*Math.PI*hz*(b*256+n)/48000.));input[2*n]=l;input[2*n+1]=kind==0?l:kind==1?-l:(float)(.025*Math.sin(2*Math.PI*hz*1.27*(b*256+n)/48000.));}p.process(input,out);System.arraycopy(out,0,result,b*512,512);}return result;}
 public static void main(String[] args)throws Exception{
  ok(!OFF.enabled&&OFF.strength==.5f,"new control defaults OFF / saved strength 50%, preserving Ship1 sound");
  ok(DialogueClarity.Settings.decode(ON.encode()).encode().equals(ON.encode()),"settings roundtrip");
  for(String v:new String[]{null,"","DIA1,wrong,.4","DIA1,1,NaN","DIA1,0,-8","DIA1,1,7"}){DialogueClarity.Settings s=DialogueClarity.Settings.decode(v);ok(Float.isFinite(s.strength)&&s.strength>=0&&s.strength<=1,"settings bounded: "+v);}
  ok(responseDb(300,1)<-3.7&&responseDb(300,1)>-4.1,"full-strength de-mud near 300 Hz is about -4 dB");
  ok(responseDb(3200,1)>3.8&&responseDb(3200,1)<4.1,"full-strength presence near 3.2 kHz is about +4 dB");
  ok(responseDb(2000,1)>1&&responseDb(5000,1)>1,"presence bell covers the 2–5 kHz region");
  ok(Math.abs(responseDb(1,1))<.001&&Math.abs(responseDb(23999,1))<.001,"filter returns to unity at DC/Nyquist boundaries");
  for(int hz:new int[]{50,100,300,1000,2000,3200,5000,10000})for(float amount:new float[]{.5f,1}){double measured=runTone(hz,amount),expected=responseDb(hz,amount);ok(Math.abs(measured-expected)<.035,"measured mono stem EQ agrees with analytic response: "+hz+"Hz @ "+amount+", "+measured+" dB");}
  DialogueClarity d=new DialogueClarity();float[] in=new float[256],delta=new float[256];Arrays.fill(in,.04f);d.process(in,delta,256,ON);ok(Math.abs(d.currentMix-256/4800f)<1e-6,"enable begins 100 ms linear wet ramp");
  for(int b=0;b<18;b++)d.process(in,delta,256,ON);ok(d.currentMix==1,"enable reaches exact full wet in 100ms");
  for(int b=0;b<19;b++)d.process(in,delta,256,OFF);ok(d.currentMix==0,"disable reaches exact dry in 100ms");
  d.process(in,delta,256,OFF);ok(rms(delta,0)==0,"settled OFF returns exact zero correction");
  d.reset();ok(d.currentMix==0&&d.processedFrames==0,"reset clears EQ and automation state");
  // Direct-form-I equation independently validates the production transposed filters and ramp.
  d=new DialogueClarity();RefBiquad mud=new RefBiquad(300,-4,.8),presence=new RefBiquad(3200,4,.8);Random rng=new Random(901);double error=0;int frame=0;
  for(int b=0;b<50;b++){for(int n=0;n<256;n++)in[n]=(rng.nextFloat()-.5f)*.2f;d.process(in,delta,256,ON);for(int n=0;n<256;n++){double eq=presence.sample(mud.sample(in[n])),mix=Math.min(1,(++frame)/4800.);error=Math.max(error,Math.abs(delta[n]-(eq-in[n])*mix));}}
  ok(error<1e-7,"production filter/ramp agrees with independent difference equation, max error="+error);
  // Warm even when bypassed: after warmup, enabling must not cold-start filter state.
  DialogueClarity warm=new DialogueClarity(),always=new DialogueClarity();float[] a=new float[256],b=new float[256];double warmError=0;for(int block=0;block<70;block++){for(int n=0;n<256;n++)in[n]=(float)(.05*Math.sin(2*Math.PI*300*(block*256+n)/48000.));warm.process(in,a,256,block<50?OFF:ON);always.process(in,b,256,ON);if(block>=69)warmError=Math.max(warmError,max(a,b));}ok(warmError<1e-8,"bypassed filters remain warm before enable");
  d=new DialogueClarity();for(int block=0;block<100;block++){for(int n=0;n<256;n++)in[n]=n%5==0?Float.NaN:n%5==1?Float.POSITIVE_INFINITY:n%5==2?Float.MAX_VALUE:-100;d.process(in,delta,256,block%2==0?ON:HALF);for(float v:delta)if(!Float.isFinite(v))throw new AssertionError("nonfinite EQ");}ok(true,"pathological input/rapid strength changes cannot poison EQ state");
  Binaural.Dataset dataset=new Binaural.Dataset(new FileInputStream(args[0]));
  for(int mode:new int[]{9,10}){
   Scene scene=Scene.movie(mode);Binaural.Bank bank=Binaural.Bank.prepare(dataset,scene);
   ok(bank.centerR!=null&&bank.centerR.length==2,"mode "+mode+" has an actual mono-to-two-ear center correction HRIR");
   float[] off=render(bank,OFF,0,3200),on=render(bank,ON,0,3200);ok(max(off,on)>1e-5,"mode "+mode+" center clarity changes actual rendered audio");
   double mudRatio=rms(render(bank,ON,0,300),8192)/rms(render(bank,OFF,0,300),8192),presRatio=rms(on,8192)/rms(off,8192);System.out.println("MEASURE mode "+mode+" complete-mix RMS ratio EQ/Off: 300Hz="+mudRatio+", 3200Hz="+presRatio);ok(Math.abs(mudRatio-1)>1e-4&&Math.abs(presRatio-1)>1e-4,"mode "+mode+" complete rendered mix responds to center-only EQ (phase-dependent)");
   ok(max(render(bank,OFF,1,1000),render(bank,ON,1,1000))<1e-9,"mode "+mode+" pure side/anti-phase input has no center correction with dynamics OFF");
   for(int source=0;source<8;source++)if(scene.active(source)&&source!=0){Scene solo=scene.copy();solo.solo[source]=true;Binaural.Bank only=Binaural.Bank.prepare(dataset,solo);ok(max(render(only,OFF,2,1000),render(only,ON,2,1000))<1e-9,"mode "+mode+" source "+source+" solo is untouched by center EQ");}
   Scene mute=scene.copy();mute.mute[0]=true;Binaural.Bank noCenter=Binaural.Bank.prepare(dataset,mute);ok(max(render(noCenter,OFF,0,3200),render(noCenter,ON,0,3200))<1e-9,"mode "+mode+" center mute removes all clarity contribution");
   Scene bypass=scene.copy();bypass.enabled=false;Binaural.Bank dry=Binaural.Bank.prepare(dataset,bypass);ok(max(render(dry,OFF,0,3200),render(dry,ON,0,3200))<1e-9,"mode "+mode+" spatial bypass excludes center correction");
   // Center-only measurement demonstrates EQ is before the HRIR and retains its response.
   Scene center=scene.copy();center.solo[0]=true;Binaural.Bank cb=Binaural.Bank.prepare(dataset,center);for(int hz:new int[]{300,3200}){double measured=20*Math.log10(rms(render(cb,ON,0,hz),8192)/rms(render(cb,OFF,0,hz),8192));ok(Math.abs(measured-responseDb(hz,1))<.04,"mode "+mode+" isolated center retains pre-render EQ response at "+hz+"Hz");}
   // Source geometry and gain apply to correction through the center HRIR, not a fixed speaker.
   Scene moved=center.copy();moved.x[0]=1.1f;moved.z[0]=.3f;Binaural.Bank mb=Binaural.Bank.prepare(dataset,moved);ok(max(render(cb,ON,0,3200),render(mb,ON,0,3200))>1e-5,"mode "+mode+" center position changes corrected center sound");
   ok(bank.dialogueChainPeak>=bank.chainPeak&&bank.peakWithDialogue(0)==bank.chainPeak,"mode "+mode+" extra EQ headroom metadata is neutral when OFF");
   // Independent time-domain delta convolution across blocks, using dataset interpolation directly.
   Binaural.Processor actual=new Binaural.Processor(bank,null,ON),base=new Binaural.Processor(bank);float[] input=new float[512],actualOut=new float[512],baseOut=new float[512];int frames=256*40;float[] history=new float[frames],irL=new float[256],irR=new float[256];dataset.interpolate(0,0,irL,irR);RefBiquad c1=new RefBiquad(300,-4,.8),c2=new RefBiquad(3200,4,.8);float lpL=0,lpR=0;double maxErr=0;
   for(int block=0;block<40;block++){for(int n=0;n<256;n++){float l=(rng.nextFloat()-.5f)*.05f,r=(rng.nextFloat()-.5f)*.05f;input[2*n]=l;input[2*n+1]=r;lpL+=.01558524f*(l-lpL);lpR+=.01558524f*(r-lpR);float high=.5f*((l-lpL)+(r-lpR));int t=block*256+n;history[t]=(float)((c2.sample(c1.sample(high))-high)*Math.min(1,(t+1)/4800.));}actual.process(input,actualOut);base.process(input,baseOut);for(int n=0;n<256;n++)for(int ear=0;ear<2;ear++){int t=block*256+n;double correction=0;float[] ir=ear==0?irL:irR;for(int k=0;k<256&&k<=t;k++)correction+=history[t-k]*ir[k]*.24*bank.trim;maxErr=Math.max(maxErr,Math.abs(actualOut[2*n+ear]-(baseOut[2*n+ear]+correction)));}}
   ok(maxErr<2e-7,"mode "+mode+" pre-render center correction matches independent HRIR convolution, max error="+maxErr);
   // On -> Off returns to the unmodified renderer, including correction FIR tail.
   actual=new Binaural.Processor(bank,DYN_OFF,ON);base=new Binaural.Processor(bank,DYN_OFF,OFF);for(int block=0;block<80;block++){for(int n=0;n<512;n++)input[n]=(rng.nextFloat()-.5f)*.04f;if(block==40)actual.dialogueSettings=OFF;actual.process(input,actualOut);base.process(input,baseOut);}ok(max(actualOut,baseOut)<1e-9,"mode "+mode+" settled OFF plus tail returns exactly to Ship1 signal");
   // Combined production path with frozen master at high source gains.
   Scene hot=scene.copy();hot.trim=0;Arrays.fill(hot.db,6);Binaural.Bank hotBank=Binaural.Bank.prepare(dataset,hot);actual=new Binaural.Processor(hotBank,MasterDynamics.Settings.defaults(),ON);for(int block=0;block<180;block++){for(int n=0;n<256;n++){input[2*n]=(float)(Math.sin(2*Math.PI*3200*(block*256+n)/48000.));input[2*n+1]=input[2*n];}actual.process(input,actualOut);for(float v:actualOut)if(!Float.isFinite(v)||Math.abs(v)>.944001)throw new AssertionError("unsafe combined output");}ok(actual.dynamics.autoPreampDb<0,"mode "+mode+" EQ + frozen Ship1 dynamics remain sample-bounded under aggressive settings");
   for(int block=0;block<80;block++){actual.dialogueSettings=block%3==0?OFF:block%3==1?ON:HALF;actual.process(input,actualOut);for(float v:actualOut)if(!Float.isFinite(v)||Math.abs(v)>.944001)throw new AssertionError("toggle combined output");}ok(true,"mode "+mode+" rapid live clarity toggles remain finite/bounded");
  }
  for(int mode=0;mode<=8;mode++){Scene s=new Scene();s.mode=mode;Binaural.Bank bank=Binaural.Bank.prepare(dataset,s);ok(bank.centerR==null&&max(render(bank,OFF,2,1000),render(bank,ON,2,1000))<1e-9,"legacy mode "+mode+" remains unchanged by clarity control");}
  System.out.println("PASS: "+checks+" Ship 2 dialogue EQ/automation/source-isolation/pre-render/integration checks. NOT device listening, UI, capture, latency or battery validation.");
 }
}
