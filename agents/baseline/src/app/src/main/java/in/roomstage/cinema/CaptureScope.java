// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
/** Pure routing specification. Android turns this into AudioMixingRule; this is not
 * a simulation of vendor routing. Never accepts an arbitrary target/package UID. */
public final class CaptureScope {
 public static final String SYSTEM_MEDIA="@system-media";
 public static final String[] PACKAGES={"com.google.android.youtube","com.google.android.apps.youtube.music","com.stash.app","com.stash.app.debug","com.mochyy.mochymusic","com.mochyy.mochymusic.debug","com.mochyy.mochymusic.profileable","com.mochyy.mochymusic.fast"};
 public static final int MEDIA_USAGE=1,LOOPBACK_ONLY=2,SHELL_UID=2000;
 public final boolean systemWide;public final String target;public final int targetUid,clientUid;
 private CaptureScope(String target,int uid,int client){this.target=target;this.targetUid=uid;this.clientUid=client;systemWide=SYSTEM_MEDIA.equals(target);}
 public static boolean approvedPackage(String target){for(String pkg:PACKAGES)if(pkg.equals(target))return true;return false;}
 public static boolean allowed(String target){return SYSTEM_MEDIA.equals(target)||approvedPackage(target);}
 public static CaptureScope create(String target,int uid,int client){
  if(client<10000)throw new SecurityException("Expected ordinary application owner UID");
  if(!allowed(target))throw new SecurityException("Unknown capture scope");
  if(SYSTEM_MEDIA.equals(target)){if(uid!=-1)throw new SecurityException("System-media scope must not supply a target UID");}
  else if(uid<10000||uid==client||uid==SHELL_UID)throw new SecurityException("Target must be a different approved app UID");
  return new CaptureScope(target,uid,client);
 }
 public int[] excludedUids(){return new int[]{clientUid,SHELL_UID};}
 /** Specification-level predicate, for host tests only. Actual routing must be tested on-device. */
 public boolean selects(int uid,int usage){return uid>=0&&usage==MEDIA_USAGE&&uid!=clientUid&&uid!=SHELL_UID&&(systemWide||uid==targetUid);}
}
