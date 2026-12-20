import in.roomstage.cinema.*;
import javax.sound.sampled.*;
import java.io.*;
import java.util.*;
/** Phase-2 offline renderer (analysis only; does not touch the shipped app).
 *  Pipeline A: discrete truth — each input channel through its speaker's SADIE HRIR.
 *  Pipeline IN: standard player-style stereo downmix (LFE excluded, -3dB C/surrounds).
 *  Pipeline B0/B1/Bprod: the app's real stereo-derived DSP (BinauralEnhanced.Processor)
 *    B0 = ambience OFF, dynamics OFF (spatial-only baseline)
 *    B1 = ambience ON,  dynamics OFF (steering effect in isolation)
 *    Bprod = ambience ON, dynamics defaults (production listening flavor)
 *  Outputs are level-matched to A with ONE linked gain (AmbienceCompare discipline). */
public final class RenderPhase2 {
 static final int B=256;
 static final float SQ2=(float)Math.sqrt(2);
 static float[] readWav(File f,int[] chOut)throws Exception{
  AudioInputStream a=AudioSystem.getAudioInputStream(f);
  AudioFormat fmt=a.getFormat();
  if(fmt.getEncoding()!=AudioFormat.Encoding.PCM_SIGNED||fmt.getSampleSizeInBits()!=16||fmt.isBigEndian())
   throw new IOException("need PCM16LE: "+f+" "+fmt);
  byte[] raw=a.readAllBytes();
  int ch=fmt.getChannels();chOut[0]=ch;
  int n=raw.length/(2*ch);
  float[] out=new float[n*ch];
  for(int i=0;i<out.length;i++){
   int lo=raw[2*i]&0xff,hi=raw[2*i+1];
   out[i]=(short)((hi<<8)|lo)/32768f;
  }
  return out;
 }
 static void writeWav(String path,float[] x,int ch)throws Exception{
  int n=x.length/ch;
  byte[] raw=new byte[x.length*2];
  for(int i=0;i<x.length;i++){
   int v=Math.round(x[i]*32767f);
   if(v>32767)v=32767;if(v<-32768)v=-32768;
   raw[2*i]=(byte)(v&0xff);raw[2*i+1]=(byte)((v>>8)&0xff);
  }
  AudioFormat fmt=new AudioFormat(48000,16,ch,true,false);
  try(AudioInputStream o=new AudioInputStream(new ByteArrayInputStream(raw),fmt,n)){
   AudioSystem.write(o,AudioFileFormat.Type.WAVE,new File(path));
  }
 }
 static double rms(float[] x){double s=0;for(float v:x)s+=(double)v*v;return Math.sqrt(s/Math.max(1,x.length));}
 static float peak(float[] x){float p=0;for(float v:x){float a=Math.abs(v);if(a>p)p=a;}return p;}
 static double rmsRange(float[] x,int from,int to){double s=0;int n=0;for(int i=from;i<to&&i<x.length;i++){s+=(double)x[i]*x[i];n++;}return Math.sqrt(s/Math.max(1,n));}

 // ---- speaker angle of a scene source, exactly as Binaural.addDirection (facing=0, spread=0)
 static double[] azEl(Scene s,int i){
  double dx=s.x[i],dz=s.z[i],dy=s.y[i];
  double h=Math.sqrt(dx*dx+dz*dz);
  double az=Math.toDegrees(Math.atan2(-dx,dz))+s.facing;
  double el=Math.toDegrees(Math.atan2(dy,h));
  return new double[]{az,el};
 }
 // ---- Pipeline A: discrete HRIR render
 static float[] renderA(Binaural.Dataset data,Scene scene,float[] in,int inCh,int[] map,float[] hlBuf,float[] hrBuf,float[] accL,float[] accR){
  int n=inCh>0?in.length/inCh:0;
  Arrays.fill(accL,0);Arrays.fill(accR,0);
  float[] hl=new float[256],hr=new float[256];
  for(int c=0;c<map.length&&c<inCh;c++){
   int i=map[c];if(i<0)continue;
   double[] ae=azEl(scene,i);
   data.interpolate(ae[0],ae[1],hl,hr);
   // convolve channel c into accumulators (direct FIR)
   for(int s=0;s<n;s++){
    int base=s*inCh+c;
    double sl=0,sr=0;
    int kmax=Math.min(256,s+1);
    for(int k=0;k<kmax;k++){
     float v=in[base-k*inCh];
     sl+=v*hl[k];sr+=v*hr[k];
    }
    accL[s]+=(float)sl;accR[s]+=(float)sr;
   }
  }
  float[] out=new float[n*2];
  for(int s=0;s<n;s++){out[s*2]=accL[s];out[s*2+1]=accR[s];}
  return out;
 }
 // ---- Pipeline IN: standard stereo downmix (LFE excluded)
 static float[] downmix(float[] in,int ch){
  int n=in.length/ch;
  float[] out=new float[n*2];
  float k=1/SQ2;
  for(int s=0;s<n;s++){
   float L=0,R=0;
   switch(ch){
    case 2: L=in[s*2];R=in[s*2+1];break;
    case 3: L=in[s*ch]+k*in[s*ch+2];R=in[s*ch+1]+k*in[s*ch+2];break;
    case 4: L=in[s*ch]+k*in[s*ch+2];R=in[s*ch+1]+k*in[s*ch+3];break;
    case 5: L=in[s*ch]+k*in[s*ch+2]+k*in[s*ch+3];R=in[s*ch+1]+k*in[s*ch+2]+k*in[s*ch+4];break; // FL FR C SL SR
    case 6: L=in[s*ch]+k*in[s*ch+2]+k*in[s*ch+4];R=in[s*ch+1]+k*in[s*ch+2]+k*in[s*ch+5];break; // FL FR C LFE SL SR
    case 7: L=in[s*ch]+k*in[s*ch+2]+k*in[s*ch+4]+.5f*in[s*ch+6];R=in[s*ch+1]+k*in[s*ch+2]+k*in[s*ch+5]+.5f*in[s*ch+6];break; // +BC
    case 8: L=in[s*ch]+k*in[s*ch+2]+k*in[s*ch+4]+k*in[s*ch+6];R=in[s*ch+1]+k*in[s*ch+2]+k*in[s*ch+5]+k*in[s*ch+7];break; // 7.1
    default: throw new IllegalArgumentException("ch "+ch);
   }
   out[s*2]=L;out[s*2+1]=R;
  }
  // normalize by worst-case coherent coefficient sum
  float div=1;
  switch(ch){case 3:case 4:div=1+SQ2;break;case 5:case 6:div=1+2*SQ2;break;
   case 7:div=1+2*SQ2+.5f;break;case 8:div=1+3*SQ2;break;default:div=1;}
  for(int i=0;i<out.length;i++)out[i]/=div;
  return out;
 }
 // ---- Pipeline B: the app's stereo-derived processor
 static float[] renderB(Binaural.Dataset data,Scene scene,float[] stereo,MasterDynamics.Settings dyn,AmbienceSteerer.Settings amb)throws Exception{
  BinauralEnhanced.Bank bank=BinauralEnhanced.Bank.prepare(data,scene,amb.enabled);
  BinauralEnhanced.Processor p=new BinauralEnhanced.Processor(bank,dyn,DialogueClarity.Settings.defaults(),amb);
  int n=stereo.length/2;
  int padded=(n+B-1)/B*B;
  float[] in=new float[B*2],out=new float[B*2];
  float[] res=new float[padded*2];
  // warmup: two silent blocks (crossfade/ramp settles)
  Arrays.fill(in,0);p.process(in,out);p.process(in,out);
  for(int s=0;s<padded;s+=B){
   for(int j=0;j<B;j++){
    int src=(s+j)*2;
    in[j*2]  =src<stereo.length?stereo[src]:0;
    in[j*2+1]=src+1<stereo.length?stereo[src+1]:0;
   }
   p.process(in,out);
   System.arraycopy(out,0,res,s*2,B*2);
  }
  return Arrays.copyOf(res,n*2);
 }
 static int[] mapFor(int ch){
  switch(ch){
   case 2:return new int[]{2,3};
   case 3:return new int[]{2,3,0};
   case 4:return new int[]{2,3,6,7};
   case 5:return new int[]{2,3,0,6,7};
   case 6:return new int[]{2,3,0,5,6,7};
   case 7:return new int[]{2,3,0,5,6,7,-1};
   case 8:return new int[]{2,3,0,5,1,4,6,7};
   default:return null;
  }
 }
 public static void main(String[] args)throws Exception{
  // args: dataset in.wav outDir tag mode(5|7)
  if(args.length<5){System.err.println("usage: RenderPhase2 dataset in.wav outDir tag mode");System.exit(2);}
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));
  int[] chA={0};
  float[] in=readWav(new File(args[1]),chA);
  int ch=chA[0];
  int[] map=mapFor(ch);
  if(map==null)throw new IOException("unsupported channels "+ch);
  Scene scene=Scene.movie(args[4].equals("7")?Scene.MOVIE_71:Scene.MOVIE_51);
  new File(args[2]).mkdirs();
  String tag=args[3];
  long t0=System.currentTimeMillis();

  float[] accL=new float[in.length/ch],accR=new float[in.length/ch];
  float[] A=renderA(data,scene,in,ch,map,null,null,accL,accR);
  float[] IN=downmix(in,ch);
  MasterDynamics.Settings none=new MasterDynamics.Settings(false,false,1);
  MasterDynamics.Settings prod=MasterDynamics.Settings.defaults();
  AmbienceSteerer.Settings amOff=AmbienceSteerer.Settings.defaults(),amOn=new AmbienceSteerer.Settings(true);
  float[] B0=renderB(data,scene,IN,none,amOff);
  float[] B1=renderB(data,scene,IN,none,amOn);
  float[] BP=renderB(data,scene,IN,prod,amOn);

  double rA=rms(A),rB0=rms(B0),rB1=rms(B1),rBP=rms(BP);
  float m0=(float)(rA/Math.max(1e-12,rB0)),m1=(float)(rA/Math.max(1e-12,rB1)),mp=(float)(rA/Math.max(1e-12,rBP));
  float common=(float)Math.min(1,0.8/Math.max(Math.max(Math.max(peak(A),peak(IN)),peak(B0)),Math.max(peak(B1),peak(BP))));
  // after RMS-matching, a crest-y variant can still overshoot: budget peaks with FINAL gains
  float maxPk=Math.max(Math.max(peak(A)*common,peak(IN)*common),
             Math.max(Math.max(peak(B0)*common*m0,peak(B1)*common*m1),peak(BP)*common*mp));
  if(maxPk>0.9f)common*=0.9f/maxPk;
  apply(A,common);apply(IN,common);
  apply(B0,common*m0);apply(B1,common*m1);apply(BP,common*mp);

  String dir=args[2]+"/";
  writeWav(dir+tag+"-A.wav",A,2);
  writeWav(dir+tag+"-IN.wav",IN,2);
  writeWav(dir+tag+"-B0.wav",B0,2);
  writeWav(dir+tag+"-B1.wav",B1,2);
  writeWav(dir+tag+"-Bprod.wav",BP,2);
  System.out.printf(Locale.US,"RENDER %s ch=%d mode=%s rmsA=%.5f rmsB0=%.5f rmsB1=%.5f rmsBP=%.5f match0=%.4f match1=%.4f matchP=%.4f common=%.4f peakAfter=%.3f ms=%d%n",
   tag,ch,args[4],rA,rB0,rB1,rBP,m0,m1,mp,common,Math.max(Math.max(peak(A),peak(B0)),Math.max(peak(B1),peak(BP))),System.currentTimeMillis()-t0);
 }
 static void apply(float[] x,float g){for(int i=0;i<x.length;i++)x[i]*=g;}
}
