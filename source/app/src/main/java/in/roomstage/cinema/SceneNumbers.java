// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * F4 — Build 2, item 2.8 of {@code agents/PLAN-BUILDS.md}: the distance and the angle of a speaker,
 * as numbers, for the panel under the sliders.
 *
 * <p><b>Why this is a separate new file.</b> It must not touch anything that already exists, because
 * this build promises that the shipped sound is bit-identical. Nothing here writes to a {@link Scene},
 * and nothing that already existed calls this class, so the promise holds by construction — and both
 * fingerprints are re-run to prove it rather than to assume it.</p>
 *
 * <p><b>The numbers are not invented for the display.</b> They are the same three quantities the
 * renderer itself derives in {@code BinauralEnhanced.addDirection}, which is:
 * <pre>
 *   dx = x[source] - x[LISTENER], dy = ..., dz = ...
 *   dist = sqrt(dx*dx + dy*dy + dz*dz)
 *   az   = toDegrees(atan2(-dx, dz)) + facing
 *   el   = toDegrees(atan2(dy, hypot(dx, dz)))
 * </pre>
 * The formulas below are that computation, and {@code source/tests/SceneNumbersTest.java} recomputes
 * them independently from the same {@code Scene} and compares, so a silent divergence is caught rather
 * than trusted. Note the azimuth includes {@code Scene.facing}, because that is what the renderer uses —
 * an angle shown without the listener's facing would disagree with what is heard.</p>
 */
public final class SceneNumbers {

 private SceneNumbers(){}

 /** Distance in metres from the listener to this object, or NaN when the index is out of range. */
 public static double distance(Scene s,int i){
  if(s==null||i<0||i>=Scene.COUNT)return Double.NaN;
  double dx=s.x[i]-s.x[Scene.LISTENER],dy=s.y[i]-s.y[Scene.LISTENER],dz=s.z[i]-s.z[Scene.LISTENER];
  return Math.sqrt(dx*dx+dy*dy+dz*dz);
 }

 /** Azimuth in degrees, listener-relative and including {@code Scene.facing}: 0 = straight ahead.
  *  <b>POSITIVE IS THE LISTENER'S LEFT, negative is the right.</b> That was measured here, not assumed:
  *  in 5.1-style, Front Left sits at az = +30.0 and renders louder in the LEFT ear (0.09990 vs 0.02651),
  *  and Front Right sits at az = -30.0 and renders louder in the RIGHT ear (0.02333 vs 0.09278);
  *  Surround Left is +110.0 / left-ear, Surround Right is -110.0 / right-ear. The first version of this
  *  file said positive meant "right" and the host test caught it before it could reach the panel. */
 /** Positive azimuth is the listener's LEFT - see the measurement recorded above. */
 public static double azimuth(Scene s,int i){
  if(s==null||i<0||i>=Scene.COUNT)return Double.NaN;
  double dx=s.x[i]-s.x[Scene.LISTENER],dz=s.z[i]-s.z[Scene.LISTENER];
  return wrap180(Math.toDegrees(Math.atan2(-dx,dz))+s.facing);
 }

 /** Elevation in degrees above the listener's ear height. */
 public static double elevation(Scene s,int i){
  if(s==null||i<0||i>=Scene.COUNT)return Double.NaN;
  double dx=s.x[i]-s.x[Scene.LISTENER],dy=s.y[i]-s.y[Scene.LISTENER],dz=s.z[i]-s.z[Scene.LISTENER];
  return Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz)));
 }

 static double wrap180(double a){a=((a+180)%360+360)%360-180;return a;}

 /** Plain-language direction word, so the number can be read without knowing the convention. */
 public static String sideWord(double az){
  if(Double.isNaN(az))return "";
  double a=Math.abs(az);
  if(a<12)return "straight ahead";
  if(a>168)return "directly behind";
  String side=az>0?"left":"right";      // positive azimuth IS the left, measured - see azimuth()
  if(a<45)return "front "+side;
  if(a<135)return "to the "+side;
  return "rear "+side;
 }

 /**
  * One line for the panel, for example
  * {@code 1.8 m away · 32° right (front right) · ear level}. Returns "" for the listener itself,
  * which has no distance from itself worth showing.
  */
 public static String describe(Scene s,int i){
  if(s==null||i<0||i>=Scene.COUNT||i==Scene.LISTENER)return "";
  double d=distance(s,i),a=azimuth(s,i),e=elevation(s,i);
  String up=Math.abs(e)<8?"ear level":String.format(java.util.Locale.US,"%.0f° %s",Math.abs(e),e>0?"above ear":"below ear");
  return String.format(java.util.Locale.US,"%.2f m away · %.0f° %s (%s) · %s",d,Math.abs(a),a>=0?"left":"right",sideWord(a),up);
 }

 /** The same numbers as a compact technical line, for the diagnostics/status panel. */
 public static String technical(Scene s,int i){
  if(s==null||i<0||i>=Scene.COUNT)return "";
  return String.format(java.util.Locale.US,"dist %.2f m · az %.1f° · el %.1f°",distance(s,i),azimuth(s,i),elevation(s,i));
 }
}
