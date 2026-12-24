// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * N1 of {@code agents/PLAN-NO-SHIZUKU.md}: the decisions behind the <b>no-Shizuku</b> capture route, written
 * as pure logic so that every one of them can be executed and counted on a plain host JVM.
 *
 * <p><b>Why this route exists.</b> The shipped route ({@code ShellStream} + Shizuku) needs Developer Options and
 * wireless debugging switched on, and the owner's payment apps refuse to run while those are on. Android has a
 * public alternative that needs neither: {@code MediaProjection} consent plus {@code AudioPlaybackCapture} on an
 * {@code AudioRecord}, available since API 29. The owner proved on their own device, with the built-in screen
 * recorder, that all five of their apps are capturable this way.</p>
 *
 * <p><b>Why a separate file.</b> It touches nothing that already exists. {@code CaptureScope}'s allowlist is
 * untouched and keeps rejecting unknown packages — this route is a <i>different</i> mechanism, mediated by
 * Android's own consent dialog and by the source app's own opt-in, not a relaxation of the old one.
 * {@code CaptureRouteTest} asserts that the old allowlist still refuses what it always refused.</p>
 *
 * <p><b>What is modelled here, and why each part is here rather than inside the Android calls.</b></p>
 * <ul>
 * <li><b>{@link #available(int)}</b> — {@code AudioPlaybackCapture} did not exist before API 29. RoomStage's
 * {@code minSdk} stays 26, so on API 26-28 this route is genuinely unavailable and the UI must say so instead
 * of failing at runtime.</li>
 * <li><b>{@link #capturableUsage(int)}</b> — Android only ever delivers audio whose usage is
 * {@code USAGE_UNKNOWN}, {@code USAGE_MEDIA} or {@code USAGE_GAME}. Voice calls, notifications and alarms can
 * never be captured by this route; that is a platform rule, not a bug, and the owner was told so.</li>
 * <li><b>{@link Scope}</b> — which apps to capture, chosen by the user, turned into UIDs. The same safety
 * rules as {@code CaptureScope} apply: never the app's own UID, never the shell UID 2000, never a system UID
 * below 10000.</li>
 * <li><b>{@link State}</b> — the capture lifecycle, including the ordering Android 14+ enforces and turns into a
 * {@code SecurityException} when it is broken: <i>consent first, then start the foreground service, then call
 * {@code getMediaProjection} once the service is already in the foreground.</i> Getting this order wrong is the
 * documented way apps crash on Android 14/15, so it is encoded here and every illegal order is tested.</li>
 * </ul>
 *
 * <p>No Android class appears in this file, which is exactly why the ordering rules can be proved by a test
 * rather than hoped for on a device.</p>
 */
public final class CaptureRoute {

 private CaptureRoute(){}

 /** {@code AudioPlaybackCapture} was added in Android 10 (API 29). Below that it does not exist at all. */
 public static final int MIN_API=29;

 /** Android {@code AudioAttributes} usages that this route can ever deliver. */
 public static final int USAGE_UNKNOWN=0,USAGE_MEDIA=1,USAGE_VOICE_COMMUNICATION=2,USAGE_GAME=14;

 /** The ADB shell UID. This route must never accept it, exactly as {@code CaptureScope} never accepts it. */
 public static final int SHELL_UID=2000;

 /** Ordinary application UIDs start here; anything below is the system and must never be a capture target. */
 public static final int FIRST_APP_UID=10000;

 /** True only where the platform actually has {@code AudioPlaybackCapture}. */
 public static boolean available(int api){return api>=MIN_API;}

 /**
  * True only for the three usages the platform will hand to a playback capture. Everything else — voice calls
  * above all — is not capturable, by Android's rule, and no amount of code in RoomStage changes that.
  */
 public static boolean capturableUsage(int usage){return usage==USAGE_UNKNOWN||usage==USAGE_MEDIA||usage==USAGE_GAME;}

 /** Why a route is unavailable, in the words the UI should show. Null when it is available. */
 public static String unavailableReason(int api){
  if(available(api))return null;
  return "Capturing without Shizuku needs Android 10 or newer (this phone reports API "+api+"). "
       + "Local playback still works here; capturing another app still needs the Shizuku route.";
 }

 // ------------------------------------------------------------------ scope: which apps, chosen by the user

 /**
  * The user's chosen apps. Deliberately mirrors the safety rules of {@link CaptureScope} — the target must be a
  * different, ordinary application — because those rules are correct and this route is not an excuse to drop
  * them. What differs is <i>who</i> is trusted: here the user picks in the UI and Android's consent dialog plus
  * the source app's own manifest decide, so no hard-coded package list is needed for the route to be safe.
  */
 public static final class Scope {
  /** Capture every app the platform offers for media playback, rather than a chosen list. */
  public final boolean allApps;
  private final String[] packages;private final int[] uids;private final int ownUid;
  private Scope(boolean all,String[] p,int[] u,int own){allApps=all;packages=p;uids=u;ownUid=own;}

  /** A scope covering everything the platform will deliver for media usage. */
  public static Scope all(int ownUid){
   if(ownUid<FIRST_APP_UID)throw new IllegalArgumentException("Expected ordinary application owner UID");
   return new Scope(true,new String[0],new int[0],ownUid);
  }

  /** A scope covering exactly the chosen apps. Each one must be a different ordinary application. */
  public static Scope of(int ownUid,String[] pkgs,int[] uids){
   if(ownUid<FIRST_APP_UID)throw new IllegalArgumentException("Expected ordinary application owner UID");
   if(pkgs==null||uids==null)throw new IllegalArgumentException("Both packages and UIDs are required");
   if(pkgs.length!=uids.length)throw new IllegalArgumentException("Every package needs its UID");
   if(pkgs.length==0)throw new IllegalArgumentException("Choose at least one app, or use Scope.all");
   String[] p=new String[pkgs.length];int[] u=new int[uids.length];
   for(int i=0;i<pkgs.length;i++){
    if(pkgs[i]==null||pkgs[i].length()==0)throw new IllegalArgumentException("Empty package name at "+i);
    if(uids[i]<FIRST_APP_UID)throw new IllegalArgumentException("Not an ordinary application UID: "+uids[i]);
    if(uids[i]==ownUid)throw new IllegalArgumentException("RoomStage cannot capture itself");
    if(uids[i]==SHELL_UID)throw new IllegalArgumentException("The shell UID is never a capture target");
    for(int j=0;j<i;j++)if(u[j]==uids[i])throw new IllegalArgumentException("The same app was chosen twice: "+pkgs[i]);
    p[i]=pkgs[i];u[i]=uids[i];
   }
   return new Scope(false,p,u,ownUid);
  }

  /** The chosen package names, in the order the user chose them. Empty for {@link #all(int)}. */
  public String[] packages(){String[] c=new String[packages.length];System.arraycopy(packages,0,c,0,packages.length);return c;}
  /** The chosen UIDs, for {@code addMatchingUid}. Empty for {@link #all(int)}. */
  public int[] uids(){int[] c=new int[uids.length];System.arraycopy(uids,0,c,0,uids.length);return c;}
  /** This app's own UID, which must always be excluded from a capture. */
  public int ownUid(){return ownUid;}

  /** Whether a given playing app would be captured. Pure, so a host test can check it. */
  public boolean selects(int uid,int usage){
   if(uid<FIRST_APP_UID||uid==ownUid||uid==SHELL_UID)return false;
   if(!capturableUsage(usage))return false;
   if(allApps)return true;
   for(int i=0;i<uids.length;i++)if(uids[i]==uid)return true;
   return false;
  }
 }

 // -------------------------------------------------------- usage filter: the two forms may never be combined

 /**
  * Android throws {@code IllegalStateException} if {@code addMatchingUsage} and {@code excludeUsage} are both
  * used on one configuration. Modelling that here means RoomStage can never build such a configuration, and a
  * test proves it in both directions instead of the rule being remembered.
  */
 public static final class UsageFilter {
  public static final int NONE=0,MATCH=1,EXCLUDE=2;
  private int mode=NONE;private final java.util.ArrayList<Integer> usages=new java.util.ArrayList<Integer>();
  public int mode(){return mode;}
  public int[] usages(){int[] r=new int[usages.size()];for(int i=0;i<r.length;i++)r[i]=usages.get(i).intValue();return r;}

  /** Corresponds to {@code addMatchingUsage}. Only capturable usages may be asked for. */
  public UsageFilter addMatchingUsage(int usage){
   if(mode==EXCLUDE)throw new IllegalStateException("addMatchingUsage() and excludeUsage() cannot be used together");
   if(!capturableUsage(usage))throw new IllegalArgumentException("Usage "+usage+" can never be captured");
   mode=MATCH;usages.add(Integer.valueOf(usage));return this;
  }

  /** Corresponds to {@code excludeUsage}. */
  public UsageFilter excludeUsage(int usage){
   if(mode==MATCH)throw new IllegalStateException("excludeUsage() and addMatchingUsage() cannot be used together");
   mode=EXCLUDE;usages.add(Integer.valueOf(usage));return this;
  }
 }

 // ------------------------------------------------------------------------------- the lifecycle, and its order

 /**
  * The states of one capture session. The order below is not a preference — on Android 14+ breaking it throws
  * {@code SecurityException} and takes the process down, which is a documented real-world crash. Each transition
  * is therefore guarded, and {@code CaptureRouteTest} walks the legal path and then attempts every illegal one.
  */
 public static final class State {
  public static final int IDLE=0,CONSENT_PENDING=1,CONSENT_GRANTED=2,SERVICE_STARTING=3,
                  SERVICE_FOREGROUND=4,PROJECTION_OPEN=5,CAPTURING=6,STOPPED=7,FAILED=8;
  private int state=IDLE;private String reason="";private boolean consentSpent,projectionSpent;

  public int state(){return state;}
  public String reason(){return reason;}
  public static String name(int s){
   switch(s){case IDLE:return "IDLE";case CONSENT_PENDING:return "CONSENT_PENDING";case CONSENT_GRANTED:return "CONSENT_GRANTED";
    case SERVICE_STARTING:return "SERVICE_STARTING";case SERVICE_FOREGROUND:return "SERVICE_FOREGROUND";
    case PROJECTION_OPEN:return "PROJECTION_OPEN";case CAPTURING:return "CAPTURING";case STOPPED:return "STOPPED";
    case FAILED:return "FAILED";default:return "UNKNOWN";}
  }

  private void need(int expected,String what){
   if(state!=expected)throw new IllegalStateException(what+" needs "+name(expected)+" but the session is "+name(state));
  }

  /** Step 1: show the system consent dialog. Only legal from IDLE, STOPPED or FAILED. */
  public void requestConsent(int api){
   if(!available(api))throw new IllegalStateException("This route needs API "+MIN_API+" or newer, not "+api);
   if(state!=IDLE&&state!=STOPPED&&state!=FAILED)throw new IllegalStateException("Consent already requested: "+name(state));
   state=CONSENT_PENDING;reason="";
  }
  /** The user pressed Start in the system dialog. */
  public void consentGranted(){need(CONSENT_PENDING,"consentGranted");state=CONSENT_GRANTED;}
  /** The user pressed Cancel. The session returns to IDLE and nothing was started. */
  public void consentDenied(){need(CONSENT_PENDING,"consentDenied");state=IDLE;reason="the user declined the capture prompt";}
  /** Step 2, and only AFTER consent: start the foreground service with the mediaProjection type. */
  public void startForegroundService(){need(CONSENT_GRANTED,"startForegroundService");state=SERVICE_STARTING;}
  /** The service called startForeground() and is now really in the foreground. */
  public void serviceForeground(){need(SERVICE_STARTING,"serviceForeground");state=SERVICE_FOREGROUND;}
  /** Step 3: call getMediaProjection(). Legal only once the service is in the foreground, and only once per consent. */
  public void openProjection(){
   need(SERVICE_FOREGROUND,"openProjection");
   if(consentSpent)throw new IllegalStateException("The consent token is single-use; ask the user again");
   consentSpent=true;state=PROJECTION_OPEN;
  }
  /** Step 4: open the AudioRecord with the playback-capture configuration and start reading. */
  public void startCapture(){
   need(PROJECTION_OPEN,"startCapture");
   if(projectionSpent)throw new IllegalStateException("This projection has already been used for a capture");
   projectionSpent=true;state=CAPTURING;
  }
  /** The projection is still open, so a second capture on it is not allowed. Stop and ask again. */
  public void stop(){
   if(state==IDLE)throw new IllegalStateException("Nothing is running");
   state=STOPPED;reason="";
  }
  /** Something failed; the reason is kept so the UI can say what happened. */
  public void fail(String why){
   if(why==null||why.length()==0)throw new IllegalArgumentException("A failure needs a reason");
   state=FAILED;reason=why;
  }
  /** Android revoked the token (the user tapped the cast chip, or the screen locked on Android 15+). */
  public void projectionStoppedBySystem(){state=STOPPED;reason="Android ended the capture session";}

  /** True while audio is really being read. */
  public boolean capturing(){return state==CAPTURING;}
  /** Whether a fresh consent prompt is needed before the next capture — true once the token has been spent. */
  public boolean needsFreshConsent(){return consentSpent;}
 }
}
