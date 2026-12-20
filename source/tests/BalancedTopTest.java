import in.roomstage.cinema.*;import java.util.*;import java.io.*;
/** Reference-vs-final volume, settings migration, derived-top routing/control regressions. */
public final class BalancedTopTest {
 static int checks;static void ok(boolean b,String s){if(!b)throw new AssertionError(s);checks++;System.out.println("PASS balanced: "+s);}
 static double db(double x){return 20*Math.log10(Math.max(1e-12,x));}
 static class Feed {
  int rate,ch;long frame;MasterDynamics d;MasterDynamics.Settings s;float[] b;double lastDb,independentPower;boolean ready;
  Feed(int r,int c,MasterDynamics.Settings settings){rate=r;ch=c;s=settings;d=new MasterDynamics(r,c,s);b=new float[32*c];}
  void go(double seconds,double amp){int frames=(int)Math.round(seconds*rate);double sum=0;int count=0;
   for(int base=0;base<frames;base+=32){int n=Math.min(32,frames-base);double raw=0;for(int i=0;i<n;i++){float x=(float)(amp*Math.sin(2*Math.PI*1000*(frame++)/rate));for(int c=0;c<ch;c++){b[i*ch+c]=x;raw+=x*x;}}boolean audible=raw/(n*ch)>=.0005*.0005;
    d.process(b,0,n,.5f,s);double p=0;for(int i=0;i<n*ch;i++){float x=b[i];if(!Float.isFinite(x)||Math.abs(x)>(s.protection?.944001:1.000001))throw new AssertionError("finite sample bound");p+=(double)x*x;}p/=n*ch;
    if(!ready&&audible){independentPower=p;ready=true;}else if(ready)independentPower+=(p-independentPower)*(1-Math.exp(-n/(rate*.2)));if(independentPower<1e-12)independentPower=0;
    if(base>frames-rate/2){sum+=p*n;count+=n;}
   }lastDb=db(Math.sqrt(sum/Math.max(1,count)));
  }
 }
 static double diff(float[][] a,float[][] b){double m=0;for(int j=0;j<a.length;j++)for(int n=0;n<a[j].length;n++)m=Math.max(m,Math.abs(a[j][n]-b[j][n]));return m;}
 static float[] render(Binaural.Bank bank,DialogueClarity.Settings clarity,int hz,boolean anti){Binaural.Processor p=new Binaural.Processor(bank,null,clarity);float[] in=new float[512],out=new float[512],all=new float[512*90];for(int b=0;b<90;b++){for(int n=0;n<256;n++){in[2*n]=(float)(.05*Math.sin(2*Math.PI*hz*(b*256+n)/48000.));in[2*n+1]=anti?-in[2*n]:in[2*n];}p.process(in,out);System.arraycopy(out,0,all,b*512,512);}return all;}
 static double rms(float[] a){double p=0;for(int i=8192;i<a.length;i++)p+=a[i]*a[i];return Math.sqrt(p/(a.length-8192));}
 static double arrayDiff(float[] a,float[] b){double m=0;for(int i=0;i<a.length;i++)m=Math.max(m,Math.abs(a[i]-b[i]));return m;}
 public static void main(String[] args)throws Exception{
  MasterDynamics.Settings off=new MasterDynamics.Settings(false,false,1),on=MasterDynamics.Settings.defaults();
  ok(on.outputDb==0,"new final volume defaults unity, not -6dB attenuation or automatic positive boost");
  for(String v:new String[]{"DYN1,1,1,1.0","DYN1,0,1,0.5","DYN1,1,0,0.8"}){MasterDynamics.Settings s=MasterDynamics.Settings.decode(v);ok(s.outputDb==0&&s.encode().startsWith("DYN2,"),"DYN1 migration retains flags/strength with independent volume0: "+v);}
  for(float vol:new float[]{-18,-6,0,3,6}){MasterDynamics.Settings s=new MasterDynamics.Settings(false,true,.37f,vol),back=MasterDynamics.Settings.decode(s.encode());ok(back.outputDb==vol&&!back.protection&&back.leveler&&back.strength==.37f,"DYN2 roundtrip "+vol);}
  ok(new MasterDynamics.Settings(true,true,1,Float.NaN).outputDb==0&&new MasterDynamics.Settings(true,true,1,100).outputDb==6,"nonfinite/overrange volume safe and bounded");
  for(int rate:new int[]{8000,44100,48000,96000})for(int ch:new int[]{1,2}){
   String tag=rate+"Hz/"+ch+"ch";Feed f=new Feed(rate,ch,on);f.go(30,.25);
   ok(Math.abs(f.d.referenceRmsDb+18)<.35,tag+" long-term measured reference within .35dB");ok(Math.abs(f.lastDb+18)<.4,tag+" independent final audio at unity volume within .4dB");
   ok(Math.abs(f.d.outputRmsDb-db(Math.sqrt(f.independentPower)))<.0001,tag+" final meter matches independent actual post-clamp EMA");
   double reference=f.d.referenceRmsDb,base=f.lastDb;
   f.s=new MasterDynamics.Settings(true,true,1,6);f.go(3,.25);
   ok(Math.abs(f.lastDb-base-6)<.15,tag+" +6dB final volume remains +6, not canceled by leveler");
   ok(Math.abs(f.d.referenceRmsDb-reference)<.15,tag+" final boost does not move/corrupt reference meter");
   ok(Math.abs(f.d.outputRmsDb-f.d.referenceRmsDb-6)<.15,tag+" displayed final/reference separation reflects knob");
   f.s=new MasterDynamics.Settings(true,true,1,-6);f.go(3,.25);ok(Math.abs(f.lastDb-base+6)<.15,tag+" -6dB final cut remains independent");
   f.s=new MasterDynamics.Settings(true,true,1,0);f.go(1,.25);ok(Math.abs(f.d.volumeGainDb)<.01,tag+" live volume returns smoothly to unity");
   f.go(20,.02);ok(f.d.levelerGain<=2.000001&&f.d.targetState==MasterDynamics.BOOST_LIMIT,tag+" truly quiet reference hits visible +6dB leveler bound");
   float g=f.d.levelerGain;f.go(.2,0);ok(f.d.levelerGain==g,tag+" short silence holds gain without target chasing");f.go(2,0);ok(f.d.levelerGain>=1&&f.d.levelerGain<1.0001&&f.d.feedbackTrimDb==0,tag+" sustained silence removes positive boost and resets calibration");
   f.s=off;f.go(.7,.1);ok(f.d.levelerGain==1,tag+" leveler OFF returns exact unity");
  }
  // Independent user volume remains active when leveler/protection are disabled.
  Feed v=new Feed(48000,2,new MasterDynamics.Settings(false,false,1,3));v.go(1,.1);ok(Math.abs(v.lastDb-(db(.1/Math.sqrt(2))+3))<.01,"both master switches OFF still honor independent final volume");
  v.s=new MasterDynamics.Settings(true,true,1,6);v.go(3,32);ok(v.d.targetState==MasterDynamics.PEAK_LIMITED,"large final overload exposes final PEAK LIMITED state");
  ok(Float.isFinite(v.d.referenceRmsDb)&&Math.abs(v.d.feedbackTrimDb)<=3,"overload preserves finite bounded reference calibration");
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));
  for(int mode:new int[]{9,10}){
   Scene s=Scene.movie(mode);ok(!s.topEnabled&&!s.active(Scene.TOP)&&s.active(5),"mode "+mode+" top defaults OFF; existing bass bus stays active");
   String[] old=s.encode().split(",");old[0]="ROOM2";String legacy=String.join(",",Arrays.copyOf(old,59));Scene migrated=Scene.decode(legacy);ok(migrated.mode==mode&&migrated.trim==-6&&!migrated.topEnabled&&migrated.x[8]==s.x[8],"mode "+mode+" ROOM2 migration preserves legacy layout/listener/trim, top OFF");
   Binaural.Bank original=Binaural.Bank.prepare(data,s);s.topEnabled=true;ok(s.active(Scene.TOP)&&s.y[Scene.TOP]>s.y[Scene.LISTENER],"mode "+mode+" additional top source is active and elevated");
   Binaural.Bank withTop=Binaural.Bank.prepare(data,s);ok(diff(original.r,withTop.r)>1e-5,"mode "+mode+" top switch changes actual high-band FIRs");
   double lowError=0;for(int p=0;p<4;p++)for(int k=0;k<512;k++)lowError=Math.max(lowError,Math.abs(original.r[p][k]+original.lowR[p][k]-withTop.r[p][k]-withTop.lowR[p][k]));
   ok(lowError<1e-6,"mode "+mode+" top rebudget leaves original low-band bass/front allocation unchanged");
   ok(Math.abs(withTop.centerR[0][8]/original.centerR[0][8]-2f/3)<.00001,"mode "+mode+" clarity center transfer tracks reduced center budget");
   Scene only=s.copy();only.solo[Scene.TOP]=true;Binaural.Bank top=Binaural.Bank.prepare(data,only);
   ok(rms(render(top,DialogueClarity.Settings.defaults(),1000,false))>1e-5,"mode "+mode+" top solo outputs real rendered mono content");
   ok(rms(render(top,DialogueClarity.Settings.defaults(),1000,true))<1e-8,"mode "+mode+" anti-phase input cancels from mid-derived top");
   ok(arrayDiff(render(top,DialogueClarity.Settings.defaults(),1000,false),render(top,new DialogueClarity.Settings(true,1),1000,false))<1e-8,"mode "+mode+" dialogue EQ does not leak into solo top");
   Scene moved=only.copy();moved.x[Scene.TOP]=1.4f;ok(diff(top.r,Binaural.Bank.prepare(data,moved).r)>1e-5,"mode "+mode+" top position controls actual HRTF");
   moved=only.copy();moved.db[Scene.TOP]=-6;ok(diff(top.r,Binaural.Bank.prepare(data,moved).r)>1e-5,"mode "+mode+" top level changes actual filter");
   moved=only.copy();moved.mute[Scene.TOP]=true;ok(rms(render(Binaural.Bank.prepare(data,moved),DialogueClarity.Settings.defaults(),1000,false))==0,"mode "+mode+" top mute with top solo silences it");
   Scene snap=s.copy();snap.x[Scene.TOP]=.9f;snap.db[Scene.TOP]=-4;snap.mute[Scene.TOP]=true;ok(Scene.decode(snap.encode()).encode().equals(snap.encode()),"mode "+mode+" ROOM3 retains all top controls and old controls");
   Scene bassOld=Scene.movie(mode);bassOld.solo[5]=true;Scene bassNew=bassOld.copy();bassNew.topEnabled=true;ok(diff(Binaural.Bank.prepare(data,bassOld).lowR,Binaural.Bank.prepare(data,bassNew).lowR)==0,"mode "+mode+" exact existing solo bass filters unchanged, no new sub");
   // With modern dynamics OFF and volume0, old pre-trim must not secretly attenuate output.
   Scene a=Scene.movie(mode),b=a.copy();b.trim=0;Binaural.Processor pa=new Binaural.Processor(Binaural.Bank.prepare(data,a),off),pb=new Binaural.Processor(Binaural.Bank.prepare(data,b),off);float[] in=new float[512],oa=new float[512],ob=new float[512];Arrays.fill(in,.01f);double error=0;for(int i=0;i<100;i++){pa.process(in,oa);pb.process(in,ob);error=Math.max(error,arrayDiff(oa,ob));}ok(error==0,"mode "+mode+" modern path has no hidden -6dB legacy pre-trim");
   // Safety/control changes through real app processor, top ON and clarity ON.
   s.topEnabled=true;Binaural.Processor live=new Binaural.Processor(Binaural.Bank.prepare(data,s),on,new DialogueClarity.Settings(true,.5f));Random rng=new Random(mode);for(int block=0;block<200;block++){live.dynamicsSettings=new MasterDynamics.Settings(block%4!=0,block%3!=0,(block%11)/10f,(block%49)*.5f-18);for(int i=0;i<512;i++)in[i]=(rng.nextFloat()-.5f)*8;live.process(in,oa);float ceiling=live.dynamicsSettings.protection?.944001f:1.000001f;for(float x:oa)if(!Float.isFinite(x)||Math.abs(x)>ceiling)throw new AssertionError("combined bounds");}ok(true,"mode "+mode+" top/dialogue/final-volume/live toggles stay finite/sample-bounded");
  }
  for(int mode=0;mode<=8;mode++){Scene a=new Scene();a.mode=mode;Scene b=a.copy();b.topEnabled=true;b.solo[Scene.TOP]=true;Binaural.Bank aa=Binaural.Bank.prepare(data,a),bb=Binaural.Bank.prepare(data,b);ok(!b.active(Scene.TOP)&&diff(aa.r,bb.r)==0,"legacy mode "+mode+" ignores movie-only top including its solo flag");}
  System.out.println("PASS: "+checks+" balanced reference/final volume/top/routing/migration checks. No Android/device/listening validation.");
 }
}
