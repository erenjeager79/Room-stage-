// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
/** Preview allowlist, not a device-compatibility certificate. Exact APIs additionally
 * must pass the shell helper's reflection preflight before any audio route opens. */
public final class PlatformSupport {
 private PlatformSupport(){}
 public static boolean backgroundEnabled(int api){return api==34||api==36;}
 public static String requirement(){return "Background preview enables Android 14/API 34 and Android 16/API 36 only; local playback remains available on API 26+";}
 public static String reference(int api){if(api==34)return "AOSP android-14.0.0_r75";if(api==36)return "AOSP android-16.0.0_r1";return "No audited background API profile";}
}
