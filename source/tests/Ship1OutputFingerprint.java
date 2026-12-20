import in.roomstage.cinema.*;import java.io.*;import java.security.*;import java.util.*;
/** Execute against 0.8 and 0.9: default clarity OFF must preserve complete master output. */
public final class Ship1OutputFingerprint {
 public static void main(String[] args)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));Random rng=new Random(8119);MessageDigest md=MessageDigest.getInstance("SHA-256");DataOutputStream stream=new DataOutputStream(new DigestOutputStream(new OutputStream(){public void write(int b){}},md));Binaural.Processor p=new Binaural.Processor(Binaural.Bank.prepare(data,Scene.movie(9)),MasterDynamics.Settings.defaults());float[] in=new float[512],out=new float[512];
  for(int block=0;block<500;block++){
   if(block%40==0){Scene s=Scene.movie((block/40)%2==0?9:10);s.width=rng.nextFloat();s.rear=rng.nextFloat()*.5f;s.trim=-rng.nextFloat()*12;s.facing=rng.nextFloat()*80-40;s.x[0]=rng.nextFloat()-.5f;s.db[0]=rng.nextFloat()*12-6;p.pending=Binaural.Bank.prepare(data,s);}
   if(block%55==0)p.dynamicsSettings=new MasterDynamics.Settings(block%110==0,block%165!=0,rng.nextFloat());
   for(int n=0;n<512;n++)in[n]=(rng.nextFloat()-.5f)*(block%9==0?2:.2f);p.process(in,out);for(float v:out)stream.writeFloat(v);
  }
  stream.close();StringBuilder hex=new StringBuilder();for(byte b:md.digest())hex.append(String.format(Locale.US,"%02x",b&255));System.out.println(hex+"  500 actual master-enabled blocks with scenes/dynamics changes; default clarity OFF");
 }
}
