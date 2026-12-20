import in.roomstage.cinema.*;
import java.io.*;
import java.util.*;
/** 0.15 head-tracking host acceptance: yaw helpers, HEAD codec, physical world-lock
 * sign, and Bank.prepare equivalence (facing+yaw ≡ positions rotated by yaw, with the
 * renderer's mod-360 azimuth normalization). Failures are reported, never loosened. */
public final class HeadTrackingTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static double ad(float[][] a,float[][] b){
  if(a==null||b==null)return a==b?0:1e9;
  if(a.length!=b.length)return 1e9;
  double m=0;
  for(int i=0;i<a.length;i++){
   if(a[i]==null||b[i]==null){if(a[i]!=b[i])return 1e9;continue;}
   if(a[i].length!=b[i].length)return 1e9;
   for(int j=0;j<a[i].length;j++)m=Math.max(m,Math.abs(a[i][j]-b[i][j]));
  }
  return m;
 }
 static double ad1(float[] a,float[] b){
  if(a==null||b==null)return a==b?0:1e9;
  if(a.length!=b.length)return 1e9;
  double m=0;
  for(int i=0;i<a.length;i++)m=Math.max(m,Math.abs(a[i]-b[i]));
  return m;
 }
 static double bankDiff(BinauralEnhanced.Bank a,BinauralEnhanced.Bank b){
  double m=0;
  m=Math.max(m,ad(a.r,b.r));m=Math.max(m,ad(a.i,b.i));
  m=Math.max(m,ad(a.lowR,b.lowR));m=Math.max(m,ad(a.lowI,b.lowI));
  m=Math.max(m,ad(a.centerR,b.centerR));m=Math.max(m,ad(a.centerI,b.centerI));
  m=Math.max(m,ad(a.surroundR,b.surroundR));m=Math.max(m,ad(a.surroundI,b.surroundI));
  m=Math.max(m,ad(a.peakRowsA,b.peakRowsA));m=Math.max(m,ad(a.peakRowsB,b.peakRowsB));
  m=Math.max(m,ad(a.aRe,b.aRe));m=Math.max(m,ad(a.aIm,b.aIm));
  m=Math.max(m,ad(a.bRe,b.bRe));m=Math.max(m,ad(a.bIm,b.bIm));
  m=Math.max(m,ad1(a.peakBaseGrid,b.peakBaseGrid));m=Math.max(m,ad1(a.peakExpGrid,b.peakExpGrid));
  if(a.trim!=b.trim||a.enabled!=b.enabled||a.lowpass!=b.lowpass)return 1e9;
  // Content-derived scalars (dry gains, chain peaks) are maxima/combinations over HRIRs;
  // rotated-coordinate float rounding moves their last bits, so they ride the same
  // tolerance as the filter arrays. Scene-constant trim and the flags stay exact bits.
  m=Math.max(m,Math.abs(a.dryL-b.dryL));
  m=Math.max(m,Math.abs(a.dryR-b.dryR));
  m=Math.max(m,Math.abs(a.chainPeak-b.chainPeak));
  m=Math.max(m,Math.abs(a.dialogueChainPeak-b.dialogueChainPeak));
  return m;
 }
 public static void main(String[] args)throws Exception{
  // --- wrap180 ---
  ok(HeadTracker.wrap180(0)==0,"wrap 0");
  ok(HeadTracker.wrap180(190)==-170,"wrap 190 -> -170");
  ok(HeadTracker.wrap180(-181)==179,"wrap -181 -> 179");
  ok(HeadTracker.wrap180(180)==180,"wrap 180 stays 180");
  ok(HeadTracker.wrap180(-180)==180,"wrap -180 normalizes to 180");
  ok(Math.abs(HeadTracker.wrap180(405)-45)<1e-4,"wrap 405 -> 45");
  ok(Math.abs(HeadTracker.wrap180(-405)+45)<1e-4,"wrap -405 -> -45");
  // --- needPrepare threshold/hysteresis ---
  ok(!HeadTracker.needPrepare(false,false,5,0),"disabled steady: no prepare");
  ok(HeadTracker.needPrepare(true,false,0,0),"enable transition: prepare");
  ok(HeadTracker.needPrepare(false,true,0,0),"disable transition: prepare (revert)");
  ok(!HeadTracker.needPrepare(true,true,2,0),"2 deg: no prepare");
  ok(HeadTracker.needPrepare(true,true,3,0),"+3 deg: prepare");
  ok(HeadTracker.needPrepare(true,true,-3,0),"-3 deg: prepare");
  ok(!HeadTracker.needPrepare(true,true,179,-179),"across-boundary 2 deg: no prepare");
  ok(HeadTracker.needPrepare(true,true,174,-179),"across-boundary 7 deg: prepare");
  // --- HEAD codec ---
  float[] d=StreamProtocol.headDecode(StreamProtocol.headEncode(true,12.5f));
  ok(d[0]==1&&Math.abs(d[1]-12.5f)<1e-5,"HEAD codec roundtrip");
  ok(StreamProtocol.headDecode("junk")[0]==0,"codec rejects junk");
  ok(StreamProtocol.headDecode("H|1|NaN")[0]==0,"codec rejects non-finite");
  ok(StreamProtocol.headDecode("H|1|999")[0]==0,"codec rejects out-of-range");
  ok(StreamProtocol.headEncode(false,-45f).equals("H|0|-45.0"),"codec encode form");
  // --- physical world-lock sign ---
  // Source due west (x=-1.2,z=0): renderer az = atan2(-x,z) = +90 (left side).
  // Head yaw +90 (Android azimuth = clockwise from above = turn right): source must end
  // directly behind the new heading: az_rel = 90 + 90 = ±180.
  double az0=Math.toDegrees(Math.atan2(1.2,0));
  ok(Math.abs(az0-90)<1e-6,"west source sits at +90 (left) at yaw 0");
  float azRel=HeadTracker.wrap180((float)(az0+HeadTracker.wrap180(90)));
  ok(Math.abs(Math.abs(azRel)-180)<1e-3,"head-right +90 moves left source behind (sign)");
  // --- Bank equivalence: (positions rotated by yaw, facing f) == (positions, facing f+yaw) ---
  if(args.length<1){System.out.println("FAIL  missing sadie-d1-grid.bin path");System.exit(1);}
  try(InputStream in=new FileInputStream(args[0])){
   Binaural.Dataset data=new Binaural.Dataset(in);
   int[] modes={Scene.MOVIE_51,Scene.MOVIE_71};
   float[] yaws={30,-45,90,179};
   for(int mi=0;mi<modes.length;mi++)for(int ai=0;ai<2;ai++){
    boolean amb=ai==1;
    Scene s0=Scene.movie(modes[mi]);
    Scene s0b=Scene.movie(modes[mi]);
    s0b.facing=HeadTracker.wrap180(s0b.facing+0);
    double d0=bankDiff(BinauralEnhanced.Bank.prepare(data,s0,amb),BinauralEnhanced.Bank.prepare(data,s0b,amb));
    ok(d0==0,"yaw0 bit-identical mode="+modes[mi]+" ambience="+amb);
    for(float yaw:yaws){
     Scene rot=Scene.movie(modes[mi]);
     double r=Math.toRadians(yaw);
     for(int i=0;i<Scene.COUNT;i++){
      float x=rot.x[i],z=rot.z[i];
      rot.x[i]=(float)(x*Math.cos(r)-z*Math.sin(r));
      rot.z[i]=(float)(x*Math.sin(r)+z*Math.cos(r));
     }
     Scene faced=Scene.movie(modes[mi]);
     faced.facing=HeadTracker.wrap180(faced.facing+yaw);
     double diff=bankDiff(BinauralEnhanced.Bank.prepare(data,rot,amb),BinauralEnhanced.Bank.prepare(data,faced,amb));
     ok(diff<=1e-5,"facing+yaw == rotated positions mode="+modes[mi]+" yaw="+yaw+" ambience="+amb+" maxDiff="+diff);
    }
   }
  }
  System.out.println("SUMMARY HeadTrackingTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
