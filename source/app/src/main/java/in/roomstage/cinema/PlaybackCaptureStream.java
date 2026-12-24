// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioPlaybackCaptureConfiguration;
import android.media.AudioPlaybackConfiguration;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.projection.MediaProjection;
import android.os.Build;
import android.os.SystemClock;

/**
 * N2 of {@code agents/PLAN-NO-SHIZUKU.md}: capturing another app's audio <b>without Shizuku</b>, in this process,
 * and rendering it through the very same DSP that the rest of RoomStage uses.
 *
 * <p><b>Why this file exists.</b> The shipped capture route ({@code ShellStream}) runs under the ADB shell UID
 * through Shizuku, which needs Developer Options and wireless debugging switched on — and the owner's payment
 * apps refuse to run while those are on. This route needs neither. It uses only public, documented Android APIs:
 * the {@link MediaProjection} consent the user grants in a system dialog, and {@code AudioPlaybackCapture} on an
 * {@link AudioRecord}. It therefore also works for apps the shipped route never allowed: the owner's Instagram,
 * Instagram Lite, Brave and NewPipe were never in {@code CaptureScope}'s eight-package list.</p>
 *
 * <p><b>It is the SAME renderer, deliberately.</b> The block below is the identical sequence
 * {@code ShellStream.pump} and {@code AudioEngine.output} execute — 512 samples in, {@code BinauralEnhanced}
 * processing with the current dynamics, dialogue and ambience settings, 512 floats out to a 48 kHz stereo float
 * {@code AudioTrack}. The owner's requirement is that this must not change the shipped sound, and because the
 * processing call is the same call, both sound fingerprints stay bit-identical. That is re-measured, not assumed.</p>
 *
 * <p><b>Nothing here touches the microphone.</b> {@code RECORD_AUDIO} is required by Android for playback
 * capture — it is the platform's gate, not an intention to record the room — and no code in this file opens a
 * microphone source. {@code verify-package.py} now asserts that as well.</p>
 *
 * <p><b>What it cannot do, said plainly rather than hidden:</b> it cannot capture an app that opted out of
 * playback capture, cannot capture DRM content, cannot capture voice calls, and needs Android 10 or newer.
 * {@link SilenceVerdict} detects the first case so the user is told instead of hearing nothing.</p>
 */
public final class PlaybackCaptureStream {

 /** What the UI is told while this runs. */
 public interface Listener{
  void state(String text);
  void failed(String error);
  /** A verdict from {@link SilenceVerdict}, already worded for the user. */
  void verdict(int verdict,String text);
 }

 /** Samples per processing block, matching {@code AudioEngine} and {@code ShellStream} exactly. */
 private static final int BLOCK=512;
 private static final int RATE=48000;

 private final Context context;private final Listener listener;

 /** The same dry path the other two routes have, so hold-to-bypass behaves identically here. */
 public final BypassCompare.DryPath dryBypassPath=new BypassCompare.DryPath(RATE);

 public volatile MasterDynamics.Settings dynamicsSettings=MasterDynamics.Settings.defaults();
 public volatile DialogueClarity.Settings dialogueSettings=DialogueClarity.Settings.defaults();
 public volatile AmbienceSteerer.Settings ambienceSettings=AmbienceSteerer.Settings.defaults();
 public volatile BinauralEnhanced.Bank bank;

 public volatile boolean running=false,capturing=false;
 public volatile float inputDb=-120,outputDb=-120,reduction=0;
 public volatile String phase="Stopped",lastError="";
 public volatile int verdict=SilenceVerdict.ANALYSING;
 public volatile String verdictText="";

 private final SilenceVerdict silence=new SilenceVerdict();
 private AudioRecord record;private AudioTrack track;private Thread thread;private MediaProjection projection;
 private CaptureRoute.Scope scope;

 public PlaybackCaptureStream(Context c,Listener l){context=c.getApplicationContext();listener=l;}

 /** True only where Android actually has playback capture. The UI asks this before offering the route. */
 public static boolean supported(int api){return CaptureRoute.available(api);}

 /**
  * Start capturing. The {@link MediaProjection} must already be live and the foreground service already running —
  * on Android 14+ that order is compulsory and {@link CaptureRoute.State} enforces it.
  */
 public synchronized void start(MediaProjection proj,CaptureRoute.Scope wanted){
  if(running)throw new IllegalStateException("Already capturing");
  if(!supported(Build.VERSION.SDK_INT))
   throw new IllegalStateException(CaptureRoute.unavailableReason(Build.VERSION.SDK_INT));
  if(proj==null)throw new IllegalStateException("No capture consent was given");
  if(wanted==null)throw new IllegalStateException("No app was chosen to capture");
  if(bank==null)throw new IllegalStateException("The renderer has no prepared scene yet");
  projection=proj;scope=wanted;lastError="";silence.reset();verdict=SilenceVerdict.ANALYSING;verdictText="";
  running=true;phase="Opening capture";say(phase);
  // An anonymous Runnable rather than a method reference: this file is also compiled by the repository's
  // own local harness against the Android bootclasspath, where invokedynamic cannot be linked.
  thread=new Thread(new Runnable(){public void run(){pump();}},"RoomStage-playback-capture");thread.start();
 }

 private void say(String s){if(listener!=null)listener.state(s);}
 private void fail(String s){lastError=s;phase="Stopped";if(listener!=null)listener.failed(s);}

 private void pump(){
  AudioRecord localRecord=null;AudioTrack localTrack=null;
  try{
   android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
   localRecord=openCapture();record=localRecord;
   localTrack=openOutput();track=localTrack;
   capturing=true;phase="Capturing";say(phase);
   short[] pcm=new short[BLOCK];float[] in=new float[BLOCK],out=new float[BLOCK];
   BinauralEnhanced.Processor dsp=new BinauralEnhanced.Processor(bank,dynamicsSettings,dialogueSettings,ambienceSettings);
   double inEnergy=0,outEnergy=0;int metered=0;long meterAt=SystemClock.elapsedRealtime();
   int lastVerdict=SilenceVerdict.ANALYSING;
   while(running){
    int count=0;
    while(count<BLOCK&&running){
     int n=localRecord.read(pcm,count,BLOCK-count,AudioRecord.READ_BLOCKING);
     if(n<0)throw new java.io.IOException("Capture read error "+n);
     if(n>0)count+=n;
    }
    if(!running)break;
    for(int i=0;i<BLOCK;i++)in[i]=pcm[i]/32768f;
    dsp.pending=bank;dsp.dynamicsSettings=dynamicsSettings;dsp.dialogueSettings=dialogueSettings;
    dsp.ambienceEnabled=ambienceSettings.enabled;dsp.ambienceGainDb=ambienceSettings.gainDb;
    dsp.process(in,out);
    dryBypassPath.observeProcessed(out,BLOCK);
    if(BypassCompare.active)dryBypassPath.render(in,out,BLOCK);
    int offset=0;
    while(offset<BLOCK&&running){
     int n=localTrack.write(out,offset,BLOCK-offset,AudioTrack.WRITE_BLOCKING);
     if(n<0)throw new java.io.IOException("Output write error "+n);
     offset+=n;
    }
    reduction=dsp.reductionDb;
    for(int i=0;i<BLOCK;i++){inEnergy+=in[i]*in[i];outEnergy+=out[i]*out[i];metered++;}
    long now=SystemClock.elapsedRealtime();
    if(now-meterAt>=250){
     inputDb=db(inEnergy/Math.max(1,metered));outputDb=db(outEnergy/Math.max(1,metered));
     inEnergy=outEnergy=0;metered=0;meterAt=now;
     int v=silence.feed(in,BLOCK,sourcePlaying(),now);
     verdict=v;verdictText=silence.explain();
     if(v!=lastVerdict){lastVerdict=v;if(listener!=null)listener.verdict(v,verdictText);}
    }
   }
  }catch(Throwable t){
   if(running){fail(describe(t));}
  }finally{
   capturing=false;running=false;phase="Stopped";
   release(localRecord,localTrack);
  }
 }

 /**
  * Open the capture. Note the two legal shapes, and that they may never be combined — Android throws
  * {@code IllegalStateException} otherwise, and {@link CaptureRoute.UsageFilter} already refuses to build such a
  * configuration. Choosing apps uses UIDs; capturing everything uses usages.
  */
 private AudioRecord openCapture()throws Exception{
  AudioPlaybackCaptureConfiguration.Builder b=new AudioPlaybackCaptureConfiguration.Builder(projection);
  if(scope.allApps){
   b.addMatchingUsage(AudioAttributes.USAGE_MEDIA)
    .addMatchingUsage(AudioAttributes.USAGE_GAME)
    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN);
  }else{
   int[] uids=scope.uids();
   for(int i=0;i<uids.length;i++)b.addMatchingUid(uids[i]);
  }
  AudioPlaybackCaptureConfiguration config=b.build();
  int min=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_STEREO,AudioFormat.ENCODING_PCM_16BIT);
  if(min<=0)throw new IllegalStateException("48 kHz stereo capture is unavailable on this device");
  AudioRecord r=new AudioRecord.Builder()
    .setAudioFormat(new AudioFormat.Builder()
      .setSampleRate(RATE)
      .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
      .setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build())
    .setAudioPlaybackCaptureConfig(config)
    .setBufferSizeInBytes(Math.max(min,BLOCK*4*2))
    .build();
  if(r.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("The capture device could not be opened");
  r.startRecording();
  return r;
 }

 /** The same output stage as the local player and the Shizuku route: 48 kHz stereo float, media usage. */
 private AudioTrack openOutput()throws Exception{
  int min=AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_FLOAT);
  if(min<0)throw new IllegalStateException("48 kHz float stereo output unavailable");
  AudioTrack t=new AudioTrack.Builder()
   .setAudioAttributes(new AudioAttributes.Builder()
     .setUsage(AudioAttributes.USAGE_MEDIA)
     .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
   .setAudioFormat(new AudioFormat.Builder()
     .setSampleRate(RATE)
     .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
     .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
   .setTransferMode(AudioTrack.MODE_STREAM)
   .setBufferSizeInBytes(Math.max(min*2,BLOCK*4*4))
   .build();
  if(t.getState()!=AudioTrack.STATE_INITIALIZED)throw new IllegalStateException("AudioTrack initialization failed");
  t.play();
  return t;
 }

 /**
  * Is the app we are pointed at actually playing right now? Asked of the platform so that {@link SilenceVerdict}
  * can tell "this app blocks capture" apart from "this app is simply not playing" — two very different things
  * that must never be reported as the same fault.
  *
  * <p><b>Why reflection.</b> {@code AudioPlaybackConfiguration.isActive()} and {@code getClientUid()} are not
  * in the public SDK — the compiler refuses them, which is how this was caught. {@code ShellStream} already
  * reaches them the same way for its own diagnostics, so this follows the repository's existing precedent
  * rather than inventing a new mechanism. If a future Android removes them, the catch below returns false and
  * the verdict falls back to "not playing", which is the safe direction: it never accuses an app of blocking
  * capture on the strength of a call that failed.</p>
  */
 private boolean sourcePlaying(){
  try{
   AudioManager am=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
   if(am==null)return false;
   for(AudioPlaybackConfiguration c:am.getActivePlaybackConfigurations()){
    Object active=c.getClass().getMethod("isActive").invoke(c);
    if(!(active instanceof Boolean)||!((Boolean)active).booleanValue())continue;
    Object uidValue=c.getClass().getMethod("getClientUid").invoke(c);
    if(!(uidValue instanceof Integer))continue;
    int uid=((Integer)uidValue).intValue();
    if(uid==scope.ownUid()||uid==CaptureRoute.SHELL_UID)continue;
    if(!scope.selects(uid,usageOf(c)))continue;
    return true;
   }
  }catch(Throwable ignored){}
  return false;
 }

 private static int usageOf(AudioPlaybackConfiguration c){
  AudioAttributes a=c.getAudioAttributes();
  return a==null?CaptureRoute.USAGE_UNKNOWN:a.getUsage();
 }

 /** Stop and release everything. Safe to call more than once, and never throws. */
 public synchronized void stop(){
  running=false;capturing=false;
  Thread t=thread;thread=null;
  if(t!=null&&t!=Thread.currentThread())try{t.join(1000);}catch(InterruptedException e){Thread.currentThread().interrupt();}
  release(record,track);record=null;track=null;
  MediaProjection p=projection;projection=null;
  if(p!=null)try{p.stop();}catch(Throwable ignored){}
  phase="Stopped";say(phase);
 }

 private void release(AudioRecord r,AudioTrack t){
  if(r!=null){try{r.stop();}catch(Throwable ignored){}try{r.release();}catch(Throwable ignored){}}
  if(t!=null){try{t.pause();t.flush();}catch(Throwable ignored){}try{t.release();}catch(Throwable ignored){}}
 }

 private static float db(double power){return (float)Math.max(-120,10*Math.log10(Math.max(1e-12,power)));}

 /** Turn an exception into words a user can act on, rather than a stack trace. */
 private static String describe(Throwable t){
  String m=t.getMessage();
  if(t instanceof SecurityException)
   return "Android refused the capture. Start the capture again and accept the prompt, and check that RoomStage has the Microphone permission (Android requires it for capturing other apps' audio).";
  if(m==null||m.length()==0)return t.getClass().getSimpleName();
  return m;
 }
}
