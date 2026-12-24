// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * F5 and F14 — Build 2, items 2.9 and 2.11 of {@code agents/PLAN-BUILDS.md}: named seat positions for
 * "You", and one-tap layout presets.
 *
 * <p>Both features are nothing more than <b>plain {@link Scene} configurations that already exist</b>.
 * There is no new DSP here, no new mode and no new field: a seat is three numbers written into
 * {@code x/y/z[Scene.LISTENER]}, and a layout is a {@code Scene} the app could already be put into by
 * hand. That is deliberate — this build promises the existing sound is not made worse, and the way to
 * keep that promise is to add no signal processing at all.</p>
 *
 * <p>The scenes built here are only ever applied when the owner explicitly taps the button. Nothing in
 * this file runs on its own, so the default room and both fingerprints are untouched.</p>
 */
public final class ScenePresets {

 private ScenePresets(){}

 // ------------------------------------------------------------------------------------------------
 // F5 - named seats for "You". Three stored listener positions, in metres.
 // The centre seat is exactly the position a fresh Scene already has (0, 1.3, 0), so choosing it
 // restores the app's own default rather than inventing one.
 // ------------------------------------------------------------------------------------------------
 public static final String[] SEAT_NAMES={"Centre of the sofa","Left seat","Right seat"};
 public static final float[][] SEAT_POSITIONS={
  {0f,1.3f,0f},      // centre - identical to a new Scene()'s own listener position
  {-0.6f,1.3f,0f},   // left
  {0.6f,1.3f,0f}     // right
 };

 public static int seatCount(){return SEAT_NAMES.length;}

 /** Writes seat {@code which} into the listener position of {@code s}. False if the index is wrong. */
 public static boolean applySeat(Scene s,int which){
  if(s==null||which<0||which>=SEAT_POSITIONS.length)return false;
  float[] p=SEAT_POSITIONS[which];
  s.x[Scene.LISTENER]=p[0];s.y[Scene.LISTENER]=p[1];s.z[Scene.LISTENER]=p[2];
  return true;
 }

 /** Which named seat the listener is currently in, or -1 when they have been dragged elsewhere. */
 public static int seatIndex(Scene s){
  if(s==null)return -1;
  for(int i=0;i<SEAT_POSITIONS.length;i++){
   float[] p=SEAT_POSITIONS[i];
   if(near(s.x[Scene.LISTENER],p[0])&&near(s.y[Scene.LISTENER],p[1])&&near(s.z[Scene.LISTENER],p[2]))return i;
  }
  return -1;
 }

 private static boolean near(float a,float b){return Math.abs(a-b)<0.001f;}

 /** The seat's position as readable text, so the label never hides what it will do. */
 public static String seatDetail(int which){
  if(which<0||which>=SEAT_POSITIONS.length)return "";
  float[] p=SEAT_POSITIONS[which];
  return String.format(java.util.Locale.US,"%.1f m %s, %.1f m up",Math.abs(p[0]),p[0]==0?"middle":p[0]<0?"left":"right",p[1]);
 }

 // ------------------------------------------------------------------------------------------------
 // F14 - layout presets. Each returns a complete Scene. No DSP, no new mode.
 // ------------------------------------------------------------------------------------------------
 public static final String[] LAYOUT_NAMES={"5.1-style Movie","7.1-style Movie","7.1-style Movie + virtual Top Center","Wide stereo","Four corners"};
 public static final String[] LAYOUT_DETAILS={
  "five speakers placed around you, derived from stereo",
  "seven speakers placed around you, derived from stereo",
  "as 7.1-style, plus the optional high-band top - still stereo-derived, NOT Atmos and not a decoded height channel",
  "front left and right only, placed wider apart than the default",
  "front left/right and rear left/right around you"
 };

 public static int layoutCount(){return LAYOUT_NAMES.length;}

 /** Builds layout {@code which}, keeping the listener where they are in {@code current}. */
 public static Scene buildLayout(int which,Scene current){
  Scene s;
  switch(which){
   case 0: s=Scene.movie(Scene.MOVIE_51);break;
   case 1: s=Scene.movie(Scene.MOVIE_71);break;
   case 2: s=Scene.movie(Scene.MOVIE_71);s.topEnabled=true;break;
   case 3: s=new Scene();s.mode=0;s.x[2]=-2.0f;s.x[3]=2.0f;break;   // wide stereo: fronts only, further apart
   case 4: s=new Scene();s.mode=Scene.FOUR_CORNERS;break;
   default: return null;
  }
  s.facing=0;
  if(current!=null){                                  // the owner's own seat survives the layout change
   s.x[Scene.LISTENER]=current.x[Scene.LISTENER];
   s.y[Scene.LISTENER]=current.y[Scene.LISTENER];
   s.z[Scene.LISTENER]=current.z[Scene.LISTENER];
  }
  return s;
 }
}
