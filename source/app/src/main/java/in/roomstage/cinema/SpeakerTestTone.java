// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * F1 — Build 2, item 2.7 of {@code agents/PLAN-BUILDS.md}. A soft test tone from ONE virtual
 * speaker, played only while the owner asks for it.
 *
 * <p><b>Why this file is new and standalone.</b> Nothing that already exists calls it, so adding it
 * cannot change the shipped sound. That is not a hope: {@code RendererFingerprint} and
 * {@code Ship1OutputFingerprint} are re-run after this file is added and must keep their pinned
 * values, because no existing code path reaches this class.</p>
 *
 * <p><b>The sound design, and the reasoning behind each number.</b></p>
 * <ul>
 * <li><b>It is placed by the app's own renderer, not by a panner written here.</b> The tone is mono
 *     noise fed through {@link BinauralEnhanced} — the shipped renderer, not the archived
 *     {@code Binaural} — with a scene in which the chosen speaker is the only one audible. So what the
 *     owner hears comes from the same HRTF and the same speaker position the app itself uses. A separate
 *     pan law would prove nothing about the app.</li>
 * <li><b>Fixed, quiet, known level.</b> The noise itself is {@link #SOURCE_PEAK} (about −26 dBFS) and the
 *     rendered output is hard-clamped to {@link #OUTPUT_CEILING} (about −6 dBFS). The per-speaker level
 *     slider is deliberately NOT applied to the tone: the point of the tone is to compare speakers, and
 *     it cannot be compared if the owner's own level trims make one speaker louder than another.</li>
 * <li><b>Peak protection stays in the path; the leveler does not.</b> The tone runs through a real
 *     {@link MasterDynamics} configured as {@code protection ON, leveler OFF, strength 0}. Protection
 *     stays because this code can make sound. The leveler is off because a corrective leveler would take
 *     a deliberately quiet test tone and pull it up to the −18 dBFS target — the opposite of "soft", and
 *     a genuine hazard for a tone the owner taps repeatedly.</li>
 * <li><b>No click, ever.</b> The tone fades in and out over {@link #FADE_FRAMES} frames (10 ms at
 *     48 kHz) and always ends on exact digital silence.</li>
 * <li><b>Silent unless asked.</b> There is no timer, no automatic start and no background path. Sound
 *     exists only between {@link #play} and {@link #stop}, and {@link #stop} is called from the
 *     activity's pause, stop and destroy.</li>
 * </ul>
 *
 * <p>The DSP half of this class deliberately touches no Android type, so the host test
 * {@code SpeakerToneTest} can execute the real thing on a normal JVM and measure it — see
 * {@code source/tests/SpeakerToneTest.java}.</p>
 */
public final class SpeakerTestTone {

 public static final int RATE=48000;
 /** Peak amplitude of the generated noise, about -26 dBFS. Chosen to be clearly audible and clearly soft. */
 public static final float SOURCE_PEAK=.05f;
 /** Hard clamp applied to the rendered tone, about -6 dBFS. Independent of any user setting. */
 public static final float OUTPUT_CEILING=.5f;
 /** Fade length in frames, 10 ms at 48 kHz, used at both ends so the tone never clicks. */
 public static final int FADE_FRAMES=480;
 /** Frames per rendered block. 512 interleaved floats, the same block size AudioEngine uses. */
 public static final int BLOCK_FRAMES=256;
 /** Safety net: the tone stops itself after this long even if nobody calls stop(). 20 seconds. */
 public static final int MAX_FRAMES=RATE*20;

 /** Public on purpose: one instance owns one playing tone, so the activity can hold exactly one and stop it. */
 public SpeakerTestTone(){}

 // ------------------------------------------------------------------------------------------------
 // Pure part. No android.* type appears below, by design, so this runs and can be measured on a JVM.
 // ------------------------------------------------------------------------------------------------

 /**
  * A copy of {@code base} in which speaker {@code index} is the ONLY audible one, at a known level.
  * Returns null when that index cannot make a sound in this layout, so the caller can say so instead
  * of playing silence and letting the owner think the feature is broken.
  */
 public static Scene toneScene(Scene base,int index){
  if(base==null)return null;
  if(index==Scene.LISTENER)return null;                 // "You" is the listener's own position: nothing plays there
  if(index<0||index>=Scene.SOURCES)return null;
  if(!canSound(base,index))return null;                 // a speaker this layout does not have
  // The chosen speaker's REAL position, taken from the scene the owner is looking at.
  float px=base.x[index],py=base.y[index],pz=base.z[index];
  Scene s=base.copy();
  s.mode=Scene.ALL_OBJECTS;
  // WHY the tone is placed by moving one object instead of by unmuting the chosen speaker.
  // Measured, not assumed: the first version of this method simply muted every other source in the
  // owner's own layout, and the host test showed Rear Left, Rear Right and both Side speakers
  // producing EXACTLY 0.0 in 5.1 and 7.1. The reason is in the renderer: addDirection() gives the
  // surround and side taps OPPOSITE signs for the two stereo inputs (prepareMovie: SURR51_W*width*sign,
  // sign=+1/-1), so a mono tone - identical in both inputs - cancels to nothing there. That is correct
  // behaviour for the app, because surrounds are meant to carry the left-right DIFFERENCE signal; it
  // just means a mono test tone can never excite them through the movie matrix.
  // addDirection() reads the POSITION out of s.x/s.y/s.z, so moving a symmetrically routed object to the
  // speaker's own coordinates makes the tone come from exactly where that speaker is drawn. Source 2 is
  // fed symmetrically and never cancels, so it is the carrier. This also means the tone works in every
  // layout, which unmuting did not.
  s.x[2]=px;s.y[2]=py;s.z[2]=pz;
  s.rear=0f;                                            // keeps the carrier's own weight at full value
  s.facing=base.facing;                                 // the tone respects which way the listener faces
  for(int i=0;i<Scene.SOURCES;i++){s.solo[i]=false;s.mute[i]=(i!=2);}
  s.db[2]=0;                                            // known level, so speakers can be compared
  return s;
 }

 /** True when this index is a speaker that exists and can be heard in this layout. */
 public static boolean canSound(Scene base,int index){
  if(base==null||index<0||index>=Scene.SOURCES||index==Scene.LISTENER)return false;
  if(index==Scene.TOP)return base.movie();              // Top Center only exists in the cinema layouts
  return base.active(index)||base.movie();
 }

 /** Protection ON, leveler OFF, no extra output gain. See the class comment for why. */
 public static MasterDynamics.Settings toneDynamics(){return new MasterDynamics.Settings(true,false,0f,0f);}

 /** The level the tone is clamped to. Exposed so the test asserts against the same number the code uses. */
 public static float ceiling(){return OUTPUT_CEILING;}

 /** True when this speaker can be tested in this scene; used by the UI to avoid offering a dead button. */
 public static boolean canTest(Scene base,int index){return toneScene(base,index)!=null;}

 /**
  * One rendered voice. Construct, call {@link #fill} repeatedly, then {@link #fadeOut} and keep
  * calling {@link #fill} until {@link #finished}.
  */
 public static final class Voice {
  private final BinauralEnhanced.Processor dsp;
  private final float[] mono=new float[BLOCK_FRAMES];
  private final MasterDynamics dynamics;
  // A one-element array, not a long, because the noise generator mutates its state in place. It was
  // written as a plain long first, which made fill() call the wrong overload and throw immediately -
  // caught the first time the test was run, not by reading the code.
  private final long[] rng={0x9E3779B97F4A7C15L};         // fixed seed: the tone is the same every time
  private int fadeIn=0,fadeOut=-1,framesDone=0;
  private boolean finished=false;

  public Voice(Binaural.Dataset data,Scene base,int index){
   Scene s=toneScene(base,index);
   if(s==null)throw new IllegalArgumentException("That speaker makes no sound in this layout");
   // The SHIPPED renderer, never the archived Binaural. Note where prepare() actually lives: it is a
   // static factory INSIDE BinauralEnhanced.Bank (two-space indent in the source), not directly on
   // BinauralEnhanced - calling BinauralEnhanced.prepare(...) does not compile. Proved with a four-line
   // reproduction before this was written.
   BinauralEnhanced.Bank bank=BinauralEnhanced.Bank.prepare(data,s);
   dynamics=new MasterDynamics(RATE,2,toneDynamics());
   dsp=new BinauralEnhanced.Processor(bank,toneDynamics(),DialogueClarity.Settings.defaults(),null);
  }

  /** Fills {@code out} with {@link #BLOCK_FRAMES} interleaved stereo frames of tone. */
  public void fill(float[] out){
   if(out==null||out.length<BLOCK_FRAMES*2)return;
   if(finished){java.util.Arrays.fill(out,0,BLOCK_FRAMES*2,0f);return;}
   for(int n=0;n<BLOCK_FRAMES;n++){
    mono[n]=nextNoise(rng)*SOURCE_PEAK;
    float g=1f;
    if(fadeIn<FADE_FRAMES){g*=fadeIn/(float)FADE_FRAMES;fadeIn++;}          // 10 ms fade in, no click
    if(fadeOut>=0){float f=1f-fadeOut/(float)FADE_FRAMES;if(f<=0){g=0;}else g*=f;fadeOut++;if(fadeOut>FADE_FRAMES)finished=true;}
    mono[n]*=g;
   }
   // mono -> stereo interleaved input for the renderer
   float[] in=new float[BLOCK_FRAMES*2];
   for(int n=0;n<BLOCK_FRAMES;n++){in[n*2]=mono[n];in[n*2+1]=mono[n];}
   dsp.process(in,out);
   dynamics.process(out,0,BLOCK_FRAMES,1f,toneDynamics());
   for(int n=0;n<BLOCK_FRAMES*2;n++){
    float v=out[n];
    if(!Float.isFinite(v))v=0f;                                           // never let a NaN reach the DAC
    out[n]=Scene.clamp(v,-OUTPUT_CEILING,OUTPUT_CEILING);
   }
   framesDone+=BLOCK_FRAMES;
   if(framesDone>=MAX_FRAMES)finished=true;                               // 20 s safety net
  }

  /** Begins the 10 ms fade out. The tone reaches exact digital silence and then reports finished. */
  public void fadeOut(){if(fadeOut<0)fadeOut=0;}
  public boolean finished(){return finished;}
  public int framesDone(){return framesDone;}
  public void reset(){dsp.reset();dynamics.reset();rng[0]=0x9E3779B97F4A7C15L;fadeIn=0;fadeOut=-1;framesDone=0;finished=false;}
 }

 /** Deterministic white noise in [-1,1]. xorshift64*, so the tone is identical on every run and test. */
 /** Deterministic white noise in [-1,1]. xorshift64*, mutating {@code state} in place. One overload only,
  *  deliberately: a second no-argument form was written first and it silently captured the call in fill(). */
 static float nextNoise(long[] state){
  long x=state[0];x^=(x>>>12);x^=(x<<25);x^=(x>>>27);state[0]=x;
  return (float)((x*0x2545F4914F6CDD1DL>>>40)/(double)(1<<23)-1.0);
 }

 // ------------------------------------------------------------------------------------------------
 // Android part. Sound exists only between play() and stop().
 // ------------------------------------------------------------------------------------------------

 private Thread thread;private volatile boolean running;private volatile int playingIndex=-1;

 /** True while the tone is actually sounding. */
 public synchronized boolean isPlaying(){return running&&playingIndex>=0;}
 /** Which speaker is sounding, or -1. */
 public synchronized int playingIndex(){return running?playingIndex:-1;}

 /**
  * Plays the test tone from one speaker. Returns false (and plays nothing) if that speaker cannot make
  * a sound in this layout, or if the device has no 48 kHz float stereo output. Any tone already playing
  * is stopped first, so two speakers can never sound at once.
  */
 public synchronized boolean play(final Binaural.Dataset data,final Scene base,final int index){
  stop();
  final Scene s=toneScene(base,index);
  if(s==null||data==null)return false;
  running=true;playingIndex=index;
  thread=new Thread(()->{
   android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
   android.media.AudioTrack track=null;
   try{
    int min=android.media.AudioTrack.getMinBufferSize(RATE,android.media.AudioFormat.CHANNEL_OUT_STEREO,android.media.AudioFormat.ENCODING_PCM_FLOAT);
    if(min<0)return;
    track=new android.media.AudioTrack.Builder()
      .setAudioAttributes(new android.media.AudioAttributes.Builder()
        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
      .setAudioFormat(new android.media.AudioFormat.Builder()
        .setSampleRate(RATE)
        .setEncoding(android.media.AudioFormat.ENCODING_PCM_FLOAT)
        .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_STEREO).build())
      .setBufferSizeInBytes(Math.max(min,BLOCK_FRAMES*2*4*4))
      .setTransferMode(android.media.AudioTrack.MODE_STREAM).build();
    if(track.getState()!=android.media.AudioTrack.STATE_INITIALIZED)return;
    Voice v=new Voice(data,s,index);
    float[] out=new float[BLOCK_FRAMES*2];
    track.play();
    boolean stopping=false;
    while(running&&!v.finished()){
     if(!stopping&&!running){v.fadeOut();stopping=true;}
     v.fill(out);
     track.write(out,0,BLOCK_FRAMES*2,android.media.AudioTrack.WRITE_BLOCKING);
    }
    // fade out even on a normal stop, so stopping never clicks either
    v.fadeOut();
    for(int n=0;n<(FADE_FRAMES/BLOCK_FRAMES)+2&&!v.finished();n++){v.fill(out);track.write(out,0,BLOCK_FRAMES*2,android.media.AudioTrack.WRITE_BLOCKING);}
    java.util.Arrays.fill(out,0f);
    track.write(out,0,BLOCK_FRAMES*2,android.media.AudioTrack.WRITE_BLOCKING);
   }catch(Throwable ignored){
    // A test tone must never be able to disturb the app. Any failure here simply ends the tone.
   }finally{
    if(track!=null){try{track.stop();}catch(Throwable ignored){}try{track.release();}catch(Throwable ignored){}}
    synchronized(SpeakerTestTone.this){running=false;playingIndex=-1;thread=null;}
   }
  },"RoomStage speaker test tone");
  thread.setDaemon(true);
  thread.start();
  return true;
 }

 /** Stops the tone. Safe to call at any time, including when nothing is playing. */
 public synchronized void stop(){
  running=false;playingIndex=-1;
  Thread t=thread;thread=null;
  if(t!=null){try{t.join(300);}catch(InterruptedException ignored){Thread.currentThread().interrupt();}}
 }
}
