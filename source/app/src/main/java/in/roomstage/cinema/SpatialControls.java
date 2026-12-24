// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 3: the controls that act on the <i>scene</i> rather than on the samples — 3.3 centre voice level,
 * 3.5 bass bus level and 3.6 room size / speaker distance.
 *
 * <p><b>Why the scene and not the renderer.</b> {@code BinauralEnhanced} is the renderer the owner hears and it
 * is hash-pinned. Changing it would be a change to the core sound for everyone. Every control here is instead a
 * <i>transformation of the scene</i> that is prepared before rendering, so the renderer's own code is untouched and
 * the shipped sound cannot move by accident.</p>
 *
 * <p><b>Neutral returns the same object.</b> {@link #apply} hands back the very scene it was given when every
 * control is neutral — not a copy with equal values, the same reference — so downstream nothing can differ. That
 * is what makes "bit-identical at defaults" structural rather than lucky, and {@code SpatialControlsTest} asserts
 * reference identity, not just equality.</p>
 */
public final class SpatialControls {

 /** Index of the bass bus in the movie layouts. {@code Scene.name(5)} is "Bass bus". */
 public static final int BASS_BUS=5;
 /** Index of the centre voice in the movie layouts. {@code Scene.name(0)} is "Center mid". */
 public static final int CENTRE_VOICE=0;

 private SpatialControls(){}

 /**
  * Apply the owner's controls to a scene.
  *
  * @return the same instance when neutral, otherwise a modified copy. The caller's scene is never mutated in place
  *         unless it is the returned one, and the original is never written to.
  */
 public static Scene apply(Scene s,UserControls c){
  if(s==null||c==null)return s;
  boolean centre=c.centreVoiceDb!=0f;
  boolean bass=c.bassDb!=0f;
  boolean room=c.roomSize!=1f;
  if(!centre&&!bass&&!room)return s;              // NEUTRAL: hand back the very same object

  Scene out=s.copy();
  if(centre)out.db[CENTRE_VOICE]=Scene.clamp(out.db[CENTRE_VOICE]+c.centreVoiceDb,-24,6);
  if(bass)  out.db[BASS_BUS]    =Scene.clamp(out.db[BASS_BUS]    +c.bassDb,      -24,6);
  if(room)  applyRoomSize(out,c.roomSize);
  return out;
 }

 /**
  * 3.6 S6 room size / speaker distance.
  *
  * <p>A larger room means the speakers are further away and there is more of the room in what you hear, so the
  * surround/rear contribution grows and the front pair narrows. But the plan's acceptance criterion is explicit:
  * <b>surround level changes, total loudness does not</b>. So the rear amount is scaled and then every source is
  * renormalised by the exact amount the total power changed, which leaves total loudness where it was and moves
  * only the distribution.</p>
  */
 private static void applyRoomSize(Scene s,float size){
  // 1. the room itself: rear (surround) amount scales with room size, width narrows slightly in a bigger room
  float rearBefore=s.rear;
  s.rear=Scene.clamp(rearBefore*size,0f,.5f);
  s.width=Scene.clamp(s.width/Math.max(.5f,(float)Math.sqrt(size)),0f,1f);
  // 2. the distance of the surround and back speakers from the listener, which is at LISTENER
  int li=Scene.LISTENER;
  float lx=s.x[li],ly=s.y[li],lz=s.z[li];
  for(int i=0;i<Scene.SOURCES;i++){
   if(!s.active(i))continue;
   boolean surround=(i==6||i==7);                 // Rear/Back Left and Right - the ones the room size should move
   if(!surround)continue;
   s.x[i]=Scene.clamp(lx+(s.x[i]-lx)*size,-3,3);
   s.y[i]=Scene.clamp(ly+(s.y[i]-ly)*size,0,3.5f);
   s.z[i]=Scene.clamp(lz+(s.z[i]-lz)*size,-3,3);
  }
  // 3. RENORMALISE, so total loudness is unchanged and only the distribution moved
  double before=totalPower(s,rearBefore),after=totalPower(s,s.rear);
  if(before>1e-12&&after>1e-12){
   double correction=10*Math.log10(before/after);   // dB that puts the total back where it started
   for(int i=0;i<Scene.SOURCES;i++)if(s.active(i))s.db[i]=Scene.clamp(s.db[i]+(float)correction,-24,6);
  }
 }

 /** Total linear power of the active sources, using the scene's own gains and the rear amount. */
 private static double totalPower(Scene s,float rear){
  double sum=0;
  for(int i=0;i<Scene.SOURCES;i++){
   if(!s.active(i))continue;
   double g=s.gain(i);
   double w=(i==6||i==7)?(1.0+rear):1.0;
   sum+=g*g*w*w;
  }
  return sum;
 }

 /** The total level of the scene in dB, so a test can prove room size left it alone. */
 public static double totalDb(Scene s){return 10*Math.log10(Math.max(1e-30,totalPower(s,s.rear)));}

 /** The surround level in dB (the Rear/Back pair), so a test can measure it at both ends of the control. */
 public static double surroundDb(Scene s){
  double sum=0;
  for(int i=6;i<=7;i++){if(!s.active(i))continue;double g=s.gain(i)*(1.0+s.rear);sum+=g*g;}
  return 10*Math.log10(Math.max(1e-30,sum));
 }
}
