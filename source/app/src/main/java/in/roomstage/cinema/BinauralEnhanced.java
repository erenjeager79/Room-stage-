// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import java.io.*;
import java.nio.*;
/** Stage-2 prototype renderer: derived from the archived 0.13 Binaural.java
 * (SHA-256 c6b38ddd9e69d89b522013eb8a4f122c8588bfe3c768b68b679dd421896e61a8)
 * with ONE addition: an optional split movie bank whose surround contribution is
 * scaled by a single linked, time-varying gain g from AmbienceSteerer.
 *
 * With ambience OFF (surround==null) the code paths are the archived arithmetic,
 * intended bit-identical. With ambience ON and g=1 the split algebra equals the
 * baseline matrix exactly (front + surround = combined; LP path subtracts front
 * only; surround enters solely through its high band), differing only by float
 * summation order. Dialogue Clarity, Top Center, bass allocation, capture,
 * MasterDynamics and Scene are untouched. This file exists only for host
 * comparison; Stage-3 integration would merge these branches into Binaural.java. */
public final class BinauralEnhanced {
 public static final int B=256,N=512;
 public static final class FFT {
  final int[] rev=new int[N];final float[] cos=new float[N/2],sin=new float[N/2];
  public FFT(){for(int i=0;i<N;i++)rev[i]=Integer.reverse(i) >>> 23;for(int i=0;i<N/2;i++){cos[i]=(float)Math.cos(2*Math.PI*i/N);sin[i]=(float)Math.sin(2*Math.PI*i/N);}}
  public void run(float[] r,float[] im,boolean inv){for(int i=0;i<N;i++){int j=rev[i];if(j>i){float t=r[i];r[i]=r[j];r[j]=t;t=im[i];im[i]=im[j];im[j]=t;}}for(int len=2;len<=N;len*=2){int half=len/2,step=N/len;for(int base=0;base<N;base+=len)for(int j=0;j<half;j++){int a=base+j,b=a+half,k=j*step;float c=cos[k],s=inv?sin[k]:-sin[k],tr=r[b]*c-im[b]*s,ti=r[b]*s+im[b]*c;r[b]=r[a]-tr;im[b]=im[a]-ti;r[a]+=tr;im[a]+=ti;}}if(inv)for(int i=0;i<N;i++){r[i]/=N;im[i]/=N;}}
 }
 public static final class Bank {
  public final float[][] r=new float[4][N],i=new float[4][N];public final float[][] lowR,lowI,centerR,centerI;
  /** Split-bank surround filter (input-0 taps per ear; input-1 is its negation) and
   * peak-bound rows; null for combined (baseline-form) banks. */
  public final float[][] surroundR,surroundI,peakRowsA,peakRowsB;
  /** Split-only complex response rows: A = g-independent path, B = surround path. */
  public final float[][] aRe,aIm,bRe,bIm;
  /** Split-only tabulated peak bounds: baseGrid[j]=max_{ear,k} sum_in |A+g_j*B|,
   * expGrid[j]=same with the center-delta row added; g_j uniform on [MIN_G,MAX_G].
   * f(g) is convex (sum of norms of affine maps; max over bins preserves convexity),
   * so linear interpolation between grid points is guaranteed >= the exact value —
   * a conservative evaluation of the same tight bound, error <= one grid step. */
  public final float[] peakBaseGrid,peakExpGrid;
  public static final int PEAK_GRID=33;
  public final float trim,dryL,dryR,chainPeak,dialogueChainPeak;public final boolean enabled,lowpass;
  public Bank(float[][] paths,float trim,boolean enabled){this(paths,trim,enabled,false,null);}
  public Bank(float[][] paths,float trim,boolean enabled,boolean lowpass){this(paths,trim,enabled,lowpass,null);}
  public Bank(float[][] paths,float[][] lowCorrection,float trim,boolean enabled){this(paths,trim,enabled,false,lowCorrection);}
  public Bank(float[][] paths,float[][] lowCorrection,float[][] centerPaths,float trim,boolean enabled){this(paths,trim,enabled,false,lowCorrection,centerPaths);}
  private Bank(float[][] paths,float trim,boolean enabled,boolean lowpass,float[][] correction){this(paths,trim,enabled,lowpass,correction,null);}
  private static final float[] DIALOGUE_DELTA=dialogueDeltas();
  private static float[] dialogueDeltas(){float[] out=new float[N];for(int k=0;k<N;k++){double w=2*Math.PI*k/N,b=1-.01558524,dr=1-b*Math.cos(w),di=b*Math.sin(w),den=dr*dr+di*di,lr=.01558524*dr/den,li=-.01558524*di/den;out[k]=(float)(Math.hypot(1-lr,li)*DialogueClarity.deltaMagnitude(k*48000.0/N));}return out;}
  private Bank(float[][] paths,float trim,boolean enabled,boolean lowpass,float[][] correction,float[][] centerPaths){
   this.surroundR=null;this.surroundI=null;this.peakRowsA=null;this.peakRowsB=null;
   this.aRe=null;this.aIm=null;this.bRe=null;this.bIm=null;
   this.peakBaseGrid=null;this.peakExpGrid=null;
   this.trim=trim;this.enabled=enabled;this.lowpass=lowpass;lowR=correction==null?null:new float[4][N];lowI=correction==null?null:new float[4][N];FFT f=new FFT();for(int p=0;p<4;p++){System.arraycopy(paths[p],0,r[p],0,256);f.run(r[p],i[p],false);if(correction!=null){System.arraycopy(correction[p],0,lowR[p],0,256);f.run(lowR[p],lowI[p],false);}}
   centerR=centerPaths==null?null:new float[2][N];centerI=centerPaths==null?null:new float[2][N];if(centerPaths!=null)for(int ear=0;ear<2;ear++){System.arraycopy(centerPaths[ear],0,centerR[ear],0,256);f.run(centerR[ear],centerI[ear],false);}
   double eL=0,eR=0;double[][] rows=new double[2][N];for(int input=0;input<2;input++)for(int ear=0;ear<2;ear++)for(int k=0;k<N;k++){int path=input*2+ear;double re=r[path][k],im=i[path][k];if(correction!=null){double w=2*Math.PI*k/N,b=1-.01558524,dr=1-b*Math.cos(w),di=b*Math.sin(w),den=dr*dr+di*di,lr=.01558524*dr/den,li=-.01558524*di/den;re+=lr*lowR[path][k]-li*lowI[path][k];im+=lr*lowI[path][k]+li*lowR[path][k];}double amp=Math.hypot(re,im);if(lowpass){double w=2*Math.PI*k/N,bb=1-.01558524,dr=1-bb*Math.cos(w),di=bb*Math.sin(w),den=dr*dr+di*di,amp2=.01558524/Math.hypot(dr,di);amp*=amp2;}rows[ear][k]+=amp;double power=(re*re+im*im)/N;if(input==0)eL+=power;else eR+=power;}
   dryL=(float)Math.min(1,Math.sqrt(eL));dryR=(float)Math.min(1,Math.sqrt(eR));
   double max=0;for(double[] row:rows)for(double v:row)max=Math.max(max,v);chainPeak=(float)max;double expanded=max;
   if(centerR!=null)for(int ear=0;ear<2;ear++)for(int k=0;k<N;k++)expanded=Math.max(expanded,rows[ear][k]+Math.hypot(centerR[ear][k],centerI[ear][k])*DIALOGUE_DELTA[k]);
   dialogueChainPeak=(float)expanded;
  }
  /** Split constructor: dry + chain-peak bookkeeping from the COMBINED matrix using
   * the baseline loop arithmetic (so bypass energy and the g=1 peak estimate match
   * the archived values); A/B complex rows are kept for the g!=1 bound. */
  private Bank(float[][] paths,float[][] correction,float[][] centerPaths,float trim,boolean enabled,float[][] combined,float[][] lowCombined,float[][] surrT){
   this.surroundR=new float[2][N];this.surroundI=new float[2][N];this.peakRowsA=null;this.peakRowsB=null;
   this.aRe=new float[4][N];this.aIm=new float[4][N];this.bRe=new float[4][N];this.bIm=new float[4][N];
   this.trim=trim;this.enabled=enabled;this.lowpass=false;
   lowR=correction==null?null:new float[4][N];lowI=correction==null?null:new float[4][N];FFT f=new FFT();
   for(int p=0;p<4;p++){System.arraycopy(paths[p],0,r[p],0,256);f.run(r[p],i[p],false);if(correction!=null){System.arraycopy(correction[p],0,lowR[p],0,256);f.run(lowR[p],lowI[p],false);}}
   centerR=centerPaths==null?null:new float[2][N];centerI=centerPaths==null?null:new float[2][N];if(centerPaths!=null)for(int ear=0;ear<2;ear++){System.arraycopy(centerPaths[ear],0,centerR[ear],0,256);f.run(centerR[ear],centerI[ear],false);}
   for(int ear=0;ear<2;ear++){System.arraycopy(surrT[ear],0,surroundR[ear],0,256);f.run(surroundR[ear],surroundI[ear],false);}
   float[][] cr=new float[4][N],ci=new float[4][N],lcr=new float[4][N],lci=new float[4][N];
   for(int p=0;p<4;p++){System.arraycopy(combined[p],0,cr[p],0,256);f.run(cr[p],ci[p],false);
    System.arraycopy(lowCombined[p],0,lcr[p],0,256);f.run(lcr[p],lci[p],false);}
   // Baseline-identical bookkeeping loop on the COMBINED response.
   double eL=0,eR=0;double[][] rows=new double[2][N];
   for(int input=0;input<2;input++)for(int ear=0;ear<2;ear++)for(int k=0;k<N;k++){int path=input*2+ear;double re=cr[path][k],im=ci[path][k];
    double w=2*Math.PI*k/N,b=1-.01558524,dr=1-b*Math.cos(w),di=b*Math.sin(w),den=dr*dr+di*di,lr=.01558524*dr/den,li=-.01558524*di/den;
    re+=lr*lcr[path][k]-li*lci[path][k];im+=lr*lci[path][k]+li*lcr[path][k];
    double amp=Math.hypot(re,im);rows[ear][k]+=amp;double power=(re*re+im*im)/N;if(input==0)eL+=power;else eR+=power;}
   dryL=(float)Math.min(1,Math.sqrt(eL));dryR=(float)Math.min(1,Math.sqrt(eR));
   double max=0;for(double[] row:rows)for(double v:row)max=Math.max(max,v);chainPeak=(float)max;double expanded=max;
   if(centerR!=null)for(int ear=0;ear<2;ear++)for(int k=0;k<N;k++)expanded=Math.max(expanded,rows[ear][k]+Math.hypot(centerR[ear][k],centerI[ear][k])*DIALOGUE_DELTA[k]);
   dialogueChainPeak=(float)expanded;
   // A = front + LP*lowStored (g-independent); B = sign(input)*surround*(1-LP).
   for(int input=0;input<2;input++)for(int ear=0;ear<2;ear++)for(int k=0;k<N;k++){int path=input*2+ear;
    double w=2*Math.PI*k/N,b=1-.01558524,dr=1-b*Math.cos(w),di=b*Math.sin(w),den=dr*dr+di*di,lr=.01558524*dr/den,li=-.01558524*di/den;
    double are=r[path][k]+(lr*lowR[path][k]-li*lowI[path][k]),aim=i[path][k]+(lr*lowI[path][k]+li*lowR[path][k]);
    double sre=surroundR[ear][k],sim=surroundI[ear][k],oneLr=1-lr,oneLi=-li;
    double bre=sre*oneLr-sim*oneLi,bim=sre*oneLi+sim*oneLr,sgn=input==0?1:-1;
    aRe[path][k]=(float)are;aIm[path][k]=(float)aim;bRe[path][k]=(float)(sgn*bre);bIm[path][k]=(float)(sgn*bim);
   }
   // Tabulate the g!=1 peak bound once at prepare (replaces the per-block exact loop).
   peakBaseGrid=new float[PEAK_GRID];peakExpGrid=new float[PEAK_GRID];
   for(int j=0;j<PEAK_GRID;j++){double gg=AmbienceSteerer.MIN_G+(AmbienceSteerer.MAX_G-AmbienceSteerer.MIN_G)*j/(double)(PEAK_GRID-1);
    double base=0,exp=0;
    for(int ear=0;ear<2;ear++)for(int k=0;k<N;k++){
     double sum=0;
     for(int input=0;input<2;input++){int path=input*2+ear;sum+=Math.hypot(aRe[path][k]+gg*bRe[path][k],aIm[path][k]+gg*bIm[path][k]);}
     if(sum>base)base=sum;
     double e=sum;if(centerR!=null)e+=Math.hypot(centerR[ear][k],centerI[ear][k])*DIALOGUE_DELTA[k];if(e>exp)exp=e;}
    peakBaseGrid[j]=(float)base;peakExpGrid[j]=(float)exp;}
  }
  public float peakWithDialogue(float amount){return chainPeak+Math.max(0,Math.min(1,amount))*(dialogueChainPeak-chainPeak);}
  /** Split banks: at g==1 the combined-row fields give the baseline-identical value;
   * otherwise a tight per-input bound |A + g*B| in the baseline bound style. */
  public float peakWithDialogue(float amount,float g){
   if(peakBaseGrid==null)return peakWithDialogue(amount);
   double gg=Float.isFinite(g)?g:1;
   if(gg==1)return peakWithDialogue(amount);
   gg=Math.max(AmbienceSteerer.MIN_G,Math.min(AmbienceSteerer.MAX_G,gg));
   double pos=(gg-AmbienceSteerer.MIN_G)/(AmbienceSteerer.MAX_G-AmbienceSteerer.MIN_G)*(PEAK_GRID-1);
   int i0=(int)pos;if(i0<0)i0=0;if(i0>PEAK_GRID-2)i0=PEAK_GRID-2;double fr=pos-i0;
   double base=peakBaseGrid[i0]+(peakBaseGrid[i0+1]-peakBaseGrid[i0])*fr;
   double exp=peakExpGrid[i0]+(peakExpGrid[i0+1]-peakExpGrid[i0])*fr;
   double amt=Math.max(0,Math.min(1,amount));
   return (float)(base+amt*Math.max(0,exp-base));
  }
  /** Test-only: exact per-block bound (same arithmetic the tabulation replaces). */
  public float peakExact(float amount,float g){
   if(aRe==null)return peakWithDialogue(amount);
   double gg=Float.isFinite(g)?g:1;
   if(gg==1)return peakWithDialogue(amount);
   gg=Math.max(AmbienceSteerer.MIN_G,Math.min(AmbienceSteerer.MAX_G,gg));
   double base=0,exp=0;
   for(int ear=0;ear<2;ear++)for(int k=0;k<N;k++){
    double sum=0;
    for(int input=0;input<2;input++){int path=input*2+ear;
     sum+=Math.hypot(aRe[path][k]+gg*bRe[path][k],aIm[path][k]+gg*bIm[path][k]);}
    if(sum>base)base=sum;
    double e=sum;if(centerR!=null)e+=Math.hypot(centerR[ear][k],centerI[ear][k])*DIALOGUE_DELTA[k];if(e>exp)exp=e;}
   double amt=Math.max(0,Math.min(1,amount));
   return (float)(base+amt*Math.max(0,exp-base));
  }
  public static Bank prepare(Binaural.Dataset data,Scene s){return prepare(data,s,false);}
  public static Bank prepare(Binaural.Dataset data,Scene s,boolean ambience){if(s.movie())return prepareMovie(data,s,ambience);if(s.mode==Scene.ALL_OBJECTS)return prepareAll(data,s);float[][] h=new float[4][256];for(int input=0;input<2;input++){
    if(s.mode==Scene.FOUR_CORNERS){addDirection(data,s,h,input,2+input,1-s.rear,0);addDirection(data,s,h,input,6+input,s.rear,0);}
    else {int source=s.mode==0?2+input:s.mode-1;addDirection(data,s,h,input,source,s.mode==0?1:.5f,s.mode==5?(input==0?1:-1)*s.width*60:0);}
   }if(dialogueAllLayouts)return new Bank(h,null,centerFor(data,s),(float)Math.pow(10,s.trim/20),s.enabled);return new Bank(h,(float)Math.pow(10,s.trim/20),s.enabled,s.mode==6);}
  private static Bank prepareAll(Binaural.Dataset data,Scene s){float[][] main=new float[4][256],low=new float[4][256];for(int input=0;input<2;input++){
   addDirection(data,s,main,input,2+input,.8f*(1-s.rear),0);addDirection(data,s,main,input,6+input,.8f*s.rear,0);
   addDirection(data,s,main,input,0,.08f,0);addDirection(data,s,main,input,1,.04f,0);
   float sign=input==0?1:-1;addDirection(data,s,main,input,4,.04f*sign,s.width*60);addDirection(data,s,main,input,4,-.04f*sign,-s.width*60);
   addDirection(data,s,low,input,2+input,.75f,0);addDirection(data,s,low,input,5,.25f,0);
  }for(int path=0;path<4;path++)for(int n=0;n<256;n++)low[path][n]-=main[path][n];
   if(dialogueAllLayouts)return new Bank(main,low,centerFor(data,s),(float)Math.pow(10,s.trim/20),s.enabled);return new Bank(main,low,(float)Math.pow(10,s.trim/20),s.enabled);}
  /** Movie matrix: baseline weights except surround/side levels calibrated in 0.2.0
   * against the Phase-2 discrete-render reference (phase2-render/report.md; worst
   * surround |ΔILD| improved toward the ≤0.5 dB target, fronts/center untouched).
   * When ambience is requested the surround bundle (antisymmetric across inputs) is
   * split out so one linked gain can steer it — those taps use the SAME constants.
   * Surrounds remain high-band only: the LP path subtracts front only, so g can never
   * reach the bass bus or front lows. */
  private static final float SURR51_W=.09f;  // 0.2.0 sweep (.07-.13) tested: recalibration refuted, baseline retained
  private static final float SURR71_W=.12f;  // (see PHASE2-0.2.0-REPORT.md)
  private static Bank prepareMovie(Binaural.Dataset data,Scene s,boolean ambience){
   float[][] main=new float[4][256],low=new float[4][256];
   float width=Scene.clamp(s.width,0,1),rear=Scene.clamp(s.rear,0,.5f);
   for(int input=0;input<2;input++){
    float sign=input==0?1:-1;
    addDirection(data,s,main,input,2+input,s.mode==Scene.MOVIE_51?.70f:.64f,0);
    addDirection(data,s,main,input,0,s.topEnabled?.08f:.12f,0);
    if(s.topEnabled)addDirection(data,s,main,input,Scene.TOP,.04f,0);
    if(s.mode==Scene.MOVIE_51){
     addDirection(data,s,main,input,6,SURR51_W*width*sign,0);
     addDirection(data,s,main,input,7,-SURR51_W*width*sign,0);
    }else{
     float side=SURR71_W*width*(1-rear),back=SURR71_W*width*rear;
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
   if(!ambience)return new Bank(main,low,center,(float)Math.pow(10,s.trim/20),s.enabled);
   // Input-0 surround taps (input-1 weights are exactly their negation).
   float[][] surr=new float[2][256];
   if(s.mode==Scene.MOVIE_51){
    addDirection(data,s,surr,0,6,SURR51_W*width,0);
    addDirection(data,s,surr,0,7,-SURR51_W*width,0);
   }else{
    float side=SURR71_W*width*(1-rear),back=SURR71_W*width*rear;
    addDirection(data,s,surr,0,1,side,0);
    addDirection(data,s,surr,0,4,-side,0);
    addDirection(data,s,surr,0,6,back,0);
    addDirection(data,s,surr,0,7,-back,0);
   }
   float[][] front=new float[4][256],lowStored=new float[4][256];
   for(int input=0;input<2;input++)for(int ear=0;ear<2;ear++){
    int path=input*2+ear;float sgn=input==0?1:-1;
    for(int n=0;n<256;n++){front[path][n]=main[path][n]-sgn*surr[ear][n];
     lowStored[path][n]=low[path][n]+sgn*surr[ear][n];} // lowPaths - front, with low already = lowPaths - main
   }
   return new Bank(front,lowStored,center,(float)Math.pow(10,s.trim/20),s.enabled,main,low,surr);
  }
  /** 5.2 of Build 5 (owner item S4): the centre path for the non-cinema layouts, built from whichever source that
   *  layout treats as its own voice. Only ever called when dialogueAllLayouts is on, so at the shipped default this
   *  never runs and the bank is bit-identical. */
  private static float[][] centerFor(Binaural.Dataset data,Scene s){
   float[][] center=new float[4][256];
   if(s.mode==Scene.ALL_OBJECTS)addDirection(data,s,center,0,0,.24f,0);
   else if(s.mode==Scene.FOUR_CORNERS){addDirection(data,s,center,0,2,.12f,0);addDirection(data,s,center,0,3,.12f,0);}
   else if(s.mode==0){addDirection(data,s,center,0,2,.12f,0);addDirection(data,s,center,0,3,.12f,0);}
   else{int source=s.mode-1;if(source>=0&&source<Scene.SOURCES)addDirection(data,s,center,0,source,.24f,0);}
   return center;
  }
  private static void addDirection(Binaural.Dataset data,Scene s,float[][] h,int input,int source,float weight,float spread){
   double dx=s.x[source]-s.x[Scene.LISTENER],dy=s.y[source]-s.y[Scene.LISTENER],dz=s.z[source]-s.z[Scene.LISTENER];double dist=Math.sqrt(dx*dx+dy*dy+dz*dz),horizontal=Math.hypot(dx,dz);
   double az=Math.toDegrees(Math.atan2(-dx,dz))+s.facing+spread,el=Math.toDegrees(Math.atan2(dy,horizontal));float[] l=new float[256],r=new float[256];data.interpolate(az,el,l,r);
   float gain=s.gain(source)*(float)Math.min(1,1.2/Math.max(.35,dist))*weight;
   int dly=(surroundDelayMs>0f&&SurroundDelay.affects(source))?SurroundDelay.samples(surroundDelayMs):0;
   if(dly<=0){for(int n=0;n<256;n++){h[2*input][n]+=l[n]*gain;h[2*input+1][n]+=r[n]*gain;}}
   else{for(int n=0;n<256;n++){int m=n+dly;if(m<256){h[2*input][m]+=l[n]*gain;h[2*input+1][m]+=r[n]*gain;}}}
  }

 }
 /** 5.2 of Build 5 (owner item S4): dialogue clarity in ALL layouts, not only the cinema ones.
  *
  *  OFF by default, and while it is off nothing runs, so the prepared bank and therefore the shipped sound are
  *  bit-identical. The reason clarity never worked outside 5.1/7.1 is that only prepareMovie() ever built a centre
  *  path, and render() gates the whole dialogue path on bank.centerR!=null. When this is on, the other prepares
  *  build the same kind of centre path, so the real DialogueClarity EQ finally has something to act on.
  *
  *  What this does NOT do: it cannot aim the EQ at an arbitrary chosen voice object. addDirection() sums every
  *  source into one combined HRIR per input and ear, so per-object identity is gone by prepare time. That half of
  *  S4 is refused with its reason in agents/SANCTIONED-CHANGES.md. */
 public static volatile boolean dialogueAllLayouts=false;
 /** 5.6 of Build 5 (owner item S7): delay on the surround and back speakers, in ms. 0 = off.
  *  Applied where the objects still exist, as a sample-accurate delay baked into the HRIR taps of sources 6 and 7,
  *  because per-object identity is gone once the bank has summed everything. At 0 the original branch runs and the
  *  bank is bit-identical. */
 public static volatile float surroundDelayMs=0f;
 public static final class Processor {
  private final FFT fft=new FFT();private final float[][] xr=new float[5][N],xi=new float[5][N],prev=new float[5][B];
  private final float[][] workR=new float[2][N],workI=new float[2][N];
  private final float[] old=new float[B*2],fresh=new float[B*2];
  private final float[] lp=new float[2];private final float[][] dryRing=new float[4][256];private int dryHead=0;private float dryL=1,dryR=1;
  private Bank current,target;private int fade=0;private float limiter=1,trim=0.5011872f,wet=1;public float reductionDb=0;
  private final float[] centerStem=new float[B],centerDelta=new float[B];
  private final float[] hiL=new float[B],hiR=new float[B];
  private boolean dialogueSignal;
  public final DialogueClarity dialogue=new DialogueClarity();public volatile DialogueClarity.Settings dialogueSettings;
  public final MasterDynamics dynamics;public volatile MasterDynamics.Settings dynamicsSettings;
  /** Ambience steering: detector + gain (Stage-2). OFF pins g=1 and skips detection. */
  public final AmbienceSteerer steerer=new AmbienceSteerer();
  public volatile boolean ambienceEnabled=false;public volatile float steerGain=1;public volatile float ambienceGainDb=0;
  public volatile Bank pending;
  public Processor(Bank bank){this(bank,null);}
  public Processor(Bank bank,MasterDynamics.Settings settings){this(bank,settings,DialogueClarity.Settings.defaults());}
  public Processor(Bank bank,MasterDynamics.Settings settings,DialogueClarity.Settings clarity){this(bank,settings,clarity,null);}
  public Processor(Bank bank,MasterDynamics.Settings settings,DialogueClarity.Settings clarity,AmbienceSteerer.Settings ambience){dialogueSettings=clarity;dynamicsSettings=settings;ambienceEnabled=ambience!=null&&ambience.enabled;ambienceGainDb=ambience!=null?ambience.gainDb:0;dynamics=settings==null?null:new MasterDynamics(48000,2,settings);current=bank;pending=bank;trim=bank.trim;wet=bank.enabled?1:0;dryL=bank.dryL;dryR=bank.dryR;}
  public boolean settled(Bank bank){return current==bank&&target==null;}
  public void reset(){for(float[] a:prev)java.util.Arrays.fill(a,0);for(float[] a:dryRing)java.util.Arrays.fill(a,0);java.util.Arrays.fill(lp,0);dryHead=0;limiter=1;if(dynamics!=null)dynamics.reset();dialogue.reset();dialogueSignal=false;steerer.reset();}
  private void render(Bank bank,float[] out,float g){for(int ear=0;ear<2;ear++){
   float[] r=workR[ear],im=workI[ear];java.util.Arrays.fill(r,0);java.util.Arrays.fill(im,0);
   for(int src=0;src<2;src++){float[] hr=bank.r[src*2+ear],hi=bank.i[src*2+ear],ar=xr[src+(bank.lowpass?2:0)],ai=xi[src+(bank.lowpass?2:0)];for(int k=0;k<N;k++){r[k]+=ar[k]*hr[k]-ai[k]*hi[k];im[k]+=ar[k]*hi[k]+ai[k]*hr[k];}if(bank.lowR!=null){hr=bank.lowR[src*2+ear];hi=bank.lowI[src*2+ear];ar=xr[src+2];ai=xi[src+2];for(int k=0;k<N;k++){r[k]+=ar[k]*hr[k]-ai[k]*hi[k];im[k]+=ar[k]*hi[k]+ai[k]*hr[k];}}}
   if(dialogueSignal&&bank.centerR!=null){float[] hr=bank.centerR[ear],hi=bank.centerI[ear],ar=xr[4],ai=xi[4];for(int k=0;k<N;k++){r[k]+=ar[k]*hr[k]-ai[k]*hi[k];im[k]+=ar[k]*hi[k]+ai[k]*hr[k];}}
   if(bank.surroundR!=null){
    // High-band side difference from spectra that already exist: (X0-X1) - (LP0-LP1).
    for(int k=0;k<N;k++){
     float dr=(xr[0][k]-xr[2][k])-(xr[1][k]-xr[3][k]),di=(xi[0][k]-xi[2][k])-(xi[1][k]-xi[3][k]);
     float hr=bank.surroundR[ear][k],hi=bank.surroundI[ear][k];
     r[k]+=g*(dr*hr-di*hi);im[k]+=g*(dr*hi+di*hr);
    }
   }
   fft.run(r,im,true);for(int n=0;n<B;n++)out[n*2+ear]=r[n+B];}}
  public void process(float[] input,float[] output){
   if(input.length<B*2||output.length<B*2)throw new IllegalArgumentException("Short audio block");
   Bank requested=pending;if(target==null&&requested!=current){target=requested;fade=0;}
   for(int n=0;n<B;n++)for(int ch=0;ch<2;ch++){float v=input[n*2+ch];if(!Float.isFinite(v))v=0;v=Math.max(-8,Math.min(8,v));lp[ch]+=.01558524f*(v-lp[ch]);for(int band=0;band<2;band++){int path=ch+band*2;xr[path][n]=prev[path][n];float signal=band==0?v:lp[ch];xr[path][n+B]=signal;prev[path][n]=signal;}}
   for(int n=0;n<B;n++){float hl=prev[0][n]-prev[2][n],hr=prev[1][n]-prev[3][n];hiL[n]=hl;hiR[n]=hr;centerStem[n]=.5f*(hl+hr);}
   float g=steerer.process(hiL,hiR,B,48000,ambienceEnabled);
  if(ambienceEnabled&&ambienceGainDb!=0){double offsetDb=20*Math.log10(Math.max(1e-9,g))+ambienceGainDb;
   if(offsetDb<AmbienceSteerer.MIN_DB)offsetDb=AmbienceSteerer.MIN_DB;
   if(offsetDb>AmbienceSteerer.MAX_DB)offsetDb=AmbienceSteerer.MAX_DB;
   g=(float)Math.pow(10,offsetDb/20);}
  steerGain=g;
   dialogue.process(centerStem,centerDelta,B,dialogueSettings);dialogueSignal=false;
   for(int n=0;n<B;n++){xr[4][n]=prev[4][n];xr[4][n+B]=centerDelta[n];if(prev[4][n]!=0||centerDelta[n]!=0)dialogueSignal=true;prev[4][n]=centerDelta[n];}
   dialogueSignal=dialogueSignal&&(current.centerR!=null||target!=null&&target.centerR!=null);
   for(int ch=0;ch<4;ch++){java.util.Arrays.fill(xi[ch],0);fft.run(xr[ch],xi[ch],false);}
   if(dialogueSignal){java.util.Arrays.fill(xi[4],0);fft.run(xr[4],xi[4],false);}
   render(current,old,g);if(target!=null)render(target,fresh,g);
   float startingWet=wet,startingTrim=trim;Bank control=target!=null?target:current;float targetWet=control.enabled?1:0;
   for(int n=0;n<B;n++){
    float mix=target==null?0:Math.min(1,(fade*B+n+1)/(8f*B));trim+=(control.trim-trim)*.002f;wet+=(targetWet-wet)*.002f;
    float l=old[2*n],r=old[2*n+1];if(target!=null){l+=(fresh[2*n]-l)*mix;r+=(fresh[2*n+1]-r)*mix;}
    for(int ch=0;ch<4;ch++)dryRing[ch][dryHead]=prev[ch][n];
    int at=(dryHead+128)&255,band=current.lowpass?2:0,bandNew=control.lowpass?2:0;
    dryL+=(control.dryL-dryL)*.002f;dryR+=(control.dryR-dryR)*.002f;
    float il=(dryRing[band][at]+(dryRing[bandNew][at]-dryRing[band][at])*mix)*dryL,ir=(dryRing[band+1][at]+(dryRing[bandNew+1][at]-dryRing[band+1][at])*mix)*dryR;dryHead=(dryHead+1)&255;
    float appliedTrim=dynamics==null?trim:1;
    l=(il+(l-il)*wet)*appliedTrim;r=(ir+(r-ir)*wet)*appliedTrim;
    if(dynamics!=null){output[2*n]=l;output[2*n+1]=r;continue;}
    float peak=Math.max(Math.abs(l),Math.abs(r)),g2=peak>.8912509f?.8912509f/peak:1;
    limiter=g2<limiter?g2:limiter+(g2-limiter)*.00026f;
    output[2*n]=l*limiter;output[2*n+1]=r*limiter;
   }
   reductionDb=(float)(-20*Math.log10(Math.max(1e-9,limiter)));
   if(dynamics!=null){
    float cg=Math.max(current.peakWithDialogue(dialogue.blockMaxMix,g),control.peakWithDialogue(dialogue.blockMaxMix,g)),dg=Math.max(Math.max(current.dryL,current.dryR),Math.max(control.dryL,control.dryR));
    float estimate=Math.max(cg*startingWet+dg*(1-startingWet),cg*wet+dg*(1-wet));
    dynamics.process(output,0,B,estimate,dynamicsSettings);reductionDb=dynamics.limiterReductionDb;
   }
   if(target!=null&&++fade>=8){current=target;target=null;}
  }
 }
}
