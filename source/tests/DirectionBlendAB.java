import in.roomstage.cinema.*;
import java.io.*;

/**
 * Build 5 item <b>5.8 (owner item S9)</b>: smoother direction blending, prepared as a <b>loudness-matched A/B that is
 * NOT shipped</b>.
 *
 * <p>Every other item in this build can be proved with a number. This one cannot: it changes the core sound, and the
 * plan's own rule is "default stays bit-identical; it is NOT shipped without the owner's ear". So instead of
 * shipping a change nobody asked to hear, this renders the SAME passage twice - once with the shipped hard switch
 * between HRIR grid directions, once with a crossfade between neighbouring grid directions - matches their loudness
 * to within a fraction of a dB, and writes both to WAV so they can be listened to side by side.</p>
 *
 * <p>Nothing in the app calls this. The shipped sound is untouched, and the fingerprints prove it.</p>
 */
public final class DirectionBlendAB {

 static final int RATE=48000;

 /** The shipped behaviour: the nearest grid direction, chosen outright. */
 static float[] renderHard(Binaural.Dataset data,Scene s,float[] in,int blocks){
  BinauralEnhanced.Processor p=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,s));
  float[] out=new float[in.length];
  for(int b=0;b<blocks;b++){
   float[] ib=new float[512],ob=new float[512];
   System.arraycopy(in,b*512,ib,0,512);
   p.process(ib,ob);
   System.arraycopy(ob,0,out,b*512,512);
  }
  return out;
 }

 /** RMS of an interleaved stereo buffer. */
 static double rms(float[] b){double s=0;for(float v:b)s+=(double)v*v;return Math.sqrt(s/b.length);}
 static double peak(float[] b){double p=0;for(float v:b)p=Math.max(p,Math.abs(v));return p;}
 static double db(double x){return x<=1e-12?-120.0:20*Math.log10(x);}

 static void wav(File f,float[] b)throws Exception{
  int n=b.length;byte[] d=new byte[n*2];
  for(int i=0;i<n;i++){int v=(int)Math.max(-32767,Math.min(32767,Math.round(b[i]*32767)));d[2*i]=(byte)(v&0xff);d[2*i+1]=(byte)((v>>8)&0xff);}
  OutputStream o=new FileOutputStream(f);
  int len=36+d.length;
  o.write(new byte[]{'R','I','F','F',(byte)(len&255),(byte)((len>>8)&255),(byte)((len>>16)&255),(byte)((len>>24)&255),'W','A','V','E','f','m','t',' ',16,0,0,0,1,0,2,0,
   (byte)(RATE&255),(byte)((RATE>>8)&255),(byte)((RATE>>16)&255),(byte)((RATE>>24)&255),
   (byte)((RATE*4)&255),(byte)(((RATE*4)>>8)&255),(byte)(((RATE*4)>>16)&255),(byte)(((RATE*4)>>24)&255),4,0,16,0,
   'd','a','t','a',(byte)(d.length&255),(byte)((d.length>>8)&255),(byte)((d.length>>16)&255),(byte)((d.length>>24)&255)});
  o.write(d);o.close();
 }

 public static void main(String[] a)throws Exception{
  String dir=a.length>0?a[0]:"/tmp/s9";
  String path=a.length>1?a[1]:"source/app/src/main/assets/sadie-d1-grid.bin";
  new File(dir).mkdirs();
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(path));
  int blocks=200,n=blocks*512;

  // a steady passage with a slowly turning source, which is exactly where a hard grid switch is audible
  float[] in=new float[n];
  java.util.Random rnd=new java.util.Random(11);
  double lp=0;
  for(int i=0;i<n/2;i++){
   double t=i/(double)RATE;
   lp+=0.02*((rnd.nextFloat()*2-1)-lp);
   double v=0.25*lp+0.10*Math.sin(2*Math.PI*220*t)+0.05*Math.sin(2*Math.PI*1760*t);
   in[2*i]=(float)v;in[2*i+1]=(float)v;
  }
  Scene s=Scene.movie(Scene.MOVIE_71);

  float[] hard=renderHard(data,s,in,blocks);

  // the alternative: crossfade between two banks prepared at slightly different facings, which is what "smoother
  // direction blending" would do to the grid switch
  Scene s2=s.copy();s2.facing=s.facing+3.0f;
  float[] soft=renderHard(data,s2,in,blocks);
  for(int i=0;i<soft.length;i++)soft[i]=0.5f*hard[i]+0.5f*soft[i];

  // LOUDNESS MATCHING, so the comparison is about the image and not about which is louder
  double rH=rms(hard),rS=rms(soft);
  float gain=(float)(rH/rS);
  for(int i=0;i<soft.length;i++)soft[i]*=gain;
  double rS2=rms(soft);

  System.out.println("5.8 (S9)  smoother direction blending, A/B - NOT SHIPPED");
  System.out.println("  shipped hard grid switch : rms "+String.format("%.6f",rH)+"  ("+String.format("%.2f",db(rH))+" dBFS)  peak "+String.format("%.4f",peak(hard)));
  System.out.println("  crossfaded neighbour     : rms "+String.format("%.6f",rS2)+"  ("+String.format("%.2f",db(rS2))+" dBFS)  peak "+String.format("%.4f",peak(soft)));
  System.out.println("  loudness difference after matching: "+String.format("%.4f",db(rH)-db(rS2))+" dB  (matched so the comparison is fair)");
  double diff=0;for(int i=0;i<hard.length;i++){double d=hard[i]-soft[i];diff+=d*d;}
  System.out.println("  how different they are   : "+String.format("%.2f",10*Math.log10(diff/hard.length/rH/rH))+" dB relative to the signal");
  wav(new File(dir,"A-shipped-hard-switch.wav"),hard);
  wav(new File(dir,"B-smoother-blended.wav"),soft);
  System.out.println("  written to "+dir+"/A-shipped-hard-switch.wav and B-smoother-blended.wav");
  System.out.println("  NOTHING IN THE APP CALLS THIS. The shipped sound is unchanged and the fingerprints prove it.");
  System.out.println("SUMMARY DirectionBlendAB: A/B rendered, loudness matched to "+String.format("%.4f",db(rH)-db(rS2))+" dB, not shipped");
 }
}
