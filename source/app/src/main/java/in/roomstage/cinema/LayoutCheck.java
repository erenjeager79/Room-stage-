// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 5 items <b>5.3 (F3)</b> and <b>5.5 (F12)</b>: telling the owner the truth about the picture on screen.
 *
 * <p><b>5.3, the warning that was never built.</b> Two speakers sitting on the same spot is inaudible as a separate
 * source and is almost always a mistake - and the owner asked to be warned about it. The drawing half of F3 shipped
 * earlier; this is the warning half, and it is a pure function so it can be proved on the host rather than only
 * hoped for in the UI.</p>
 *
 * <p><b>5.5, the picture matching the sound.</b> The rule this app must never break is that what you see is what you
 * hear. {@link #silentBecause} answers, for any object, why it is contributing nothing right now - muted, soloed
 * away, inactive in this layout, or set to silence - so the UI can say so instead of drawing a speaker that is
 * doing nothing.</p>
 */
public final class LayoutCheck {

 /** Two speakers closer than this, in scene units, are effectively the same spot. */
 public static final float SAME_SPOT=0.15f;

 private LayoutCheck(){}

 private static float dist(Scene s,int a,int b){
  float dx=s.x[a]-s.x[b],dy=s.y[a]-s.y[b],dz=s.z[a]-s.z[b];
  return (float)Math.sqrt(dx*dx+dy*dy+dz*dz);
 }

 /**
  * 5.3: pairs of ACTIVE objects that sit on effectively the same spot, as "A and B" strings.
  *
  * <p>Only active objects are compared, because two unused objects sharing a position is not a fault - and only
  * each pair once.</p>
  */
 public static String[] sameSpot(Scene s){
  if(s==null)return new String[0];
  int count=0;
  for(int i=0;i<Scene.SOURCES;i++)for(int j=i+1;j<Scene.SOURCES;j++)
   if(s.active(i)&&s.active(j)&&dist(s,i,j)<SAME_SPOT)count++;
  String[] out=new String[count];int k=0;
  for(int i=0;i<Scene.SOURCES;i++)for(int j=i+1;j<Scene.SOURCES;j++)
   if(s.active(i)&&s.active(j)&&dist(s,i,j)<SAME_SPOT)out[k++]=s.name(i)+" and "+s.name(j);
  return out;
 }

 /** A one-line warning for the UI, or null when there is nothing to warn about. */
 public static String sameSpotWarning(Scene s){
  String[] p=sameSpot(s);
  if(p.length==0)return null;
  StringBuilder b=new StringBuilder("These sit on the same spot, so you will not hear them separately: ");
  for(int i=0;i<p.length;i++){if(i>0)b.append("; ");b.append(p[i]);}
  return b.toString();
 }

 /**
  * 5.5 (F12): why this object is contributing nothing to what you hear right now, or null if it is audible.
  *
  * <p>This is the "picture must match the sound" rule made checkable: if this returns a reason, the UI must not
  * draw that object as though it were playing.</p>
  */
 public static String silentBecause(Scene s,int i){
  if(s==null||i<0||i>=Scene.SOURCES)return "there is no such object";
  if(!s.active(i))return "it is not used in this layout";
  if(s.mute[i])return "it is muted";
  boolean anySolo=false;
  for(int j=0;j<Scene.SOURCES;j++)if(s.active(j)&&s.solo[j])anySolo=true;
  if(anySolo&&!s.solo[i])return "another object is soloed";
  if(s.gain(i)==0f)return "its level is at silence";
  return null;
 }

 /** True when what is drawn for this object really is reaching the sound. */
 public static boolean audible(Scene s,int i){return silentBecause(s,i)==null;}

 /** How many of the layout's active objects you can actually hear right now. */
 public static int audibleCount(Scene s){
  if(s==null)return 0;
  int n=0;for(int i=0;i<Scene.SOURCES;i++)if(s.active(i)&&audible(s,i))n++;
  return n;
 }
}
