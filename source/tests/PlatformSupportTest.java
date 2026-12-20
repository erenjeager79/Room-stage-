// Preview allowlist tests, not Android execution/compatibility tests.
import in.roomstage.cinema.PlatformSupport;
public final class PlatformSupportTest {
 static int checks;static void check(boolean value,String label){if(!value)throw new AssertionError(label);checks++;System.out.println("PASS platform profile: "+label);}
 public static void main(String[] args){
  check(PlatformSupport.backgroundEnabled(34),"Android 14 tablet accepted");
  check(PlatformSupport.backgroundEnabled(36),"Android 16 phone accepted");
  check(!PlatformSupport.backgroundEnabled(35),"un-audited Android 15 not silently enabled by a range check");
  check(!PlatformSupport.backgroundEnabled(33),"older background profile refused");
  check(!PlatformSupport.backgroundEnabled(37),"future profile not silently enabled");
  check(!PlatformSupport.backgroundEnabled(-1),"negative profile refused");
  check(!PlatformSupport.backgroundEnabled(999),"unknown profile refused");
  check(PlatformSupport.reference(34).equals("AOSP android-14.0.0_r75"),"tablet profile points to audited Android 14 tag");
  check(PlatformSupport.reference(36).equals("AOSP android-16.0.0_r1"),"phone profile points to audited Android 16 tag");
  check(PlatformSupport.reference(35).contains("No audited"),"unknown profile not described as audited");
  check(PlatformSupport.requirement().contains("Android 14/API 34")&&PlatformSupport.requirement().contains("Android 16/API 36"),"requirement explains both enabled versions");
  System.out.println("PASS: "+checks+" platform-profile specification checks. NOT device compatibility/capture validation.");
 }
}
