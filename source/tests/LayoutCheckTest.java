import in.roomstage.cinema.*;

/** Build 5 items 5.3 (F3) and 5.5 (F12) - the same-spot warning and "the picture must match the sound".
 *  Both are pure functions, so both are proved here on the real Scene rather than only appearing in the UI.
 *  Written without lambdas. */
public final class LayoutCheckTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}

 public static void main(String[] a)throws Exception{
  // ---- 5.3: the warning that was never built ----
  Scene s=Scene.movie(Scene.MOVIE_71);
  // THE TRUTH ABOUT THE SHIPPED LAYOUT, and it is a real finding rather than a false alarm: Center mid and Bass bus
  // are at exactly (0, 1.3, 1.2) in BOTH cinema layouts and both are active. That is finding B1.1, and it is exactly
  // what the owner asked to be warned about, so the warning MUST fire on the shipped layout.
  String[] shipped=LayoutCheck.sameSpot(s);
  ok(shipped.length==1,"in the SHIPPED 7.1 layout exactly one pair shares a spot ("+(shipped.length>0?shipped[0]:"none")+") - this is finding B1.1 and the warning is telling the truth, not crying wolf");
  ok(shipped.length==1&&shipped[0].indexOf("Center mid")>=0&&shipped[0].indexOf("Bass bus")>=0,"and it is Center mid and Bass bus, which sit at exactly the same coordinates in both cinema layouts");
  String shippedWarn=LayoutCheck.sameSpotWarning(s);
  ok(shippedWarn!=null&&shippedWarn.indexOf("Center mid and Bass bus")>=0,"so the owner is warned about it in plain words: \""+shippedWarn+"\"");

  // and it still detects a clash the owner creates
  Scene clash=s.copy();
  clash.x[3]=clash.x[2];clash.y[3]=clash.y[2];clash.z[3]=clash.z[2];   // put Front Right exactly on Front Left
  String[] found=LayoutCheck.sameSpot(clash);
  ok(found.length==2,"moving Front Right onto Front Left adds exactly one more clash, so 2 in total");
  String warn=LayoutCheck.sameSpotWarning(clash);
  ok(warn!=null&&warn.indexOf("Front Left and Front Right")>=0,"and the new pair is named in the owner's own words");
  // the threshold is real, measured on a pair that does not already clash
  Scene clean=new Scene();clean.mode=Scene.ALL_OBJECTS;
  for(int i=0;i<Scene.SOURCES;i++){clean.x[i]=-3f+i*0.7f;clean.y[i]=1.3f;clean.z[i]=2.5f;}
  ok(LayoutCheck.sameSpot(clean).length==0,"a layout with every object separated produces no warning at all");
  Scene near=clean.copy();near.x[1]=near.x[0]+0.05f;
  ok(LayoutCheck.sameSpot(near).length==1,"two objects 0.05 apart DO count as the same spot, because you cannot tell them apart by ear");
  Scene apart=clean.copy();apart.x[1]=apart.x[0]+1.0f;
  ok(LayoutCheck.sameSpot(apart).length==0,"but 1.0 apart does not, so the threshold is a real one and not a blanket warning");
  Scene unused=clean.copy();unused.mode=0;   // stereo front: only objects 2 and 3 are active
  unused.x[0]=unused.x[2];unused.y[2]=unused.y[2];unused.z[0]=unused.z[2];
  ok(LayoutCheck.sameSpot(unused).length==0,"two objects sharing a spot when one of them is NOT used in this layout is not reported - that is not a fault");

  // ---- 5.5: the picture must match the sound ----
  Scene v=Scene.movie(Scene.MOVIE_71);
  ok(LayoutCheck.audible(v,2),"in the shipped layout Front Left is genuinely audible, so the picture is telling the truth");
  ok(LayoutCheck.silentBecause(v,2)==null,"and no reason is given for it being silent, because it is not");
  Scene muted=v.copy();muted.mute[2]=true;
  ok(!LayoutCheck.audible(muted,2)&&"it is muted".equals(LayoutCheck.silentBecause(muted,2)),"muting it is reported as \"it is muted\", so the UI can stop drawing it as though it were playing");
  Scene soloed=v.copy();soloed.solo[3]=true;
  ok(!LayoutCheck.audible(soloed,2)&&"another object is soloed".equals(LayoutCheck.silentBecause(soloed,2)),"soloing another is reported as \"another object is soloed\"");
  Scene off=v.copy();
  ok("it is not used in this layout".equals(LayoutCheck.silentBecause(off,Scene.TOP)),"Top Center, which is off by default, is reported as \"it is not used in this layout\"");
  Scene silent=v.copy();silent.db[2]=-24f;silent.db[3]=-24f;
  boolean anyAudible=false;for(int i=0;i<Scene.SOURCES;i++)if(LayoutCheck.audible(v,i))anyAudible=true;
  ok(anyAudible,"and in the shipped layout at least one object is audible, so the check is not trivially always-silent");
  int n=LayoutCheck.audibleCount(v);
  ok(n>0&&n<=Scene.SOURCES,"the audible count is a real number ("+n+" of the objects in 7.1 are audible), which is what the status line can show");
  ok("there is no such object".equals(LayoutCheck.silentBecause(v,99)),"asking about an object that does not exist is answered rather than crashing");
  ok(LayoutCheck.sameSpot(null).length==0&&LayoutCheck.silentBecause(null,0)!=null,"and a null scene is handled rather than throwing");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY LayoutCheckTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
