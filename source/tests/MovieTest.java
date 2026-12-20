import in.roomstage.cinema.*;
import java.io.*;import java.util.*;
/** Production matrix/FIR/processor tests. No Android device or listening claims. */
public final class MovieTest {
 static int checks=0;static Binaural.Dataset data;
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);checks++;System.out.println("PASS cinema: "+s);}
 static double max(float[][] a,float[][] b){double d=0;for(int p=0;p<a.length;p++)for(int k=0;k<a[p].length;k++)d=Math.max(d,Math.abs(a[p][k]-b[p][k]));return d;}
 static double diff(Binaural.Bank a,Binaural.Bank b){return Math.max(max(a.r,b.r),max(a.lowR,b.lowR));}
 static float[] run(Scene scene,int hz,int kind){Binaural.Processor p=new Binaural.Processor(Binaural.Bank.prepare(data,scene));float[] in=new float[512],out=new float[512],result=new float[512*50];for(int b=0;b<50;b++){for(int n=0;n<256;n++){double t=(b*256+n)/48000.;in[2*n]=(float)(.04*Math.sin(2*Math.PI*hz*t));in[2*n+1]=kind==0?in[2*n]:kind==1?-in[2*n]:(float)(.03*Math.sin(2*Math.PI*(hz*1.31)*t));}p.process(in,out);System.arraycopy(out,0,result,b*512,512);}return result;}
 static double rms(float[] a){double e=0;for(int n=8192;n<a.length;n++)e+=a[n]*a[n];return Math.sqrt(e/(a.length-8192));}
 static void independentAdd(Scene s,float[][] paths,int input,int source,float weight){
  double x=s.x[source]-s.x[8],y=s.y[source]-s.y[8],z=s.z[source]-s.z[8];
  float[] l=new float[256],r=new float[256];data.interpolate(Math.toDegrees(Math.atan2(-x,z))+s.facing,Math.toDegrees(Math.atan2(y,Math.hypot(x,z))),l,r);
  double g=s.gain(source)*Math.min(1,1.2/Math.max(.35,Math.sqrt(x*x+y*y+z*z)))*weight;
  for(int n=0;n<256;n++){paths[2*input][n]+=l[n]*g;paths[2*input+1][n]+=r[n]*g;}
 }
 static Binaural.Bank independentBank(Scene s){
  // Independent speaker/send table; compare all four complex full/LP paths.
  float[][] main=new float[4][256],low=new float[4][256];
  for(int c=0;c<2;c++){
   independentAdd(s,main,c,2+c,s.mode==9?.70f:.64f);
   independentAdd(s,main,c,0,.24f/2);
   int[] speakers=s.mode==9?new int[]{6,7}:new int[]{1,4,6,7};
   for(int n=0;n<speakers.length;n++){
    float v=s.mode==9?.18f:.24f*(n<2?1-s.rear:s.rear);
    if((n&1)==1)v=-v;if(c==1)v=-v;
    independentAdd(s,main,c,speakers[n],v*s.width/2);
   }
   independentAdd(s,low,c,2+c,.85f);independentAdd(s,low,c,5,.15f);
  }
  for(int p=0;p<4;p++)for(int k=0;k<256;k++)low[p][k]-=main[p][k];
  return new Binaural.Bank(main,low,(float)Math.pow(10,s.trim/20),s.enabled);
 }
 public static void main(String[] args)throws Exception{
  try(InputStream in=new FileInputStream(args[0])){data=new Binaural.Dataset(in);}
  for(int mode:new int[]{Scene.MOVIE_51,Scene.MOVIE_71}){
   Scene s=Scene.movie(mode);String tag=mode==9?"5.1-style":"7.1-style";int assigned=0;for(int n=0;n<8;n++)if(s.active(n))assigned++;
   ok(assigned==(mode==9?6:8),tag+" has exactly six/eight active virtual sources");
   ok(s.trim==-6&&s.enabled&&s.width==.8f,tag+" starts with conservative defaults");
   ok(s.name(0).equals("Center mid")&&s.name(5).equals("Bass bus"),tag+" does not label derived mid/LF as recovered dialogue/LFE");
   ok(s.routingLabel().contains("stereo-derived"),tag+" label states stereo-derived");
   for(int n=0;n<8;n++)ok(s.y[n]==s.y[8],tag+" source "+n+" defaults to ear height");
   ok(s.z[2]>0&&s.z[3]>0&&s.z[6]<0&&s.z[7]<0,tag+" front/back locations correct");
   ok(Scene.decode(s.encode()).encode().equals(s.encode()),tag+" ROOM2 roundtrip preserves enum and layout");
   s.width=.43f;s.rear=.32f;s.trim=-12;s.facing=-25;s.x[0]=.3f;s.db[6]=-5;s.mute[3]=true;
   Binaural.Bank actual=Binaural.Bank.prepare(data,s),expected=independentBank(s);
   ok(diff(actual,expected)<2e-6,tag+" production matrix agrees with independent send table, including changed controls");
   s=Scene.movie(mode);Binaural.Bank all=Binaural.Bank.prepare(data,s);double[][] sum=new double[4][512],sumLow=new double[4][512];
   for(int source=0;source<8;source++){
    if(!s.active(source))continue;
    Scene only=s.copy();only.solo[source]=true;Binaural.Bank b=Binaural.Bank.prepare(data,only);
    ok(rms(run(only,source==5?50:1000,2))>1e-6,tag+" source "+source+" solo produces audio");
    Scene mute=s.copy();mute.mute[source]=true;ok(diff(all,Binaural.Bank.prepare(data,mute))>1e-5,tag+" mute "+source+" changes actual filters");
    Scene move=s.copy();move.x[source]+=.55f;move.z[source]+=.43f;ok(diff(all,Binaural.Bank.prepare(data,move))>1e-5,tag+" position "+source+" changes actual filters");
    Scene level=s.copy();level.db[source]=-6;ok(diff(all,Binaural.Bank.prepare(data,level))>1e-5,tag+" level "+source+" changes actual filters");
    for(int p=0;p<4;p++)for(int k=0;k<512;k++){sum[p][k]+=b.r[p][k];sumLow[p][k]+=b.lowR[p][k];}
   }
   double sumError=0;for(int p=0;p<4;p++)for(int k=0;k<512;k++){sumError=Math.max(sumError,Math.abs(sum[p][k]-all.r[p][k]));sumError=Math.max(sumError,Math.abs(sumLow[p][k]-all.lowR[p][k]));}
   ok(sumError<2e-6,tag+" sum of solos equals full scene without automatic gain reallocation");
   for(int source:mode==9?new int[]{6,7}:new int[]{1,4,6,7}){
    Scene only=s.copy();only.solo[source]=true;
    ok(rms(run(only,1000,0))<1e-9,tag+" mono cancels from difference source "+source);
    ok(rms(run(only,1000,1))>1e-6,tag+" anti-phase material reaches difference source "+source);
    only.width=0;ok(rms(run(only,1000,2))<1e-9,tag+" zero difference level silences source "+source);
   }
   Scene mid=s.copy();mid.solo[0]=true;ok(rms(run(mid,1000,1))<1e-9,tag+" anti-phase cancels from center mid");ok(rms(run(mid,1000,0))>1e-6,tag+" mono reaches center mid");
   Scene sub=s.copy();sub.solo[5]=true;Binaural.Bank bass=Binaural.Bank.prepare(data,sub);double e=0;for(float[] row:bass.r)for(float v:row)e+=v*v;
   ok(e==0&&bass.lowR!=null,tag+" bass bus has low contribution only, no fullband feed");
   double ratio=rms(run(sub,3000,0))/rms(run(sub,50,0));ok(ratio<.15,tag+" bass 3kHz/50Hz rejection="+ratio);
   Scene mute=s.copy();Arrays.fill(mute.mute,true);Binaural.Bank silence=Binaural.Bank.prepare(data,mute);ok(rms(run(mute,500,2))==0&&silence.dryL==0&&silence.dryR==0,tag+" all mute silences wet and compensated bypass");
   Scene face=s.copy();face.facing=45;ok(diff(all,Binaural.Bank.prepare(data,face))>.001,tag+" facing changes filter geometry");
   // Collapse all directions and use width=1: opposing difference terms cancel.
   Scene same=s.copy();same.width=1;for(int n=0;n<8;n++){same.x[n]=0;same.y[n]=1.3f;same.z[n]=1.2f;}Binaural.Bank composite=Binaural.Bank.prepare(data,same);Scene front=same.copy();front.mode=0;Binaural.Bank reference=Binaural.Bank.prepare(data,front);float g=mode==9?.82f:.76f;double error=0;
   for(int p=0;p<4;p++)for(int k=0;k<512;k++){error=Math.max(error,Math.abs(composite.r[p][k]-g*reference.r[p][k]));error=Math.max(error,Math.abs(composite.lowR[p][k]-(1-g)*reference.r[p][k]));}
   ok(error<2e-6,tag+" co-located matrix has bounded summed high band and complementary unity low band");
   ok(Float.isFinite(all.dryL)&&Float.isFinite(all.dryR)&&all.dryL<=1&&all.dryR<=1,tag+" bypass energy compensation finite and <=1");
   Binaural.Processor dsp=new Binaural.Processor(all);float[] input=new float[512],out=new float[512];for(int n=0;n<input.length;n++)input[n]=n%7==0?Float.NaN:n%7==1?Float.POSITIVE_INFINITY:n%2==0?Float.MAX_VALUE:-100;
   for(int b=0;b<40;b++){dsp.process(input,out);for(float v:out)if(!Float.isFinite(v)||Math.abs(v)>.891252f)throw new AssertionError("unsafe cinema output");}ok(true,tag+" pathological input is finite and respects sample ceiling");
   Scene bypass=s.copy();bypass.enabled=false;Binaural.Bank dry=Binaural.Bank.prepare(data,bypass);dsp.pending=dry;for(int b=0;b<20;b++){dsp.process(input,out);for(float v:out)if(!Float.isFinite(v)||Math.abs(v)>.891252f)throw new AssertionError("unsafe cinema bypass");}ok(dsp.settled(dry),tag+" bypass settles with bounded output");
   if(mode==9){Scene idle=s.copy();idle.solo[1]=true;ok(diff(all,Binaural.Bank.prepare(data,idle))<1e-8,"inactive 5.1 side solo does not mute the active scene");}
   else {Scene split=s.copy();split.rear=0;split.solo[6]=true;ok(rms(run(split,1000,2))<1e-9,"7.1 zero back share silences backs");split=s.copy();split.rear=.1f;ok(diff(all,Binaural.Bank.prepare(data,split))>.001,"7.1 back share changes actual filters");}
  }
  Binaural.Bank a=Binaural.Bank.prepare(data,Scene.movie(9)),b=Binaural.Bank.prepare(data,Scene.movie(10));ok(diff(a,b)>.001,"5.1/7.1 produce distinct processing, not just different labels");
  Binaural.Processor dsp=new Binaural.Processor(a);dsp.pending=b;float[] signal=new float[512],out=new float[512];Arrays.fill(signal,.01f);for(int n=0;n<7;n++)dsp.process(signal,out);ok(!dsp.settled(b),"movie switch not falsely acknowledged before eight blocks");dsp.process(signal,out);ok(dsp.settled(b),"movie switch acknowledged at completed eight-block crossfade");
  dsp.pending=a;dsp.process(signal,out);dsp.pending=b;for(int n=0;n<20;n++)dsp.process(signal,out);ok(dsp.settled(b),"rapid mode changes settle on newest bank");
  // Coefficient-budget arithmetic across the full user range, before per-source dB.
  for(float width:new float[]{0,.25f,.8f,1})for(float rear:new float[]{0,.1f,.4166667f,.5f}){double h51=.70+.12+2*.09*width,h71=.64+.12+2*.12*width*(1-rear)+2*.12*width*rear;ok(h51<=1.000001&&h71<=1.000001,"matrix abs-send budgets <=1 at width="+width+" rear="+rear);}
  System.out.println("PASS: "+checks+" Cinema matrix/DSP/scene checks. NOT on-device capture, UI, listening, latency or compatibility verification.");
 }
}
