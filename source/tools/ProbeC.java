import in.roomstage.cinema.*;
import java.io.*;
public class ProbeC {
 static final int B=256;
 public static void main(String[] a)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(a[0]));
  Scene scene=Scene.movie(Scene.MOVIE_51);
  BinauralEnhanced.Bank bank=BinauralEnhanced.Bank.prepare(data,scene,false);
  int[] ch={0};
  float[] IN=RenderPhase2.readWav(new File("/home/user/phase2-render/work/stereo-IN.wav"),ch);
  int n=IN.length/2;
  // variant A: dynamics = Settings(false,false,1)  (as RenderPhase2 B0)
  feed(bank,IN,n,new MasterDynamics.Settings(false,false,1),"dynSettings");
  // variant B: dynamics = null
  feed(bank,IN,n,null,"dynNull");
 }
 static void feed(BinauralEnhanced.Bank bank,float[] IN,int n,MasterDynamics.Settings ds,String tag){
  BinauralEnhanced.Processor p=new BinauralEnhanced.Processor(bank,ds,
    DialogueClarity.Settings.defaults(),AmbienceSteerer.Settings.defaults());
  float[] in=new float[B*2],out=new float[B*2];
  p.process(in,out);p.process(in,out);
  for(int s=0;s<n;s+=B){
   for(int j=0;j<B;j++){int i=(s+j)*2;in[j*2]=i<n*2?IN[i]:0;in[j*2+1]=i+1<n*2?IN[i+1]:0;}
   p.process(in,out);
   double t=s/48000.0;
   boolean key=(t>=0.05&&t<0.30)||(t>=0.75&&t<1.0)||(t>=2.10&&t<2.45);
   if(key&&(s/B)%4==0){
    double r=0;for(float v:out)r+=v*v;r=Math.sqrt(r/B);
    System.out.printf("%-11s t=%.3f rms=%.6f (%.1f dB)%n",tag,t,r,20*Math.log10(Math.max(r,1e-12)));
   }
  }
  System.out.println(tag+" done");
 }
}
