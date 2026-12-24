// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import java.io.*;
import java.nio.*;
/** Measured-HRIR overlap-save. Filter preparation is off the playback worker. */
public final class Binaural {
 public static final int B=256,N=512;
 public static final class FFT {
  final int[] rev=new int[N];final float[] cos=new float[N/2],sin=new float[N/2];
  public FFT(){for(int i=0;i<N;i++)rev[i]=Integer.reverse(i) >>> 23;for(int i=0;i<N/2;i++){cos[i]=(float)Math.cos(2*Math.PI*i/N);sin[i]=(float)Math.sin(2*Math.PI*i/N);}}
  public void run(float[] r,float[] im,boolean inv){for(int i=0;i<N;i++){int j=rev[i];if(j>i){float t=r[i];r[i]=r[j];r[j]=t;t=im[i];im[i]=im[j];im[j]=t;}}for(int len=2;len<=N;len*=2){int half=len/2,step=N/len;for(int base=0;base<N;base+=len)for(int j=0;j<half;j++){int a=base+j,b=a+half,k=j*step;float c=cos[k],s=inv?sin[k]:-sin[k],tr=r[b]*c-im[b]*s,ti=r[b]*s+im[b]*c;r[b]=r[a]-tr;im[b]=im[a]-ti;r[a]+=tr;im[a]+=ti;}}if(inv)for(int i=0;i<N;i++){r[i]/=N;im[i]/=N;}}
 }
 public static final class Dataset {
  public final float[] ir;
  public Dataset(InputStream input)throws IOException{DataInputStream in=new DataInputStream(input);if(le(in)!=0x48524952||le(in)!=48000||le(in)!=24||le(in)!=13||le(in)!=256)throw new IOException("Invalid HRTF bank");ir=new float[24*13*2*256];for(int i=0;i<ir.length;i++){ir[i]=Float.intBitsToFloat(le(in));if(!Float.isFinite(ir[i]))throw new IOException("Nonfinite HRTF");}}
  private int le(DataInputStream in)throws IOException{return Integer.reverseBytes(in.readInt());}
  public void interpolate(double az,double el,float[] left,float[] right){
   az=(az%360+360)%360;el=Math.max(-90,Math.min(90,el));double a=az/15,e=(el+90)/15;int a0=(int)a,a1=(a0+1)%24,e0=Math.min(12,(int)e),e1=Math.min(12,e0+1);float wa=(float)(a-a0),we=(float)(e-e0);
   for(int ear=0;ear<2;ear++){float[] out=ear==0?left:right;int i00=((e0*24+a0)*2+ear)*256,i10=((e0*24+a1)*2+ear)*256,i01=((e1*24+a0)*2+ear)*256,i11=((e1*24+a1)*2+ear)*256;for(int n=0;n<256;n++)out[n]=(ir[i00+n]*(1-wa)+ir[i10+n]*wa)*(1-we)+(ir[i01+n]*(1-wa)+ir[i11+n]*wa)*we;}
  }
 }
 public static final class Bank {
  public final float[][] r=new float[4][N],i=new float[4][N];public final float[][] lowR,lowI,centerR,centerI;public final float trim,dryL,dryR,chainPeak,dialogueChainPeak;public final boolean enabled,lowpass;
  public Bank(float[][] paths,float trim,boolean enabled){this(paths,trim,enabled,false,null);}
  public Bank(float[][] paths,float trim,boolean enabled,boolean lowpass){this(paths,trim,enabled,lowpass,null);}
  public Bank(float[][] paths,float[][] lowCorrection,float trim,boolean enabled){this(paths,trim,enabled,false,lowCorrection);}
  public Bank(float[][] paths,float[][] lowCorrection,float[][] centerPaths,float trim,boolean enabled){this(paths,trim,enabled,false,lowCorrection,centerPaths);}
  private Bank(float[][] paths,float trim,boolean enabled,boolean lowpass,float[][] correction){this(paths,trim,enabled,lowpass,correction,null);}
  private static final float[] DIALOGUE_DELTA=dialogueDeltas();
  private static float[] dialogueDeltas(){float[] out=new float[N];for(int k=0;k<N;k++){double w=2*Math.PI*k/N,b=1-.01558524,dr=1-b*Math.cos(w),di=b*Math.sin(w),den=dr*dr+di*di,lr=.01558524*dr/den,li=-.01558524*di/den;out[k]=(float)(Math.hypot(1-lr,li)*DialogueClarity.deltaMagnitude(k*48000.0/N));}return out;}
  private Bank(float[][] paths,float trim,boolean enabled,boolean lowpass,float[][] correction,float[][] centerPaths){this.trim=trim;this.enabled=enabled;this.lowpass=lowpass;lowR=correction==null?null:new float[4][N];lowI=correction==null?null:new float[4][N];FFT f=new FFT();for(int p=0;p<4;p++){System.arraycopy(paths[p],0,r[p],0,256);f.run(r[p],i[p],false);if(correction!=null){System.arraycopy(correction[p],0,lowR[p],0,256);f.run(lowR[p],lowI[p],false);}}
   centerR=centerPaths==null?null:new float[2][N];centerI=centerPaths==null?null:new float[2][N];if(centerPaths!=null)for(int ear=0;ear<2;ear++){System.arraycopy(centerPaths[ear],0,centerR[ear],0,256);f.run(centerR[ear],centerI[ear],false);}
   double eL=0,eR=0;double[][] rows=new double[2][N];for(int input=0;input<2;input++)for(int ear=0;ear<2;ear++)for(int k=0;k<N;k++){int path=input*2+ear;double re=r[path][k],im=i[path][k];if(correction!=null){double w=2*Math.PI*k/N,b=1-.01558524,dr=1-b*Math.cos(w),di=b*Math.sin(w),den=dr*dr+di*di,lr=.01558524*dr/den,li=-.01558524*di/den;re+=lr*lowR[path][k]-li*lowI[path][k];im+=lr*lowI[path][k]+li*lowR[path][k];}double amp=Math.hypot(re,im);if(lowpass){double w=2*Math.PI*k/N,bb=1-.01558524,dr=1-bb*Math.cos(w),di=bb*Math.sin(w);amp*=.01558524/Math.hypot(dr,di);}rows[ear][k]+=amp;double power=(re*re+im*im)/N;if(input==0)eL+=power;else eR+=power;}dryL=(float)Math.min(1,Math.sqrt(eL));dryR=(float)Math.min(1,Math.sqrt(eR));double max=0;for(double[] row:rows)for(double v:row)max=Math.max(max,v);chainPeak=(float)max;double expanded=max;if(centerR!=null)for(int ear=0;ear<2;ear++)for(int k=0;k<N;k++)expanded=Math.max(expanded,rows[ear][k]+Math.hypot(centerR[ear][k],centerI[ear][k])*DIALOGUE_DELTA[k]);dialogueChainPeak=(float)expanded;}
  public float peakWithDialogue(float amount){return chainPeak+Math.max(0,Math.min(1,amount))*(dialogueChainPeak-chainPeak);}
  public static Bank prepare(Dataset data,Scene s){if(s.movie())return prepareMovie(data,s);if(s.mode==Scene.ALL_OBJECTS)return prepareAll(data,s);float[][] h=new float[4][256];for(int input=0;input<2;input++){
    if(s.mode==Scene.FOUR_CORNERS){addDirection(data,s,h,input,2+input,1-s.rear,0);addDirection(data,s,h,input,6+input,s.rear,0);}
    else {int source=s.mode==0?2+input:s.mode-1;addDirection(data,s,h,input,source,s.mode==0?1:.5f,s.mode==5?(input==0?1:-1)*s.width*60:0);}
   }return new Bank(h,(float)Math.pow(10,s.trim/20),s.enabled,s.mode==6);}
  /** Fixed, bounded derived buses: no source isolation and no auto gain reallocation.
   * High band: direct stereo .80 total, Vocal .16*M, Top .08*M,
   * Ambience .08*S / -.08*S, M=(L+R)/2, S=(L-R)/2.
   * Low band: .75 of each original channel to its front + .25 each to Sub.
   * Each band's absolute coefficient sum is <=1 per original input before gains. */
  private static Bank prepareAll(Dataset data,Scene s){float[][] main=new float[4][256],low=new float[4][256];for(int input=0;input<2;input++){
   addDirection(data,s,main,input,2+input,.8f*(1-s.rear),0);addDirection(data,s,main,input,6+input,.8f*s.rear,0);
   addDirection(data,s,main,input,0,.08f,0);addDirection(data,s,main,input,1,.04f,0);
   float sign=input==0?1:-1;addDirection(data,s,main,input,4,.04f*sign,s.width*60);addDirection(data,s,main,input,4,-.04f*sign,-s.width*60);
   addDirection(data,s,low,input,2+input,.75f,0);addDirection(data,s,low,input,5,.25f,0);
  }for(int path=0;path<4;path++)for(int n=0;n<256;n++)low[path][n]-=main[path][n];
   // main*(input-LP(input)) + lowBus*LP(input), exactly complementary split.
   return new Bank(main,low,(float)Math.pow(10,s.trim/20),s.enabled);}
  /** Cinema is a fixed stereo matrix, NOT a multichannel decoder.
   * M=(L+R)/2, S=(L-R)/2. Surrounds carry opposite-polarity S only.
   * Per-original-input high-band absolute coefficient sum <=1 at width<=1;
   * low-band sum=1. No mute/solo redistribution, reverb, EQ or LFE boost.
   * The existing warmed ~120Hz low-pass and low correction paths implement
   * main*(input-LP(input)) + bassBus*LP(input) exactly. */
  private static Bank prepareMovie(Dataset data,Scene s){
   float[][] main=new float[4][256],low=new float[4][256];
   float width=Scene.clamp(s.width,0,1),rear=Scene.clamp(s.rear,0,.5f);
   for(int input=0;input<2;input++){
    float sign=input==0?1:-1;
    addDirection(data,s,main,input,2+input,s.mode==Scene.MOVIE_51?.70f:.64f,0);
    addDirection(data,s,main,input,0,s.topEnabled?.08f:.12f,0);
    if(s.topEnabled)addDirection(data,s,main,input,Scene.TOP,.04f,0);
    if(s.mode==Scene.MOVIE_51){
     addDirection(data,s,main,input,6,.09f*width*sign,0);
     addDirection(data,s,main,input,7,-.09f*width*sign,0);
    }else{
     float side=.12f*width*(1-rear),back=.12f*width*rear;
     addDirection(data,s,main,input,1,side*sign,0);
     addDirection(data,s,main,input,4,-side*sign,0);
     addDirection(data,s,main,input,6,back*sign,0);
     addDirection(data,s,main,input,7,-back*sign,0);
    }
    addDirection(data,s,low,input,2+input,.85f,0);
    addDirection(data,s,low,input,5,.15f,0);
   }
   for(int path=0;path<4;path++)for(int n=0;n<256;n++)low[path][n]-=main[path][n];
   float[][] center=new float[4][256];addDirection(data,s,center,0,0,s.topEnabled?.16f:.24f,0);
   return new Bank(main,low,center,(float)Math.pow(10,s.trim/20),s.enabled);
  }
  private static void addDirection(Dataset data,Scene s,float[][] h,int input,int source,float weight,float spread){
   double dx=s.x[source]-s.x[Scene.LISTENER],dy=s.y[source]-s.y[Scene.LISTENER],dz=s.z[source]-s.z[Scene.LISTENER];double dist=Math.sqrt(dx*dx+dy*dy+dz*dz),horizontal=Math.hypot(dx,dz);
   double az=Math.toDegrees(Math.atan2(-dx,dz))+s.facing+spread,el=Math.toDegrees(Math.atan2(dy,horizontal));float[] l=new float[256],r=new float[256];data.interpolate(az,el,l,r);
   float gain=s.gain(source)*(float)Math.min(1,1.2/Math.max(.35,dist))*weight;for(int n=0;n<256;n++){h[2*input][n]+=l[n]*gain;h[2*input+1][n]+=r[n]*gain;}
  }

 }
 public static final class Processor {
  private final FFT fft=new FFT();private final float[][] xr=new float[5][N],xi=new float[5][N],prev=new float[5][B];
  private final float[][] workR=new float[2][N],workI=new float[2][N];private final float[] old=new float[B*2],fresh=new float[B*2];
  private final float[] lp=new float[2];private final float[][] dryRing=new float[4][256];private int dryHead=0;private float dryL=1,dryR=1;
  private Bank current,target;private int fade=0;private float limiter=1,trim=0.5011872f,wet=1;public float reductionDb=0;
  private final float[] centerStem=new float[B],centerDelta=new float[B];private boolean dialogueSignal;
  public final DialogueClarity dialogue=new DialogueClarity();public volatile DialogueClarity.Settings dialogueSettings;
  public final MasterDynamics dynamics;public volatile MasterDynamics.Settings dynamicsSettings;
  public volatile Bank pending;
  public Processor(Bank bank){this(bank,null);}
  public Processor(Bank bank,MasterDynamics.Settings settings){this(bank,settings,DialogueClarity.Settings.defaults());}
  public Processor(Bank bank,MasterDynamics.Settings settings,DialogueClarity.Settings clarity){dialogueSettings=clarity;dynamicsSettings=settings;dynamics=settings==null?null:new MasterDynamics(48000,2,settings);current=bank;pending=bank;trim=bank.trim;wet=bank.enabled?1:0;dryL=bank.dryL;dryR=bank.dryR;}
  public boolean settled(Bank bank){return current==bank&&target==null;}
  public void reset(){for(float[] a:prev)java.util.Arrays.fill(a,0);for(float[] a:dryRing)java.util.Arrays.fill(a,0);java.util.Arrays.fill(lp,0);dryHead=0;limiter=1;if(dynamics!=null)dynamics.reset();dialogue.reset();dialogueSignal=false;}
  private void render(Bank bank,float[] out){for(int ear=0;ear<2;ear++){
   float[] r=workR[ear],im=workI[ear];java.util.Arrays.fill(r,0);java.util.Arrays.fill(im,0);
   for(int src=0;src<2;src++){float[] hr=bank.r[src*2+ear],hi=bank.i[src*2+ear],ar=xr[src+(bank.lowpass?2:0)],ai=xi[src+(bank.lowpass?2:0)];for(int k=0;k<N;k++){r[k]+=ar[k]*hr[k]-ai[k]*hi[k];im[k]+=ar[k]*hi[k]+ai[k]*hr[k];}if(bank.lowR!=null){hr=bank.lowR[src*2+ear];hi=bank.lowI[src*2+ear];ar=xr[src+2];ai=xi[src+2];for(int k=0;k<N;k++){r[k]+=ar[k]*hr[k]-ai[k]*hi[k];im[k]+=ar[k]*hi[k]+ai[k]*hr[k];}}}
   if(dialogueSignal&&bank.centerR!=null){float[] hr=bank.centerR[ear],hi=bank.centerI[ear],ar=xr[4],ai=xi[4];for(int k=0;k<N;k++){r[k]+=ar[k]*hr[k]-ai[k]*hi[k];im[k]+=ar[k]*hi[k]+ai[k]*hr[k];}}
   fft.run(r,im,true);for(int n=0;n<B;n++)out[n*2+ear]=r[n+B];}}
  public void process(float[] input,float[] output){
   if(input.length<B*2||output.length<B*2)throw new IllegalArgumentException("Short audio block");
   Bank requested=pending;if(target==null&&requested!=current){target=requested;fade=0;}
   for(int n=0;n<B;n++)for(int ch=0;ch<2;ch++){float v=input[n*2+ch];if(!Float.isFinite(v))v=0;v=Math.max(-8,Math.min(8,v));lp[ch]+=.01558524f*(v-lp[ch]);for(int band=0;band<2;band++){int path=ch+band*2;xr[path][n]=prev[path][n];float signal=band==0?v:lp[ch];xr[path][n+B]=signal;prev[path][n]=signal;}}
   // Original four input histories already contain sanitized original + warmed LP.
   // Derive the high-band mid ONCE, EQ before the center HRIR, and convolve only
   // EQ-minus-original so no other stem receives dialogue processing.
   for(int n=0;n<B;n++)centerStem[n]=.5f*((prev[0][n]-prev[2][n])+(prev[1][n]-prev[3][n]));
   dialogue.process(centerStem,centerDelta,B,dialogueSettings);dialogueSignal=false;
   for(int n=0;n<B;n++){xr[4][n]=prev[4][n];xr[4][n+B]=centerDelta[n];if(prev[4][n]!=0||centerDelta[n]!=0)dialogueSignal=true;prev[4][n]=centerDelta[n];}
   dialogueSignal=dialogueSignal&&(current.centerR!=null||target!=null&&target.centerR!=null);
   for(int ch=0;ch<4;ch++){java.util.Arrays.fill(xi[ch],0);fft.run(xr[ch],xi[ch],false);}
   if(dialogueSignal){java.util.Arrays.fill(xi[4],0);fft.run(xr[4],xi[4],false);}
   render(current,old);if(target!=null)render(target,fresh);
   float startingWet=wet,startingTrim=trim;Bank control=target!=null?target:current;float targetWet=control.enabled?1:0;
   for(int n=0;n<B;n++){
    float mix=target==null?0:Math.min(1,(fade*B+n+1)/(8f*B));trim+=(control.trim-trim)*.002f;wet+=(targetWet-wet)*.002f;
    float l=old[2*n],r=old[2*n+1];if(target!=null){l+=(fresh[2*n]-l)*mix;r+=(fresh[2*n+1]-r)*mix;}
    // Spatial bypass: fixed 128-sample dry alignment plus conservative per-input
    // broadband energy compensation; not a perceptual loudness-match guarantee.
    for(int ch=0;ch<4;ch++)dryRing[ch][dryHead]=prev[ch][n];
    int at=(dryHead+128)&255,band=current.lowpass?2:0,bandNew=control.lowpass?2:0;
    dryL+=(control.dryL-dryL)*.002f;dryR+=(control.dryR-dryR)*.002f;
    float il=(dryRing[band][at]+(dryRing[bandNew][at]-dryRing[band][at])*mix)*dryL,ir=(dryRing[band+1][at]+(dryRing[bandNew+1][at]-dryRing[band+1][at])*mix)*dryR;dryHead=(dryHead+1)&255;
    float appliedTrim=dynamics==null?trim:1; // Legacy pre-trim is bypassed in the modern master path.
    l=(il+(l-il)*wet)*appliedTrim;r=(ir+(r-ir)*wet)*appliedTrim;
    if(dynamics!=null){output[2*n]=l;output[2*n+1]=r;continue;}
    float peak=Math.max(Math.abs(l),Math.abs(r)),g=peak>.8912509f?.8912509f/peak:1;
    limiter=g<limiter?g:limiter+(g-limiter)*.00026f;
    output[2*n]=l*limiter;output[2*n+1]=r*limiter;
   }
   reductionDb=(float)(-20*Math.log10(Math.max(1e-9,limiter)));
   if(dynamics!=null){
    // Conservative transition estimate: both FIR endpoints and both bypass gains,
    // using max endpoint/current trim. Frequency-grid estimate, not a true-peak bound.
    float cg=Math.max(current.peakWithDialogue(dialogue.blockMaxMix),control.peakWithDialogue(dialogue.blockMaxMix)),dg=Math.max(Math.max(current.dryL,current.dryR),Math.max(control.dryL,control.dryR));
    float estimate=Math.max(cg*startingWet+dg*(1-startingWet),cg*wet+dg*(1-wet)); // User final volume is applied later, before the master limiter.
    dynamics.process(output,0,B,estimate,dynamicsSettings);reductionDb=dynamics.limiterReductionDb;
   }
   if(target!=null&&++fade>=8){current=target;target=null;}
  }
 }
}
