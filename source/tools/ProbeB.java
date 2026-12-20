import in.roomstage.cinema.*;
import java.io.*;
/** Find why B0 output goes digital-zero on some slots. */
public class ProbeB {
 public static void main(String[] a)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(a[0]));
  Scene scene=Scene.movie(Scene.MOVIE_51);
  BinauralEnhanced.Bank bank=BinauralEnhanced.Bank.prepare(data,scene,false);
  System.out.printf("bank enabled=%s trim=%.2f dryL=%.4f dryR=%.4f lowpass=%s%n",
    bank.enabled,bank.trim,bank.dryL,bank.dryR,bank.lowpass);
  MasterDynamics.Settings dyn=new MasterDynamics.Settings(false,false,1);
  BinauralEnhanced.Processor p=new BinauralEnhanced.Processor(bank,dyn,
    DialogueClarity.Settings.defaults(),AmbienceSteerer.Settings.defaults());
  int B=256;
  float[] in=new float[B*2],out=new float[B*2];
  // warmup silence
  p.process(in,out);p.process(in,out);
  // phase 1: L tone440Hz0.1
  run(p,in,out,200,0,440,0.1f,"L440");
  // phase 2: R tone
  run(p,in,out,200,1,440,0.1f,"R440");
  // phase 3: L again
  run(p,in,out,100,0,440,0.1f,"L440-again");
  // phase 4: real file stereo-IN around slot3 (2.15s) through fresh processor
  int[] ch={0};
  float[] IN=RenderPhase2.readWav(new File("/home/user/phase2-render/work/stereo-IN.wav"),ch);
  System.out.println("stereo-IN ch="+ch[0]+" frames="+(IN.length/2));
  BinauralEnhanced.Processor p2=new BinauralEnhanced.Processor(bank,dyn,
    DialogueClarity.Settings.defaults(),AmbienceSteerer.Settings.defaults());
  p2.process(in,out);p2.process(in,out);
  int start=(int)(1.8*48000/B)*B; // block-aligned from1.8s
  for(int s=start;s<2.6*48000;s+=B){
   for(int j=0;j<B;j++){in[j*2]=IN[(s+j)*2];in[j*2+1]=IN[(s+j)*2+1];}
   p2.process(in,out);
   if((s/B)%8==0){
    double r=0;for(float v:out)r+=v*v;r=Math.sqrt(r/B);
    System.out.printf("t=%.3f rms=%.6f (%.1f dB) first=%.6f limiterRed=%.2f%n",
      s/48000.0,r,20*Math.log10(Math.max(r,1e-12)),out[0],p2.reductionDb);
   }
  }
 }
 static void run(BinauralEnhanced.Processor p,float[] in,float[] out,int blocks,int ch,float f,float amp,String tag){
  double phase=0;
  int live=0;double lastRms=0;
  for(int b=0;b<blocks;b++){
   for(int j=0;j<B;j++){
    float v=(float)(amp*Math.sin(phase));phase+=2*Math.PI*f/48000.0;
    in[j*2]=ch==0?v:0;in[j*2+1]=ch==1?v:0;
   }
   p.process(in,out);
   double r=0;for(float v:out)r+=v*v;r=Math.sqrt(r/B);
   if(r>1e-9)live++;
   lastRms=r;
  }
  System.out.printf("%-12s blocks=%d liveBlocks=%d lastRms=%.6f (%.1f dB)%n",
    tag,blocks,live,lastRms,20*Math.log10(Math.max(lastRms,1e-12)));
 }
 static final int B=256;
}
