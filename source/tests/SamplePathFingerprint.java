import in.roomstage.cinema.*;
import java.io.*;
import java.security.*;
import java.util.*;

/**
 * THE PROOF THAT BUILD 3's SAMPLE-PATH WORK IS SAFE.
 *
 * <p>{@code ShippedSoundFingerprint} hashes the real output of {@code BinauralEnhanced.Processor} and its value,
 * {@code 1358d62f...}, is frozen in CI. This fingerprint runs <i>the identical stimulus</i> but with
 * {@link LiveStages} inserted after every block - exactly where it is inserted in {@code AudioEngine}.
 *
 * <p><b>Three things it must demonstrate, or the wiring does not ship:</b></p>
 * <ol>
 * <li>With every control neutral, the hash is <b>bit-identical</b> to the frozen shipped-sound hash. Not close -
 *     the same 64 hex characters. That is what proves inserting these stages did not move the owner's sound.</li>
 * <li>With any control turned on, the hash <b>differs</b>, and it differs for each control individually - so the
 *     stages are genuinely in the signal path and not bypassed.</li>
 * <li>The neutral stage does not touch a sample, asserted on raw float bit patterns including negative zero.</li>
 * </ol>
 *
 * <p>Written without lambdas: the suite compiles every test against the Android bootclasspath.</p>
 */
public final class SamplePathFingerprint {

 /** The frozen shipped-sound hash. If this test cannot reproduce it, nothing else it says means anything. */
 static final String FROZEN="1358d62f55ab92d68e587eac5bd8f55dc926a9f02447d96df44b81d3632af663";

 static byte[] digest(MessageDigest md,float[] v,int n){
  for(int i=0;i<n;i++){int b=Float.floatToRawIntBits(v[i]);
   md.update((byte)(b>>>24));md.update((byte)(b>>>16));md.update((byte)(b>>>8));md.update((byte)b);}
  return new byte[0];
 }
 static String hex(byte[] b){StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format("%02x",x));return s.toString();}

 /**
  * Runs the EXACT stimulus of {@code ShippedSoundFingerprint} - same shared RNG seeded once, same per-trial scene
  * mutations, same mid-stream scene change, same block amplitudes, same float serialisation - so that with no
  * stages inserted the hash must come out as the frozen shipped-sound value, character for character.
  *
  * @param controls null to run the shipped path untouched, otherwise the owner's controls applied through
  *                 {@link LiveStages} after every block, exactly where {@code AudioEngine} calls it
  */
 static String run(Binaural.Dataset data,UserControls controls)throws Exception{
  MessageDigest md=MessageDigest.getInstance("SHA-256");
  DataOutputStream stream=new DataOutputStream(new DigestOutputStream(new OutputStream(){public void write(int b){}},md));
  Random rng=new Random(20261225);
  float[] in=new float[512],out=new float[512];
  LiveStages live=null;
  if(controls!=null){live=new LiveStages(48000);live.set(controls);}

  for(int mode=0;mode<=10;mode++){
   for(int trial=0;trial<4;trial++){
    Scene s=mode>=9?Scene.movie(mode):new Scene();
    s.mode=mode;
    if(trial>0){
     s.width=rng.nextFloat();s.rear=rng.nextFloat()*.5f;s.facing=rng.nextFloat()*360-180;s.trim=-rng.nextFloat()*18;
     s.enabled=(trial%2)==0;
     for(int i=0;i<Scene.COUNT;i++){s.x[i]=rng.nextFloat()*6-3;s.y[i]=rng.nextFloat()*3.5f;s.z[i]=rng.nextFloat()*6-3;s.db[i]=rng.nextFloat()*30-24;}
     if(trial%2==1)s.mute[trial%8]=true;
     if(trial%3==0)s.solo[trial%8]=true;
     s.topEnabled=(trial%2)==0;
    }
    MasterDynamics.Settings dyn=MasterDynamics.Settings.defaults();
    DialogueClarity.Settings dlg=(trial%2==0)?DialogueClarity.Settings.defaults():new DialogueClarity.Settings(false,.5f);
    AmbienceSteerer.Settings amb=(trial%2==1)?AmbienceSteerer.Settings.defaults():new AmbienceSteerer.Settings(false);
    // exactly what MainActivity.rebuildFilter does: the scene controls are applied to the SCENE before the
    // bank is prepared. At neutral this hands back the very same object, so nothing downstream can differ.
    // the two renderer-level controls are set exactly where MainActivity.rebuildFilter sets them
    BinauralEnhanced.surroundDelayMs=(controls==null)?0f:controls.surroundDelayMs;
    BinauralEnhanced.dialogueAllLayouts=(controls!=null)&&controls.dialogueAllLayouts;
    Scene prepared=(controls==null)?s:SpatialControls.apply(s,controls);
    BinauralEnhanced.Bank bank=BinauralEnhanced.Bank.prepare(data,prepared,amb.enabled);
    BinauralEnhanced.Processor p=new BinauralEnhanced.Processor(bank,dyn,dlg,amb);
    p.ambienceEnabled=amb.enabled;p.ambienceGainDb=amb.gainDb;
    if(live!=null){live.reset();live.set(controls);live.beginSafeStart();}
    for(int block=0;block<24;block++){
     if(trial>0&&block==12){
      Scene t=mode>=9?Scene.movie(mode):new Scene();
      t.mode=mode;t.width=rng.nextFloat();t.rear=rng.nextFloat()*.5f;t.facing=rng.nextFloat()*360-180;t.trim=-rng.nextFloat()*18;
      t.mute[(trial+1)%8]=true;t.db[1]=rng.nextFloat()*24-12;
      Scene preparedT=(controls==null)?t:SpatialControls.apply(t,controls);
      p.pending=BinauralEnhanced.Bank.prepare(data,preparedT,amb.enabled);
     }
     for(int n=0;n<512;n++)in[n]=(rng.nextFloat()-.5f)*(block%7==0?2f:.2f);
     p.process(in,out);
     if(live!=null){
      // 3.8: the stop fade only acts when playback ENDS. AudioEngine calls beginStopFade() on the end block,
      // so this reproduces that: begin the fade in the last third and keep processing, as the real stop does.
      if(controls.stopFadeMs>0&&block==16)live.beginStopFade();
      live.process(out,512);   // <-- exactly where AudioEngine calls it
     }
     for(float v:out)stream.writeFloat(v);
    }
   }
  }
  stream.close();
  BinauralEnhanced.surroundDelayMs=0f;BinauralEnhanced.dialogueAllLayouts=false;
  StringBuilder hex=new StringBuilder();
  for(byte b:md.digest())hex.append(String.format(java.util.Locale.US,"%02x",b&255));
  return hex.toString();
 }

 public static void main(String[] args)throws Exception{
  if(args.length<1){System.out.println("usage: SamplePathFingerprint <hrtf dataset>");System.exit(2);}
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));
  int checks=0,fails=0;
  System.out.println();

  // ---- 1. WITHOUT the stages at all, the frozen hash must reproduce, or this whole test is worthless ----
  String bare=run(data,null);
  boolean bareOk=bare.equals(FROZEN);checks++;if(!bareOk)fails++;
  System.out.println((bareOk?"PASS  ":"FAIL  ")+"the frozen shipped-sound hash reproduces exactly without the stages inserted");
  System.out.println("        expected "+FROZEN);
  System.out.println("        measured "+bare);
  if(!bareOk){System.out.println("\nSUMMARY SamplePathFingerprint: 0/1 passed, 1 failed");System.exit(1);}

  // ---- 2. WITH the stages inserted and EVERY CONTROL NEUTRAL, the hash must be IDENTICAL ----
  String neutral=run(data,UserControls.neutral());
  boolean neutOk=neutral.equals(FROZEN);checks++;if(!neutOk)fails++;
  System.out.println((neutOk?"PASS  ":"FAIL  ")+"WITH LiveStages inserted and every control neutral, the hash is BIT-IDENTICAL to the shipped sound");
  System.out.println("        expected "+FROZEN);
  System.out.println("        measured "+neutral);

  // ---- 3. and each control, turned on alone, must genuinely MOVE the sound ----
  UserControls[] on={
    UserControls.neutral().withBalanceDb(6f),
    UserControls.neutral().withBass(6f,UserControls.SPLIT_80),
    UserControls.neutral().withBass(-6f,UserControls.SPLIT_120),
    UserControls.neutral().withRoomSize(1.5f),
    UserControls.neutral().withNight(true,-24f),
    UserControls.neutral().withSafeStart(200,0f),
    UserControls.neutral().withSafeStart(0,-6f),
    UserControls.neutral().withClickFreeMs(30).withBalanceDb(-6f),
    UserControls.neutral().withStopFadeMs(200),
    UserControls.neutral().withNight(false,-12f),
    UserControls.neutral().withCrossfeed(0.5f),
    UserControls.neutral().withSurroundDelayMs(8f)};
  String[] names={"3.3 balance +6 dB","3.5 bass +6 dB at 80 Hz","3.5 bass -6 dB at 120 Hz","3.6 room size 1.5x",
                  "3.7 night on","3.9 safe start 200 ms","3.9 volume cap -6 dBFS","3.2 click-free 30 ms with balance -6 dB",
                  "3.8 stop fade 200 ms","3.7 loudness target -12 dBFS",
                  "5.7 headphone crossfeed 0.5","5.6 surround delay 8 ms"};
  System.out.println("        each control turned on ALONE must change the sound:");
  int moved=0;
  for(int i=0;i<on.length;i++){
   String h=run(data,on[i]);
   boolean diff=!h.equals(FROZEN);
   checks++;if(!diff)fails++;else moved++;
   System.out.println((diff?"PASS  ":"FAIL  ")+String.format("%-38s %s",names[i],diff?"changed "+h.substring(0,16)+"…":"DID NOT CHANGE - this control is not in the signal path"));
  }

  // ---- 4. the neutral stage does not touch a single sample, on the awkward values ----
  LiveStages ls=new LiveStages(48000);ls.set(UserControls.neutral());
  java.util.Random r=new java.util.Random(9);float[] blk=new float[512];
  for(int i=0;i<512;i++)blk[i]=(float)(r.nextFloat()-.5)*.4f;
  blk[0]=-0.0f;blk[1]=Float.MIN_VALUE;blk[2]=-Float.MIN_VALUE;
  float[] want=(float[])blk.clone();
  ls.process(blk,512);
  boolean bits=true;for(int i=0;i<512;i++)if(Float.floatToRawIntBits(blk[i])!=Float.floatToRawIntBits(want[i]))bits=false;
  checks++;if(!bits)fails++;
  System.out.println((bits?"PASS  ":"FAIL  ")+"the neutral stage does not touch one sample, asserted bit for bit including -0.0 and Float.MIN_VALUE");

  checks++;boolean rep=ls.isNeutral();if(!rep)fails++;
  System.out.println((rep?"PASS  ":"FAIL  ")+"and it reports itself neutral, so the audio thread can skip the work entirely");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY SamplePathFingerprint: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed"
    +(moved>0?"  ["+moved+"/"+on.length+" controls proved to move the shipped sound]":""));
  if(fails>0)System.exit(1);
 }
}
