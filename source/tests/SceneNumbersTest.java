import in.roomstage.cinema.*;
import java.io.*;
import java.util.*;

/** F4 / F5 / F14 - build 2, items 2.8, 2.9, 2.11. Host acceptance for the numbers, the seats and the
 *  layout presets. The numbers are checked against an INDEPENDENT recomputation from the same Scene,
 *  not against themselves. Failures are reported, never loosened. */
public final class SceneNumbersTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}

 // Independent recomputation of what BinauralEnhanced.addDirection derives. Written out longhand here
 // on purpose: if SceneNumbers ever drifts away from the renderer, this catches it.
 static double refDist(Scene s,int i){double dx=s.x[i]-s.x[8],dy=s.y[i]-s.y[8],dz=s.z[i]-s.z[8];return Math.sqrt(dx*dx+dy*dy+dz*dz);}
 static double refAz(Scene s,int i){double dx=s.x[i]-s.x[8],dz=s.z[i]-s.z[8];double a=Math.toDegrees(Math.atan2(-dx,dz))+s.facing;while(a>180)a-=360;while(a<-180)a+=360;return a;}
 static double refEl(Scene s,int i){double dx=s.x[i]-s.x[8],dy=s.y[i]-s.y[8],dz=s.z[i]-s.z[8];return Math.toDegrees(Math.atan2(dy,Math.sqrt(dx*dx+dz*dz)));}
 static boolean close(double a,double b,double eps){return Math.abs(a-b)<eps;}

 public static void main(String[] args)throws Exception{
  // ---- 1. the numbers agree with an independent computation, in every layout ----
  int[] modes={0,3,Scene.FOUR_CORNERS,Scene.ALL_OBJECTS,Scene.MOVIE_51,Scene.MOVIE_71};
  double worstD=0,worstA=0,worstE=0;int counted=0;
  for(int m:modes){
   Scene s=(m>=9)?Scene.movie(m):new Scene();
   if(m<9)s.mode=m;
   for(int facing=-180;facing<=180;facing+=37){
    s.facing=facing;
    for(int i=0;i<Scene.COUNT;i++){
     if(i==Scene.LISTENER)continue;
     worstD=Math.max(worstD,Math.abs(SceneNumbers.distance(s,i)-refDist(s,i)));
     worstA=Math.max(worstA,Math.abs(SceneNumbers.azimuth(s,i)-refAz(s,i)));
     worstE=Math.max(worstE,Math.abs(SceneNumbers.elevation(s,i)-refEl(s,i)));
     counted++;
    }
   }
  }
  ok(worstD<1e-9,"distance matches an independent computation in "+counted+" cases (worst |diff| = "+worstD+")");
  ok(worstA<1e-9,"azimuth matches it too, including Scene.facing (worst |diff| = "+worstA+")");
  ok(worstE<1e-9,"elevation matches it too (worst |diff| = "+worstE+")");

  // ---- 2. the numbers are sane and the text is honest ----
  Scene s51=Scene.movie(Scene.MOVIE_51);
  double dfl=SceneNumbers.distance(s51,2),afl=SceneNumbers.azimuth(s51,2),afr=SceneNumbers.azimuth(s51,3);
  ok(dfl>0.1&&dfl<20,"Front Left in 5.1 is a sensible distance away ("+String.format(Locale.US,"%.2f m",dfl)+")");
  // The sign convention is asserted against a MEASUREMENT of the app's own renderer, not against taste:
  // Front Left (az +30.0) was measured louder in the LEFT ear (0.09990 vs 0.02651) and Front Right
  // (az -30.0) louder in the RIGHT ear (0.02333 vs 0.09278). So positive azimuth IS the left.
  ok(afl>0&&afr<0,"positive azimuth is the LEFT and negative is the RIGHT, as measured on the renderer: "+String.format(Locale.US,"%.1f / %.1f",afl,afr));
  ok(SceneNumbers.sideWord(afl).contains("left"),"and the words follow the same measured convention: Front Left reads " + SceneNumbers.sideWord(afl));
  ok(SceneNumbers.sideWord(afr).contains("right"),"and Front Right reads " + SceneNumbers.sideWord(afr));
  ok(close(SceneNumbers.azimuth(s51,0),0,0.5),"Center mid reads straight ahead ("+String.format(Locale.US,"%.2f°",SceneNumbers.azimuth(s51,0))+")");
  ok(SceneNumbers.describe(s51,Scene.LISTENER).equals(""),"the listener gets no distance-from-itself line");
  String line=SceneNumbers.describe(s51,2);
  ok(line.contains("m away") && line.contains("left"),"the panel line states distance and side, and says LEFT for Front Left: " + line);
  s51.facing=90;
  ok(!close(SceneNumbers.azimuth(s51,2),afl,1),"turning the listener's facing changes the reported angle, as it changes what is heard");
  ok(SceneNumbers.distance(s51,2)==dfl,"but it does not change the distance, which is a physical fact");
  ok(Double.isNaN(SceneNumbers.distance(s51,99)),"an out-of-range index returns NaN instead of a made-up number");

  // ---- 3. F5: named seats ----
  ok(ScenePresets.seatCount()==3,"there are three named seats");
  Scene seat=new Scene();
  int defIdx=ScenePresets.seatIndex(seat);
  ok(defIdx==0,"a fresh Scene() is already in seat 0 ("+ScenePresets.SEAT_NAMES[0]+"), so the default IS a named seat");
  String before=seat.encode();
  ScenePresets.applySeat(seat,1);
  ok(ScenePresets.seatIndex(seat)==1,"moving to the left seat is detected by seatIndex");
  ok(SceneNumbers.distance(seat,2)!=SceneNumbers.distance(new Scene(),2),"and it really moves the listener, so every distance changes");
  ScenePresets.applySeat(seat,0);
  ok(seat.encode().equals(before),"returning to the centre seat restores the scene EXACTLY (encode round-trip)");
  ok(!ScenePresets.applySeat(seat,99),"an invalid seat index is refused, not applied");
  for(int i=0;i<3;i++){
   Scene t=new Scene();ScenePresets.applySeat(t,i);
   String enc=t.encode();Scene back=Scene.decode(enc);
   ok(back!=null&&close(back.x[8],t.x[8],1e-4)&&close(back.y[8],t.y[8],1e-4)&&close(back.z[8],t.z[8],1e-4),
      "seat "+i+" ("+ScenePresets.SEAT_NAMES[i]+") survives Scene.encode()/decode()");
   ok(ScenePresets.seatDetail(i).contains("m up"),"seat "+i+" states its position in words: \""+ScenePresets.seatDetail(i)+"\"");
  }

  // ---- 4. F14: layout presets ----
  ok(ScenePresets.layoutCount()==5,"there are five layout presets");
  ok(ScenePresets.buildLayout(99,new Scene())==null,"an invalid layout index returns null, not a wrong room");
  Scene cur=new Scene();ScenePresets.applySeat(cur,1);      // the owner is sitting in the left seat
  for(int i=0;i<5;i++){
   Scene p=ScenePresets.buildLayout(i,cur);
   ok(p!=null,"layout "+i+" ("+ScenePresets.LAYOUT_NAMES[i]+") builds");
   String enc=p.encode();Scene back=Scene.decode(enc);
   ok(back!=null&&back.encode().equals(enc),"layout "+i+" round-trips through Scene.encode()/decode()");
   ok(close(p.x[8],cur.x[8],1e-6)&&close(p.z[8],cur.z[8],1e-6),"layout "+i+" keeps the owner's own seat instead of resetting it");
   ok(ScenePresets.LAYOUT_DETAILS[i].length()>10,"layout "+i+" says what it is: \""+ScenePresets.LAYOUT_DETAILS[i]+"\"");
  }
  Scene l2=ScenePresets.buildLayout(2,cur);
  ok(l2.topEnabled,"'7.1-style Movie + virtual Top Center' really switches the virtual top on");
  ok(ScenePresets.LAYOUT_DETAILS[2].contains("NOT Atmos"),"and its own label says it is NOT Atmos and not a decoded height channel");
  Scene l3=ScenePresets.buildLayout(3,cur);
  ok(l3.mode==0&&Math.abs(l3.x[2])>1.5&&Math.abs(l3.x[3])>1.5,"'Wide stereo' is fronts only, placed wider than the default");
  ok(new Scene().x[2]==-1.2f,"the DEFAULT room is untouched: Front Left is still exactly -1.2 m");

  System.out.println("SUMMARY SceneNumbersTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
