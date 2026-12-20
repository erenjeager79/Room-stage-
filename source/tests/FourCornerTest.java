import in.roomstage.cinema.*;import java.io.*;import java.util.*;
/** Actual production filter/scene tests, not phone capture/listening tests. */
public final class FourCornerTest {
 static Scene corner(){Scene s=new Scene();s.mode=Scene.FOUR_CORNERS;return s;}
 static int count;static void ok(boolean b,String message){if(!b)throw new AssertionError(message);count++;System.out.println("PASS four-corner: "+message);}
 static double difference(Binaural.Bank a,Binaural.Bank b,int path){double max=0;for(int n=0;n<512;n++){max=Math.max(max,Math.abs(a.r[path][n]-b.r[path][n]));max=Math.max(max,Math.abs(a.i[path][n]-b.i[path][n]));}return max;}
 static double energy(Binaural.Bank b,int path){double sum=0;for(float x:b.r[path])sum+=x*x;return sum;}
 static String legacy(){StringBuilder s=new StringBuilder("ROOM1");for(int i=0;i<7;i++)s.append(',').append(i==6?.7:0).append(",1.3,").append(i==6?.8:1.2).append(",0");s.append(",45,0.8,-9,0,1");for(int i=0;i<6;i++)s.append(",0,0");return s.toString();}
 public static void main(String[] args)throws Exception{
  Scene s=corner();ok(s.mode==7&&Math.abs(s.rear-.15)<1e-6,"four-corner profile stays front-led at 15% rear, not equal-weight duplicate stereo");
  ok(s.x.length==10&&s.mute.length==10&&Scene.LISTENER==8&&Scene.TOP==9,"four corners plus unchanged listener index and appended optional movie top slot");
  ok(s.active(2)&&s.active(3)&&s.active(6)&&s.active(7)&&!s.active(0),"only four assigned speakers active by default");
  ok(s.z[2]>0&&s.z[3]>0&&s.z[6]<0&&s.z[7]<0,"front and rear use actual different HRTF directions");
  s.solo[0]=true;ok(s.gain(2)>0,"inactive vocal solo cannot silently disable the live stereo path");s.solo[0]=false;
  s.rear=.31f;s.x[6]=-2.2f;s.mute[7]=true;String saved=s.encode();ok(Scene.decode(saved).encode().equals(saved),"ROOM2 saves rear share and all corner controls");s=corner();
  Scene old=Scene.decode(legacy());ok(old.mode==0&&Math.abs(old.x[8]-.7)<1e-5&&Math.abs(old.z[8]-.8)<1e-5,"ROOM1 migration preserves listener at new index, not Rear Left");
  ok(Math.abs(old.x[6]+1.2)<1e-6&&old.trim==-9&&old.facing==45,"legacy preset keeps settings while rear coordinates receive safe defaults");
  try(InputStream in=new FileInputStream(args[0])){Binaural.Dataset d=new Binaural.Dataset(in);s=corner();s.mode=0;Binaural.Bank front=Binaural.Bank.prepare(d,s);s.mode=7;s.rear=0;Binaural.Bank zero=Binaural.Bank.prepare(d,s);ok(difference(front,zero,0)<1e-7&&difference(front,zero,2)<1e-7,"zero rear share is exactly the front-only stereo filter");
   for(float share:new float[]{0,.15f,.5f}){s.rear=share;s.x[6]=s.x[2];s.y[6]=s.y[2];s.z[6]=s.z[2];s.x[7]=s.x[3];s.y[7]=s.y[3];s.z[7]=s.z[3];Binaural.Bank same=Binaural.Bank.prepare(d,s);ok(difference(front,same,0)<2e-6&&difference(front,same,2)<2e-6,"front+rear unity weights prevent doubled same-direction amplitude at share "+share);}
   s=corner();Binaural.Bank all=Binaural.Bank.prepare(d,s);s.rear=.35f;Binaural.Bank more=Binaural.Bank.prepare(d,s);ok(difference(all,more,0)>.001,"rear share slider changes actual measured filters");
   s=corner();s.mute[6]=true;Binaural.Bank mute=Binaural.Bank.prepare(d,s);ok(difference(all,mute,0)>.001&&difference(all,mute,2)<1e-7,"Rear Left mute removes only left-derived rear contribution");
   s=corner();s.solo[6]=true;Binaural.Bank solo=Binaural.Bank.prepare(d,s);ok(energy(solo,0)>0&&energy(solo,2)==0,"rear solo auditions real assigned left input only");
   s=corner();s.x[7]=2.8f;Binaural.Bank moved=Binaural.Bank.prepare(d,s);ok(difference(all,moved,0)<1e-7&&difference(all,moved,2)>.001,"Rear Right position controls affect right-input filtering, not left");
   Binaural.Processor p=new Binaural.Processor(all);float[] block=new float[512],out=new float[512];p.pending=more;ok(!p.settled(more),"new scene is not falsely acknowledged before DSP crossfade");for(int i=0;i<10;i++)p.process(block,out);ok(p.settled(more),"DSP acknowledgement becomes current after filter crossfade completes");
  }
  System.out.println("PASS: "+count+" four-corner DSP/scene checks. Capture, layout and naturalness NOT device-verified.");
 }
}
