// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * N6 of {@code agents/PLAN-NO-SHIZUKU.md}: deciding, with a number behind it, that a captured app is sending
 * digital silence because it refuses playback capture — so RoomStage can say so instead of pretending to work.
 *
 * <p><b>Why this exists.</b> The owner asked for Instagram, Instagram Lite, Brave, NewPipe and Stash FM without
 * Shizuku. Their own recorder test proved those five are capturable. But <i>other</i> apps are not: an app may
 * set {@code allowAudioPlaybackCapture="false"}, or play DRM content, and Android then hands the capturer
 * perfect digital silence with no error of any kind. The platform deliberately does not tell you. A user who
 * points RoomStage at such an app would otherwise just hear nothing and conclude RoomStage is broken.</p>
 *
 * <p><b>What it does.</b> It measures the RMS of the captured input block by block. If the source app is
 * reported to be playing, and the captured signal stays at digital silence for long enough, the verdict becomes
 * {@link #BLOCKED} and {@link #explain()} says, in plain words, that the app blocks capture and that the Shizuku
 * route is the option for that app. If the source app is simply not playing, the verdict is {@link #IDLE_SOURCE},
 * which is a completely different thing and must never be reported as "blocked".</p>
 *
 * <p><b>No allocation per block.</b> This runs on the audio thread, so {@link #feed(float[],int,boolean,long)}
 * computes in place and allocates nothing — the owner's standing rule is "no memory leaks", and a per-block
 * allocation on the audio path is exactly how that rule gets broken.</p>
 *
 * <p>This class is pure Java with no Android import, which is why {@code SilenceVerdictTest} can drive it with
 * synthetic silence and synthetic signal and count the results on a plain host JVM.</p>
 */
public final class SilenceVerdict {

 /** Still measuring; not enough evidence yet to say anything. */
 public static final int ANALYSING=0;
 /** Real audio is arriving from the captured app. Everything works. */
 public static final int SIGNAL=1;
 /** The app IS playing but sends digital silence: it refuses playback capture, or the content is DRM. */
 public static final int BLOCKED=2;
 /** The app is not playing anything at the moment. Not a fault, and never to be reported as "blocked". */
 public static final int IDLE_SOURCE=3;

 /**
  * Below this RMS the captured block counts as digital silence. Deliberately far below any real programme
  * material: 1e-5 full scale is about -100 dBFS, which no audible content reaches, while an opted-out app
  * delivers literally 0.0.
  */
 public static final float SILENCE_RMS=1e-5f;

 /** How long the source must be playing while we receive nothing before we call it blocked. */
 public static final long BLOCKED_AFTER_MS=3000;

 private int verdict=ANALYSING;
 private long silentWhilePlayingMs=0,lastSignalAtMs=-1,lastFeedMs=-1;
 private float lastRms=0f;
 private boolean everSawSignal=false;

 /** Back to the start. Called whenever a new capture session begins. */
 public void reset(){verdict=ANALYSING;silentWhilePlayingMs=0;lastSignalAtMs=-1;lastFeedMs=-1;lastRms=0f;everSawSignal=false;}

 /** The current verdict: one of {@link #ANALYSING}, {@link #SIGNAL}, {@link #BLOCKED}, {@link #IDLE_SOURCE}. */
 public int verdict(){return verdict;}

 /** The RMS of the last block, linear full scale. Kept so the UI can show a real number, not an adjective. */
 public float lastRms(){return lastRms;}

 /** The last block's RMS in dBFS, floored at -120 dB so the display never shows minus infinity. */
 public float lastRmsDb(){return (float)Math.max(-120.0,20.0*Math.log(Math.max(1e-6,lastRms))/Math.log(10.0));}

 /** True once real audio has been seen at least once in this session. */
 public boolean everSawSignal(){return everSawSignal;}

 /** How long the source has been playing while we received digital silence, in milliseconds. */
 public long silentWhilePlayingMs(){return silentWhilePlayingMs;}

 /**
  * Feed one block of captured samples.
  *
  * @param block         interleaved samples as captured, mono or stereo, any length
  * @param length        how many values of {@code block} are valid
  * @param sourcePlaying whether the source app is currently reported to be playing audio
  * @param nowMs         a monotonic clock in milliseconds
  * @return the current verdict after this block
  */
 public int feed(float[] block,int length,boolean sourcePlaying,long nowMs){
  if(block==null||length<=0)throw new IllegalArgumentException("A block with samples is required");
  if(length>block.length)throw new IllegalArgumentException("length exceeds the block");
  double sum=0;
  for(int i=0;i<length;i++){float v=block[i];sum+=(double)v*(double)v;}
  lastRms=(float)Math.sqrt(sum/length);
  long dt=(lastFeedMs<0)?0:Math.max(0,nowMs-lastFeedMs);
  lastFeedMs=nowMs;

  boolean silent=lastRms<SILENCE_RMS;
  if(!silent){everSawSignal=true;lastSignalAtMs=nowMs;silentWhilePlayingMs=0;verdict=SIGNAL;return verdict;}

  if(!sourcePlaying){silentWhilePlayingMs=0;verdict=everSawSignal?SIGNAL:IDLE_SOURCE;return verdict;}

  // The source says it is playing, and we are receiving nothing at all.
  silentWhilePlayingMs+=dt;
  verdict=(silentWhilePlayingMs>=BLOCKED_AFTER_MS)?BLOCKED:ANALYSING;
  return verdict;
 }

 /** The name of a verdict, for logs and tests. */
 public static String name(int v){
  switch(v){case ANALYSING:return "ANALYSING";case SIGNAL:return "SIGNAL";case BLOCKED:return "BLOCKED";
   case IDLE_SOURCE:return "IDLE_SOURCE";default:return "UNKNOWN";}
 }

 /**
  * What to tell the user, in plain words. Never blames the phone, and never claims a bypass that does not
  * exist: no app on Android can capture audio from an app that has opted out of playback capture.
  */
 public String explain(){
  switch(verdict){
   case SIGNAL:return "Audio is arriving from the captured app.";
   case BLOCKED:return "This app is playing, but it sends pure silence to a capture. It blocks audio capture "
     + "(or the content is DRM-protected). Android does not allow any app to bypass that, so nothing in RoomStage "
     + "can fix it. For this app, use the Shizuku route instead.";
   case IDLE_SOURCE:return "The app is not playing anything right now, so there is nothing to capture.";
   default:return "Measuring the captured signal ("+lastRmsDb()+" dBFS so far).";
  }
 }
}
