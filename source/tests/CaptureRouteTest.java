import in.roomstage.cinema.*;
import java.util.*;

/** N1 of agents/PLAN-NO-SHIZUKU.md - host acceptance for the no-Shizuku capture route's decisions.
 *  Everything here is executed and counted. The illegal orderings are attempted on purpose: a state machine
 *  that has never been refused has never been tested. Nothing is loosened to make a check pass.
 *  Written without lambdas because the repository's own suite compiles every test against the Android
 *  bootclasspath, where invokedynamic cannot be linked. */
public final class CaptureRouteTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static void eq(Object a,Object b,String s){ok(a==null?b==null:a.equals(b),s+(a==null?"":" ["+a+"]"));}

 /** A piece of code that is expected to throw. No lambdas, on purpose - see the class comment. */
 static abstract class Attempt{abstract void run();}
 static boolean ise(Attempt a){try{a.run();return false;}catch(IllegalStateException e){return true;}catch(RuntimeException e){return false;}}
 static boolean iae(Attempt a){try{a.run();return false;}catch(IllegalArgumentException e){return true;}catch(RuntimeException e){return false;}}

 public static void main(String[] args)throws Exception{
  final int OWN=10500; // RoomStage itself

  // ---- 1. API gating: AudioPlaybackCapture does not exist before API 29 ---------------------------------
  int firstYes=-1,countYes=0,mismatch=0;
  for(int api=21;api<=40;api++){
   boolean got=CaptureRoute.available(api);
   boolean want=api>=29;
   if(got!=want){mismatch++;System.out.println("FAIL  available("+api+") was "+got+" but must be "+want);}
   if(got){countYes++;if(firstYes<0)firstYes=api;}
  }
  ok(mismatch==0,"available(api) is correct at every level from 21 to 40 ("+mismatch+" mismatches)");
  ok(firstYes==29,"capture without Shizuku becomes available at exactly API 29, the level Android added it (first yes = "+firstYes+")");
  ok(countYes==12,"available on every level from 29 to 40 and on none below (yes count "+countYes+" of 20)");
  ok(!CaptureRoute.available(26)&&!CaptureRoute.available(27)&&!CaptureRoute.available(28),
     "API 26/27/28 answer NO, so an Android 8-9 phone is never promised a route it cannot run");
  ok(CaptureRoute.unavailableReason(28)!=null&&CaptureRoute.unavailableReason(28).indexOf("Android 10")>=0,
     "on API 28 the reason is stated in words, not left to fail silently");
  ok(CaptureRoute.unavailableReason(29)==null,"on API 29 there is no unavailable reason, because it is available");

  // ---- 2. which audio usages can ever be captured ------------------------------------------------------
  StringBuilder capturable=new StringBuilder();int capCount=0;
  for(int u=0;u<=16;u++)if(CaptureRoute.capturableUsage(u)){capturable.append(u).append(' ');capCount++;}
  ok(capCount==3,"exactly three usages are capturable, matching Android's own rule: {UNKNOWN, MEDIA, GAME} -> got {"+capturable.toString().trim()+"}");
  ok(CaptureRoute.capturableUsage(0)&&CaptureRoute.capturableUsage(1)&&CaptureRoute.capturableUsage(14),
     "UNKNOWN(0), MEDIA(1) and GAME(14) are capturable");
  ok(!CaptureRoute.capturableUsage(2),"voice communication (usage 2) is NOT capturable - a WhatsApp or phone call can never be captured, and the owner was told so");
  ok(!CaptureRoute.capturableUsage(4)&&!CaptureRoute.capturableUsage(5),"alarms and notifications are not capturable either");

  // ---- 3. the scope: the owner's own five apps must be representable ------------------------------------
  String[] owners={"com.instagram.android","com.instagram.lite","com.brave.browser","org.schabi.newpipe","com.stash.app"};
  int[] ownerUids={10101,10102,10103,10104,10105};
  final CaptureRoute.Scope scope=CaptureRoute.Scope.of(OWN,owners,ownerUids);
  ok(scope.packages().length==5,"the owner's five real apps fit in one scope: Instagram, Instagram Lite, Brave, NewPipe, Stash");
  ok(Arrays.equals(scope.uids(),ownerUids),"their five UIDs are kept in the order chosen, for addMatchingUid");
  boolean allFive=true;for(int i=0;i<5;i++)if(!scope.selects(ownerUids[i],CaptureRoute.USAGE_MEDIA))allFive=false;
  ok(allFive,"all five are selected when they play media audio - this is what the owner's own recorder test showed is possible");
  ok(!scope.selects(10999,CaptureRoute.USAGE_MEDIA),"an app the user did NOT choose is not captured");
  ok(!scope.selects(ownerUids[0],CaptureRoute.USAGE_VOICE_COMMUNICATION),"a chosen app is still not captured if it plays voice-call audio");

  // ---- 4. the scope keeps the old route's safety rules --------------------------------------------------
  ok(iae(new Attempt(){void run(){CaptureRoute.Scope.of(OWN,new String[]{"com.instagram.android"},new int[]{OWN});}}),
     "RoomStage cannot be made to capture itself");
  ok(iae(new Attempt(){void run(){CaptureRoute.Scope.of(OWN,new String[]{"x"},new int[]{2000});}}),
     "the ADB shell UID 2000 is refused, exactly as the Shizuku route refuses it");
  ok(iae(new Attempt(){void run(){CaptureRoute.Scope.of(OWN,new String[]{"x"},new int[]{999});}}),
     "a system UID below 10000 is refused");
  ok(iae(new Attempt(){void run(){CaptureRoute.Scope.of(OWN,new String[]{"a","b"},new int[]{10101});}}),
     "packages and UIDs of different lengths are refused");
  ok(iae(new Attempt(){void run(){CaptureRoute.Scope.of(OWN,new String[0],new int[0]);}}),
     "an empty list is refused rather than silently capturing nothing");
  ok(iae(new Attempt(){void run(){CaptureRoute.Scope.of(OWN,new String[]{"a","a"},new int[]{10101,10101});}}),
     "the same app chosen twice is refused");
  ok(iae(new Attempt(){void run(){CaptureRoute.Scope.of(OWN,new String[]{""},new int[]{10101});}}),
     "an empty package name is refused");
  ok(iae(new Attempt(){void run(){CaptureRoute.Scope.all(999);}}),"Scope.all still demands an ordinary owner UID");
  final CaptureRoute.Scope all=CaptureRoute.Scope.all(OWN);
  ok(all.allApps&&all.selects(12345,CaptureRoute.USAGE_MEDIA),"Scope.all selects any ordinary app playing media");
  ok(!all.selects(OWN,CaptureRoute.USAGE_MEDIA)&&!all.selects(2000,CaptureRoute.USAGE_MEDIA)&&!all.selects(500,CaptureRoute.USAGE_MEDIA),
     "Scope.all still never selects itself, the shell, or the system");

  // ---- 5. addMatchingUsage and excludeUsage may never be combined ---------------------------------------
  final CaptureRoute.UsageFilter m=new CaptureRoute.UsageFilter().addMatchingUsage(CaptureRoute.USAGE_MEDIA);
  eq(Integer.valueOf(m.mode()),Integer.valueOf(CaptureRoute.UsageFilter.MATCH),"a matching usage filter records MATCH");
  ok(ise(new Attempt(){void run(){m.excludeUsage(CaptureRoute.USAGE_GAME);}}),
     "asking for excludeUsage after addMatchingUsage is refused, as Android itself throws");
  final CaptureRoute.UsageFilter x=new CaptureRoute.UsageFilter().excludeUsage(CaptureRoute.USAGE_GAME);
  ok(ise(new Attempt(){void run(){x.addMatchingUsage(CaptureRoute.USAGE_MEDIA);}}),
     "asking for addMatchingUsage after excludeUsage is refused too - both directions");
  ok(iae(new Attempt(){void run(){new CaptureRoute.UsageFilter().addMatchingUsage(CaptureRoute.USAGE_VOICE_COMMUNICATION);}}),
     "a usage that can never be captured cannot even be requested");

  // ---- 6. the legal lifecycle, walked end to end --------------------------------------------------------
  CaptureRoute.State st=new CaptureRoute.State();
  eq(CaptureRoute.State.name(st.state()),"IDLE","a new session starts IDLE");
  st.requestConsent(34);eq(CaptureRoute.State.name(st.state()),"CONSENT_PENDING","asking for consent moves to CONSENT_PENDING");
  st.consentGranted();eq(CaptureRoute.State.name(st.state()),"CONSENT_GRANTED","the user pressing Start grants consent");
  st.startForegroundService();st.serviceForeground();
  eq(CaptureRoute.State.name(st.state()),"SERVICE_FOREGROUND","the service is started only AFTER consent and is now in the foreground");
  st.openProjection();eq(CaptureRoute.State.name(st.state()),"PROJECTION_OPEN","getMediaProjection() is called only once the service is in the foreground");
  st.startCapture();ok(st.capturing(),"audio is now really being read");
  ok(st.needsFreshConsent(),"after the token is spent, a fresh consent prompt is required next time - Android 14+ rule");

  // ---- 7. EVERY illegal ordering is refused -------------------------------------------------------------
  ok(ise(new Attempt(){void run(){new CaptureRoute.State().startForegroundService();}}),
     "starting the mediaProjection service with NO consent is refused - this is the documented Android 14/15 SecurityException crash");
  ok(ise(new Attempt(){void run(){new CaptureRoute.State().openProjection();}}),
     "getMediaProjection() with no consent at all is refused");
  final CaptureRoute.State a=new CaptureRoute.State();
  a.requestConsent(34);a.consentGranted();
  ok(ise(new Attempt(){void run(){a.openProjection();}}),
     "getMediaProjection() BEFORE the foreground service is up is refused - the exact order that crashes apps");
  ok(ise(new Attempt(){void run(){a.startCapture();}}),"starting to read audio before a projection exists is refused");
  final CaptureRoute.State b=new CaptureRoute.State();
  b.requestConsent(34);b.consentGranted();b.startForegroundService();
  ok(ise(new Attempt(){void run(){b.openProjection();}}),
     "getMediaProjection() while the service is only STARTING, not yet foreground, is refused");
  final CaptureRoute.State c=new CaptureRoute.State();
  c.requestConsent(34);c.consentGranted();c.startForegroundService();c.serviceForeground();c.openProjection();
  ok(ise(new Attempt(){void run(){c.openProjection();}}),
     "the consent token cannot be spent twice - it is single-use on Android 14+");
  c.startCapture();
  ok(ise(new Attempt(){void run(){c.startCapture();}}),"one projection cannot be used for two captures");
  ok(ise(new Attempt(){void run(){new CaptureRoute.State().stop();}}),
     "stopping a session that never started is refused rather than silently ignored");
  ok(ise(new Attempt(){void run(){new CaptureRoute.State().requestConsent(28);}}),
     "asking for this route on API 28 is refused before anything is started");

  // ---- 8. the ordinary unhappy paths behave, rather than crash ------------------------------------------
  CaptureRoute.State d=new CaptureRoute.State();
  d.requestConsent(34);d.consentDenied();
  eq(CaptureRoute.State.name(d.state()),"IDLE","declining the prompt returns cleanly to IDLE with nothing started");
  ok(d.reason().length()>0,"and the reason is kept for the UI: \""+d.reason()+"\"");
  CaptureRoute.State e=new CaptureRoute.State();
  e.requestConsent(34);e.consentGranted();e.startForegroundService();e.serviceForeground();e.openProjection();e.startCapture();
  e.projectionStoppedBySystem();
  eq(CaptureRoute.State.name(e.state()),"STOPPED","when Android ends the session it becomes STOPPED, not a crash");
  ok(e.reason().indexOf("Android")>=0,"and the UI can say why: \""+e.reason()+"\"");
  e.requestConsent(34);
  eq(CaptureRoute.State.name(e.state()),"CONSENT_PENDING","after a stop the user can start again, with a fresh prompt");
  CaptureRoute.State f=new CaptureRoute.State();
  f.fail("the app was not playing anything");
  eq(CaptureRoute.State.name(f.state()),"FAILED","a failure is a state, not an exception");
  ok(f.reason().equals("the app was not playing anything"),"the failure reason survives to the UI");
  ok(iae(new Attempt(){void run(){new CaptureRoute.State().fail("");}}),"a failure with no reason is refused");

  // ---- 9. THE GUARD THAT MATTERS MOST: the old route was NOT weakened to make room for the new one -----
  ok(!CaptureScope.allowed("com.instagram.android")&&!CaptureScope.allowed("com.brave.browser")
     &&!CaptureScope.allowed("org.schabi.newpipe"),
     "the Shizuku route's own allowlist STILL refuses Instagram, Brave and NewPipe - this work adds a new route, it does not loosen the old one");
  ok(CaptureScope.allowed("com.stash.app")&&CaptureScope.allowed("com.google.android.youtube"),
     "and it still accepts exactly what it always accepted (Stash and YouTube)");
  boolean stillThrows=false;
  try{CaptureScope.create("com.instagram.android",10101,OWN);}catch(SecurityException ex){stillThrows=true;}
  ok(stillThrows,"CaptureScope.create still throws SecurityException for an unlisted package, unchanged");

  System.out.println();
  // The LAST line follows the repository's existing convention ("SUMMARY <Name>: n/n passed, 0 failed"),
  // because both routes read it with `tail -1` and CI greps it for "0 failed". An earlier version ended
  // with "ALL PASS", which would have made CI report the test as FAILED while it had actually passed.
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY CaptureRouteTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
