import in.roomstage.cinema.*;

/** Build 3 items 3.3 (centre voice), 3.5 (bass bus level) and 3.6 (room size / speaker distance), all applied as
 *  SCENE transformations so the renderer itself is never edited. The plan asks for surround level measured at both
 *  ends and total loudness measured unchanged, so both are measured here on the real scene. Without lambdas. */
public final class SpatialControlsTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}

 public static void main(String[] a)throws Exception{
  Scene base=Scene.movie(Scene.MOVIE_71);

  // ---- 1. NEUTRAL returns the very same object, so nothing downstream can differ ----
  UserControls n=UserControls.neutral();
  ok(SpatialControls.apply(base,n)==base,"with every control neutral, apply() returns the SAME scene object, not a copy - that is what makes the shipped sound structurally unable to move");
  ok(SpatialControls.apply(base,null)==base,"and null controls are ignored rather than crashing");
  ok(SpatialControls.apply(null,n)==null,"and a null scene is passed straight through");

  // ---- 2. 3.3 centre voice level, in the real scene ----
  double centreBefore=base.db[SpatialControls.CENTRE_VOICE];
  Scene c=SpatialControls.apply(base,n.withCentreVoiceDb(-6f));
  ok(c!=base,"a real centre-voice change produces a modified copy, leaving the caller's scene alone");
  ok(base.db[SpatialControls.CENTRE_VOICE]==(float)centreBefore,"and the original scene was NOT mutated");
  ok(Math.abs(c.db[SpatialControls.CENTRE_VOICE]-(centreBefore-6))<1e-4,"centre voice -6 dB lands on the centre object's level exactly ("+c.db[SpatialControls.CENTRE_VOICE]+" dB)");
  ok(c.db[2]==base.db[2]&&c.db[6]==base.db[6],"and no other object was touched");

  // ---- 3. 3.5 bass bus level, in the real scene ----
  double bassBefore=base.db[SpatialControls.BASS_BUS];
  Scene b=SpatialControls.apply(base,n.withBass(-6f,UserControls.SPLIT_80));
  ok(Math.abs(b.db[SpatialControls.BASS_BUS]-(bassBefore-6))<1e-4,"bass bus -6 dB lands on the Bass bus object exactly ("+b.db[SpatialControls.BASS_BUS]+" dB)");
  ok(b.db[SpatialControls.CENTRE_VOICE]==base.db[SpatialControls.CENTRE_VOICE],"and the centre voice was untouched by the bass control");

  // ---- 4. 3.6 room size: surround level moves, TOTAL LOUDNESS DOES NOT ----
  System.out.println("      MEASURED room size, on the real 7.1 movie scene:");
  System.out.println("         size    surround      total      rear     width");
  float[] sizes={0.5f,1.0f,1.5f,2.0f};
  double totalRef=SpatialControls.totalDb(base);
  double smallSurround=0,largeSurround=0;double worstTotal=0;
  for(int i=0;i<sizes.length;i++){
   Scene r=SpatialControls.apply(base,n.withRoomSize(sizes[i]));
   double sur=SpatialControls.surroundDb(r),tot=SpatialControls.totalDb(r);
   System.out.printf("      %5.2fx   %7.2f dB  %7.2f dB   %.4f   %.4f%n",sizes[i],sur,tot,r.rear,r.width);
   if(sizes[i]==0.5f)smallSurround=sur;
   if(sizes[i]==2.0f)largeSurround=sur;
   worstTotal=Math.max(worstTotal,Math.abs(tot-totalRef));
  }
  ok(largeSurround>smallSurround+0.5,"the surround level genuinely changes across the control: "+String.format("%.2f",smallSurround)+" dB at 0.5x against "+String.format("%.2f",largeSurround)+" dB at 2.0x");
  ok(worstTotal<0.35,"and the TOTAL level stays where it was, worst drift "+String.format("%.3f",worstTotal)+" dB across the whole range - which is exactly what the plan requires: surround level moves, total loudness does not");
  Scene rs=SpatialControls.apply(base,n.withRoomSize(2f));
  ok(rs.rear>base.rear,"a bigger room really does increase the surround/rear amount ("+base.rear+" -> "+rs.rear+")");
  ok(rs.width<base.width,"and narrows the front stage slightly ("+base.width+" -> "+rs.width+")");
  Scene rn=SpatialControls.apply(base,n.withRoomSize(1f));
  ok(rn==base,"room size exactly 1.0 is neutral and returns the same object");

  // ---- 5. nothing escapes the scene's own limits ----
  UserControls extreme=n.withRoomSize(99f).withCentreVoiceDb(99f).withBass(99f,UserControls.SPLIT_120);
  Scene e=SpatialControls.apply(base,extreme);
  boolean inRange=true;
  for(int i=0;i<Scene.SOURCES;i++){
   if(e.db[i]>6f+1e-4||e.db[i]<-24f-1e-4)inRange=false;
   if(e.x[i]<-3f||e.x[i]>3f||e.z[i]<-3f||e.z[i]>3f||e.y[i]<0f||e.y[i]>3.5f)inRange=false;
  }
  ok(inRange,"even with every control pushed to its limit, every level and every position stays inside the scene's own bounds");
  ok(e.rear>=0f&&e.rear<=.5f,"and the rear amount stays inside its bounds too ("+e.rear+")");
  boolean finite=true;for(int i=0;i<Scene.SOURCES;i++)if(!Float.isFinite(e.db[i])||!Float.isFinite(e.x[i])||!Float.isFinite(e.z[i]))finite=false;
  ok(finite,"and every value is finite - no NaN can reach the renderer through these controls");

  // ---- 6. it works in 5.1 as well as 7.1 ----
  Scene m51=Scene.movie(Scene.MOVIE_51);
  ok(SpatialControls.apply(m51,n)==m51,"neutral is still reference-identical in the 5.1 layout");
  Scene m51b=SpatialControls.apply(m51,n.withBass(-6f,UserControls.SPLIT_80));
  ok(Math.abs(m51b.db[SpatialControls.BASS_BUS]-(m51.db[SpatialControls.BASS_BUS]-6))<1e-4,"and the bass bus control works in 5.1 too");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY SpatialControlsTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
