// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 3 item <b>3.11 (F10)</b> of {@code agents/PLAN-BUILDS.md}: the choice of which media app to capture.
 *
 * <p><b>EXPERIMENTAL, AND SAID SO IN THE APP.</b> The plan marks this item experimental and OEM-dependent, off by
 * default, clearly labelled, and requiring no change when off. All four of those are enforced here rather than
 * promised.</p>
 *
 * <p><b>What it can and cannot do, honestly.</b> On Android 14 and newer the system's own capture prompt lets the
 * person choose a single app instead of the whole screen - that is {@code createConfigForUserChoice()} as opposed
 * to the whole-display configuration. So this control does <i>not</i> unlock capture of apps that opt out of audio
 * capture; no app can do that at the API level. What it does is let the owner reach the per-app choice
 * deliberately, and say so plainly. Because it depends on the OEM's build of that dialog, it is labelled
 * experimental in the UI, and the state says so too.</p>
 *
 * <p><b>Off means untouched.</b> When off, {@link #usesPerAppChoice()} is false and the existing whole-display
 * behaviour is used exactly as it is today, so nothing changes at all.</p>
 */
public final class AppChoice {

 /** The owner's chosen app packages, kept as an ordered, de-duplicated list. */
 private final String[] packages;
 /** Whether the experimental per-app choice is switched on. OFF by default. */
 public final boolean experimentalPerApp;
 /** The Android API level this was decided on. */
 public final int api;

 /** The shortest package name that could possibly be real. */
 public static final int MIN_PACKAGE_LENGTH=3;
 public static final int MAX_PACKAGES=64;

 private AppChoice(String[] p,boolean perApp,int api){packages=p;experimentalPerApp=perApp;this.api=api;}

 /** The shipped state: nothing chosen, experimental per-app choice OFF. */
 public static AppChoice off(int api){return new AppChoice(new String[0],false,api);}

 /**
  * Whether the system can offer a per-app choice on this device. Android 14 (API 34) introduced it, and the plan
  * requires this to be treated as OEM-dependent, so the answer is advisory and the UI must still say experimental.
  */
 public static boolean perAppSupported(int api){return api>=34;}

 /** True only when the owner has switched it on AND the device can actually offer it. */
 public boolean usesPerAppChoice(){return experimentalPerApp&&perAppSupported(api);}

 /** How the UI must label this. Always says experimental, because the plan requires it to be clearly labelled. */
 public String label(){
  if(!experimentalPerApp)return "Capture choice: whole screen";
  if(!perAppSupported(api))return "Capture choice: one app (EXPERIMENTAL - needs Android 14 or newer)";
  return "Capture choice: one app (EXPERIMENTAL - depends on your phone maker)";
 }

 /**
  * 5.1: WHICH system configuration the capture consent must ask for, decided here so it can be PROVED on the host
  * rather than only read in the activity.
  *
  * <p><b>This exists because of a real defect.</b> Until Build 5 the 3.11 switch was labelled, stored and shown, but
  * the consent request always asked for the whole display, so the control did nothing whatsoever. The decision now
  * lives in this one pure method and the activity calls it, so {@code AppChoiceTest} can assert both branches.</p>
  *
  * @return {@code createConfigForUserChoice} only when the owner turned the experimental choice on AND the device
  *         can offer it; otherwise {@code createConfigForDefaultDisplay}, which is the whole-display request that
  *         Build 4 introduced to escape the "Share one app" trap. OFF must keep that behaviour exactly.
  */
 public String consentConfigMethod(){return usesPerAppChoice()?"createConfigForUserChoice":"createConfigForDefaultDisplay";}

 /** True when the request that will be made is the whole display, i.e. the shipped Build 4 behaviour. */
 public boolean asksForWholeDisplay(){return !usesPerAppChoice();}

 /** A one-line explanation shown next to it, so the label is not the only warning. */
 public String explanation(){
  return "Experimental. Your phone decides whether the app picker appears, and some apps block audio capture entirely - no app can bypass that.";
 }

 public int count(){return packages.length;}
 public String packageAt(int i){return i>=0&&i<packages.length?packages[i]:null;}
 public boolean contains(String pkg){for(int i=0;i<packages.length;i++)if(packages[i].equals(pkg))return true;return false;}

 /** Add a package. Rejects anything that is not a plausible package name, and never stores duplicates. */
 public AppChoice withPackage(String pkg){
  String clean=normalize(pkg);
  if(clean==null||contains(clean)||packages.length>=MAX_PACKAGES)return this;
  String[] next=new String[packages.length+1];
  System.arraycopy(packages,0,next,0,packages.length);next[packages.length]=clean;
  return new AppChoice(next,experimentalPerApp,api);
 }

 /** Remove a package by name; returns the same object when it was not there. */
 public AppChoice withoutPackage(String pkg){
  String clean=normalize(pkg);
  if(clean==null||!contains(clean))return this;
  String[] next=new String[packages.length-1];int k=0;
  for(int i=0;i<packages.length;i++)if(!packages[i].equals(clean))next[k++]=packages[i];
  return new AppChoice(next,experimentalPerApp,api);
 }

 /** Turn the experimental per-app choice on or off. Off is the shipped default. */
 public AppChoice withExperimentalPerApp(boolean on){return new AppChoice(packages,on,api);}

 /** A package name is accepted only if it looks like one: dot-separated, no spaces, no empty parts. */
 public static String normalize(String pkg){
  if(pkg==null)return null;
  String t=pkg.trim();
  if(t.length()<MIN_PACKAGE_LENGTH||t.length()>255)return null;
  if(t.startsWith(".")||t.endsWith(".")||t.indexOf("..")>=0)return null;
  for(int i=0;i<t.length();i++){
   char c=t.charAt(i);
   boolean ok=(c>='a'&&c<='z')||(c>='A'&&c<='Z')||(c>='0'&&c<='9')||c=='_'||c=='.';
   if(!ok)return null;
  }
  return t;
 }

 /** One line of text, so the choice survives a restart. */
 public String encode(){
  StringBuilder b=new StringBuilder("APP1,").append(experimentalPerApp?1:0).append(',').append(packages.length);
  for(int i=0;i<packages.length;i++)b.append(',').append(packages[i]);
  return b.toString();
 }

 /** Reads what encode wrote. Anything damaged becomes the shipped OFF state, never a guess. */
 public static AppChoice decode(String value,int api){
  AppChoice off=off(api);
  if(value==null)return off;
  try{
   String[] a=value.split(",");
   if(a.length<3||!"APP1".equals(a[0])||!(a[1].equals("0")||a[1].equals("1")))return off;
   int n=Integer.parseInt(a[2]);
   if(n<0||n>MAX_PACKAGES||a.length!=3+n)return off;
   AppChoice r=new AppChoice(new String[0],"1".equals(a[1]),api);
   for(int i=0;i<n;i++){String p=normalize(a[3+i]);if(p==null)return off;r=r.withPackage(p);}
   return r;
  }catch(Throwable t){return off;}
 }
}
