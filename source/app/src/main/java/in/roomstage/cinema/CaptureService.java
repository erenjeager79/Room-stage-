// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.IBinder;

/**
 * N3 of {@code agents/PLAN-NO-SHIZUKU.md}: the foreground service that owns a no-Shizuku capture session.
 *
 * <p><b>Why it is a separate service.</b> {@code StreamService} is the shipped Shizuku route and is pinned byte for
 * byte by the repository's own audits, including {@code foregroundServiceType="mediaPlayback"}. Playback capture
 * needs the {@code mediaProjection} type instead, so putting this in its own service leaves the shipped route
 * completely untouched — which is the whole promise of this build.</p>
 *
 * <p><b>The order here is not a style choice.</b> On Android 14 and newer, calling {@code startForeground} with the
 * {@code mediaProjection} type before the user has granted consent throws {@code SecurityException} and kills the
 * process, and calling {@code getMediaProjection} before the service is in the foreground throws as well. So the
 * sequence below is exactly: consent has already been granted by the Activity → start the service → go foreground
 * with the mediaProjection type → only then {@code getMediaProjection}. {@link CaptureRoute.State} encodes the same
 * order and its test proves every other order is refused.</p>
 *
 * <p><b>The notification is compulsory, not decorative.</b> Android requires a visible notification for this
 * service type, and on Android 15+ shows a prominent status-bar chip while it runs. That was disclosed to the owner
 * before the work started.</p>
 *
 * <p><b>Nothing is held statically after the service dies.</b> The owner's standing rule is "no memory leaks", so
 * {@link #onDestroy()} releases the projection, stops the stream and clears the static reference.</p>
 */
public final class CaptureService extends Service implements PlaybackCaptureStream.Listener {

 public static final String ACTION_START="in.roomstage.cinema.CAPTURE_START";
 public static final String ACTION_STOP="in.roomstage.cinema.CAPTURE_STOP";
 public static final String EXTRA_RESULT_CODE="resultCode";
 public static final String EXTRA_RESULT_DATA="resultData";
 private static final String CHANNEL="roomstage-capture";
 private static final int NOTIFICATION_ID=4711;

 /** True while a no-Shizuku session is running. Mirrors the flag style {@code StreamService} already uses. */
 public static volatile boolean requested=false;
 public static volatile String phase="Stopped",lastError="",verdictText="";
 public static volatile int verdict=SilenceVerdict.ANALYSING;
 /** The live stream, so the Activity can read levels and change settings. Cleared in {@link #onDestroy()}. */
 public static volatile PlaybackCaptureStream live;

 private PlaybackCaptureStream stream;private MediaProjection projection;
 private int resultCode;private Intent resultData;private CaptureRoute.Scope scope;

 /** Set by the Activity before starting the service: which apps the user chose. */
 public static volatile String[] chosenPackages;
 public static volatile int[] chosenUids;

 @Override public IBinder onBind(Intent intent){return null;}

 @Override public int onStartCommand(Intent intent,int flags,int startId){
  String action=intent==null?ACTION_STOP:intent.getAction();
  if(ACTION_STOP.equals(action)){stopEverything();stopSelf();return START_NOT_STICKY;}
  if(intent!=null){
   resultCode=intent.getIntExtra(EXTRA_RESULT_CODE,0);
   resultData=(Intent)intent.getParcelableExtra(EXTRA_RESULT_DATA);
  }
  // A second consent while a session is already running: release the OLD capture first, so the new
  // projection does not have to fight it. The stale-callback guard above keeps the teardown harmless.
  if(stream!=null||projection!=null){releaseCaptureOnly();}
  // 1. foreground FIRST, with the mediaProjection type, and only because consent was already granted.
  try{
   goForeground();
  }catch(Throwable t){
   lastError="Android refused to start the capture service: "+t;
   phase="Stopped";requested=false;stopSelf();return START_NOT_STICKY;
  }
  // 2. only now may the consent token be turned into a projection.
  try{
   MediaProjectionManager mpm=(MediaProjectionManager)getSystemService(Context.MEDIA_PROJECTION_SERVICE);
   if(mpm==null)throw new IllegalStateException("This device has no media projection service");
   final MediaProjection mp=mpm.getMediaProjection(resultCode,resultData);
   if(mp==null)throw new IllegalStateException("The capture consent was not granted or has expired");
   projection=mp;
   // FIXED 2026-12-25 after the owner's first device test: "Android ended the capture session" appeared
   // straight away. CAUSE, and it was a real bug in this file: asking for consent a second time makes the
   // system STOP the previous projection ("another media projection session starts"), and the old callback
   // then ran and killed the NEW session too. An independent app hit the identical bug
   // (github.com/tessie1993/geode-app PR #1385: "a stale onStop could stop a newer one").
   // Each projection now gets its OWN callback, and a stop that is no longer for the current projection is
   // ignored instead of being allowed to tear down a healthy session.
   projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){
    if(projection!=mp)return;   // a stale stop from a projection we already replaced - ignore it
    phase="Stopped";requested=false;
    verdictText="Android ended this capture session. That happens when you tap the cast chip, when the screen "
     +"locks on Android 15+, or when another screen capture starts. Just tap the button to start it again.";
    stopEverything();stopSelf();
   }},null);
   startCapture();
  }catch(Throwable t){
   lastError="Could not start the capture: "+t;
   phase="Stopped";requested=false;stopEverything();stopSelf();
  }
  return START_NOT_STICKY;
 }

 private void goForeground(){
  NotificationManager nm=(NotificationManager)getSystemService(Context.NOTIFICATION_SERVICE);
  if(nm!=null){
   NotificationChannel ch=new NotificationChannel(CHANNEL,"RoomStage capture",NotificationManager.IMPORTANCE_LOW);
   ch.setDescription("Shown while RoomStage is capturing another app's audio");
   nm.createNotificationChannel(ch);
  }
  Notification n=new Notification.Builder(this,CHANNEL)
   .setContentTitle("RoomStage is rendering captured audio")
   .setContentText("Capturing another app without Shizuku. Tap to stop.")
   .setSmallIcon(android.R.drawable.ic_media_play)
   .setOngoing(true)
   .build();
  if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION_ID,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
  else startForeground(NOTIFICATION_ID,n);
 }

 private void startCapture()throws Exception{
  String[] pkgs=chosenPackages;int[] uids=chosenUids;
  int own=android.os.Process.myUid();
  if(pkgs==null||uids==null||pkgs.length==0)scope=CaptureRoute.Scope.all(own);
  else scope=CaptureRoute.Scope.of(own,pkgs,uids);
  stream=new PlaybackCaptureStream(getApplicationContext(),this);
  live=stream;requested=true;
  phase="Starting";stream.start(projection,scope);
 }

 /** Release the audio capture and the projection, but keep the service alive for the next one. */
 private void releaseCaptureOnly(){
  PlaybackCaptureStream s=stream;stream=null;live=null;
  if(s!=null)try{s.stop();}catch(Throwable ignored){}
  MediaProjection p=projection;projection=null;
  if(p!=null)try{p.stop();}catch(Throwable ignored){}
 }

 private void stopEverything(){
  requested=false;
  PlaybackCaptureStream s=stream;stream=null;live=null;
  if(s!=null)try{s.stop();}catch(Throwable ignored){}
  MediaProjection p=projection;projection=null;
  if(p!=null)try{p.stop();}catch(Throwable ignored){}
  try{stopForeground(true);}catch(Throwable ignored){}
  phase="Stopped";
 }

 @Override public void onDestroy(){stopEverything();super.onDestroy();}

 // ---- what the capture tells the UI, forwarded to the static fields the Activity already polls ----
 @Override public void state(String text){phase=text;}
 @Override public void failed(String error){lastError=error;phase="Stopped";requested=false;}
 @Override public void verdict(int v,String text){verdict=v;verdictText=text;}
}
