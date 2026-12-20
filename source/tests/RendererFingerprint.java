import in.roomstage.cinema.*;import java.io.*;import java.security.*;import java.util.*;
/** Run against baseline and Ship1 classpaths to compare actual prepared spatial data. */
public final class RendererFingerprint {
 static void write(DataOutputStream out,float[][] a)throws Exception{out.writeBoolean(a!=null);if(a!=null)for(float[] row:a)for(float x:row)out.writeFloat(x);}
 public static void main(String[] args)throws Exception{
  Binaural.Dataset d=new Binaural.Dataset(new FileInputStream(args[0]));MessageDigest md=MessageDigest.getInstance("SHA-256");DataOutputStream out=new DataOutputStream(new DigestOutputStream(new OutputStream(){public void write(int b){}},md));Random rng=new Random(20261127);
  for(int mode=0;mode<=10;mode++)for(int trial=0;trial<12;trial++){
   Scene s=mode>=9?Scene.movie(mode):new Scene();s.mode=mode;
   if(trial>0){s.width=rng.nextFloat();s.rear=rng.nextFloat()*.5f;s.facing=rng.nextFloat()*360-180;s.trim=-rng.nextFloat()*18;s.enabled=rng.nextBoolean();for(int i=0;i<9;i++){s.x[i]=rng.nextFloat()*6-3;s.y[i]=rng.nextFloat()*3.5f;s.z[i]=rng.nextFloat()*6-3;s.db[i]=rng.nextFloat()*30-24;}if(trial%3==0)s.mute[trial%8]=true;if(trial%4==0)s.solo[trial%8]=true;}
   Binaural.Bank b=Binaural.Bank.prepare(d,s);write(out,b.r);write(out,b.i);write(out,b.lowR);write(out,b.lowI);out.writeFloat(b.trim);out.writeFloat(b.dryL);out.writeFloat(b.dryR);out.writeBoolean(b.enabled);out.writeBoolean(b.lowpass);
  }
  out.close();StringBuilder hex=new StringBuilder();for(byte b:md.digest())hex.append(String.format(Locale.US,"%02x",b&255));System.out.println(hex+"  132 prepared renderer banks (all 11 modes)");
 }
}
