// Specification-only JVM tests: do NOT execute AudioMix/AudioPolicy/Binder.
import in.roomstage.cinema.CaptureScope;
import java.util.Arrays;
public final class CaptureScopeTest {
 static int checks;static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;System.out.println("PASS scope specification: "+name);}
 static void denied(Runnable r,String name){boolean refused=false;try{r.run();}catch(SecurityException expected){refused=true;}check(refused,name);}
 public static void main(String[] ignored){
  CaptureScope all=CaptureScope.create(CaptureScope.SYSTEM_MEDIA,-1,10345);
  check(all.systemWide&&all.targetUid==-1,"global mode has no selected-app UID");
  check(all.selects(10555,1)&&all.selects(10666,1),"global mode permits different apps' media without package selection");
  check(!all.selects(10345,1),"client output excluded");
  check(!all.selects(2000,1),"shell helper output excluded");
  check(!all.selects(10555,2)&&!all.selects(10555,4)&&!all.selects(10555,5),"voice, alarm and notification usages not selected");
  check(!all.selects(10555,14)&&!all.selects(10555,0),"game and unknown usages not selected");
  check(!all.selects(-1,1),"invalid negative UID not selected");
  check(Arrays.equals(all.excludedUids(),new int[]{10345,2000}),"both explicit Android UID-exclusion rules required");
  int[] copy=all.excludedUids();copy[0]=0;check(all.excludedUids()[0]==10345,"exclusion list cannot be mutated through returned array");
  CaptureScope yt=CaptureScope.create("com.google.android.youtube",10555,10345);
  check(!yt.systemWide&&yt.selects(10555,1)&&!yt.selects(10666,1),"restricted mode selects only approved target UID");
  check(!yt.selects(10555,4)&&!yt.selects(10345,1)&&!yt.selects(2000,1),"restricted mode retains usage and output-UID guards");
  for(String pkg:CaptureScope.PACKAGES)check(!CaptureScope.create(pkg,10555,10345).systemWide,"approved package variant: "+pkg);
  denied(()->CaptureScope.create("not.approved.app",10555,10345),"arbitrary package scope refused");
  denied(()->CaptureScope.create(null,10555,10345),"null scope refused");
  denied(()->CaptureScope.create(CaptureScope.SYSTEM_MEDIA,10555,10345),"global scope cannot smuggle a target UID");
  denied(()->CaptureScope.create("com.stash.app",10345,10345),"self capture target refused");
  denied(()->CaptureScope.create("com.stash.app",2000,10345),"shell capture target refused");
  denied(()->CaptureScope.create("com.stash.app",999,10345),"privileged UID target refused");
  denied(()->CaptureScope.create(CaptureScope.SYSTEM_MEDIA,-1,2000),"privileged owner UID refused");
  check(CaptureScope.MEDIA_USAGE==1&&CaptureScope.LOOPBACK_ONLY==2,"fixed media usage and exclusive-route constants");
  System.out.println("PASS: "+checks+" capture-scope specification checks. NOT Android routing/capture validation.");
 }
}
