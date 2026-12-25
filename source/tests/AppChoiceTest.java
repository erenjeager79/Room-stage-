import in.roomstage.cinema.*;

/** Build 3 item 3.11 (F10) - the choice of which media app to capture.
 *  The plan requires: experimental, OEM-dependent, OFF by default, CLEARLY LABELLED, and NO CHANGE WHEN OFF.
 *  All five are asserted here rather than promised. Written without lambdas. */
public final class AppChoiceTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}

 public static void main(String[] a)throws Exception{
  // ---- 1. OFF BY DEFAULT, and NOTHING CHANGES WHEN OFF ----
  AppChoice off=AppChoice.off(36);
  ok(!off.experimentalPerApp,"the experimental per-app choice is OFF by default");
  ok(!off.usesPerAppChoice(),"and when off it is not used at all, so the existing whole-screen behaviour is untouched");
  ok(off.count()==0,"and no app is chosen");
  ok("Capture choice: whole screen".equals(off.label()),"and the label says plainly that it is the whole screen, not something experimental");

  // ---- 2. CLEARLY LABELLED as experimental whenever it IS on ----
  AppChoice on=AppChoice.off(36).withExperimentalPerApp(true);
  ok(on.usesPerAppChoice(),"switched on, on a device that supports it, it is used");
  ok(on.label().indexOf("EXPERIMENTAL")>=0,"the label ALWAYS contains the word EXPERIMENTAL when it is on: \""+on.label()+"\"");
  ok(on.explanation().indexOf("Experimental")>=0,"and the explanation beside it says so too");
  ok(on.explanation().indexOf("no app can bypass that")>=0,"and it states the honest limit: some apps block capture and no app can bypass that");
  AppChoice old=AppChoice.off(31).withExperimentalPerApp(true);
  ok(!old.usesPerAppChoice(),"on Android 11 the system cannot offer a per-app choice, so switching it on still does not use it");
  ok(old.label().indexOf("needs Android 14")>=0,"and the label says exactly why: \""+old.label()+"\"");

  // ---- 3. OEM-DEPENDENT, stated rather than hidden ----
  ok(on.label().indexOf("depends on your phone maker")>=0,"the label says it depends on the phone maker, which is the OEM dependency the plan requires to be disclosed");
  ok(AppChoice.perAppSupported(34)&&AppChoice.perAppSupported(36),"Android 14 and newer are treated as supporting it");
  ok(!AppChoice.perAppSupported(33),"and Android 13 is not");

  // ---- 4. choosing apps: real package names only, no duplicates, bounded ----
  AppChoice c=off.withPackage("com.google.android.youtube").withPackage("com.stash.app");
  ok(c.count()==2,"two real package names are accepted");
  ok(c.contains("com.stash.app")&&c.contains("com.google.android.youtube"),"and both are remembered");
  ok(c.withPackage("com.stash.app").count()==2,"adding the same app twice does not duplicate it");
  ok(c.withoutPackage("com.stash.app").count()==1,"removing one leaves the other");
  ok(c.withoutPackage("not.there") == c || c.withoutPackage("not.there").count()==2,"removing something absent changes nothing");
  ok(c.packageAt(9)==null,"asking past the end returns null rather than throwing");
  AppChoice bad=off.withPackage("not a package").withPackage("").withPackage(null).withPackage("a").withPackage(".leading.dot").withPackage("trailing.");
  ok(bad.count()==0,"nonsense package names are refused, not stored - "+bad.count()+" were accepted out of 6 attempts");
  ok("com.stash.app".equals(AppChoice.normalize("  com.stash.app  ")),"surrounding whitespace is trimmed rather than making a second, different entry");
  AppChoice many=off;for(int i=0;i<200;i++)many=many.withPackage("com.example.app"+i);
  ok(many.count()==AppChoice.MAX_PACKAGES,"the list is bounded at "+AppChoice.MAX_PACKAGES+", so it can never grow without limit");

  // ---- 5. storage round-trips, and damaged text becomes the shipped OFF state ----
  AppChoice full=off.withPackage("com.brave.browser").withPackage("com.vivo.gallery").withExperimentalPerApp(true);
  String text=full.encode();
  ok(AppChoice.decode(text,36).encode().equals(text),"the whole choice survives encode -> decode unchanged ("+text+")");
  ok(AppChoice.decode(null,36).experimentalPerApp==false,"a missing setting decodes to OFF, the shipped state");
  ok(AppChoice.decode("rubbish",36).count()==0&&!AppChoice.decode("rubbish",36).experimentalPerApp,"a damaged setting decodes to OFF with nothing chosen, rather than throwing");
  ok(AppChoice.decode("APP1,1,2,com.a.b",36).count()==0,"a count that disagrees with the list is refused rather than half-believed");
  ok(AppChoice.decode("XX1,1,0",36).experimentalPerApp==false,"an unknown version decodes to OFF");
  ok(AppChoice.decode("APP1,1,1,BAD PACKAGE",36).count()==0,"a damaged package inside the list refuses the whole setting rather than keeping part of it");

  // ---- 6. immutability, so nothing drifts ----
  AppChoice base=AppChoice.off(36);
  base.withPackage("com.a.b").withExperimentalPerApp(true);
  ok(base.count()==0&&!base.experimentalPerApp,"the original object is unchanged - these are immutable");

  // ---- 7. 5.1: the switch REALLY changes the capture request (this was a shipped defect) ----
  AppChoice def=AppChoice.off(36);
  ok("createConfigForDefaultDisplay".equals(def.consentConfigMethod()),
     "OFF asks for the WHOLE DISPLAY, which is exactly the Build 4 behaviour that escaped the 'Share one app' trap");
  ok(def.asksForWholeDisplay(),"and it says so plainly");
  AppChoice exp=AppChoice.off(36).withExperimentalPerApp(true);
  ok("createConfigForUserChoice".equals(exp.consentConfigMethod()),
     "ON asks the system for its own per-app picker - the switch now genuinely changes the request, where before it changed nothing at all");
  ok(!exp.asksForWholeDisplay(),"and it no longer asks for the whole display");
  AppChoice oldApi=AppChoice.off(31).withExperimentalPerApp(true);
  ok("createConfigForDefaultDisplay".equals(oldApi.consentConfigMethod()),
     "ON but on Android 11, which cannot offer a picker, falls back to the whole display rather than asking for something that does not exist");
  boolean flips=true;
  AppChoice t=AppChoice.off(36);
  for(int i=0;i<20;i++){t=t.withExperimentalPerApp(i%2==0);
   String m=t.consentConfigMethod();
   if((i%2==0)&&!"createConfigForUserChoice".equals(m))flips=false;
   if((i%2==1)&&!"createConfigForDefaultDisplay".equals(m))flips=false;}
  ok(flips,"switching it on and off 20 times flips the real request every single time - the control is genuinely wired, not decorative");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY AppChoiceTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
