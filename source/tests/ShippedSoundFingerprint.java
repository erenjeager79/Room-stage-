import in.roomstage.cinema.*;import java.io.*;import java.security.*;import java.util.*;

/**
 * THE FINGERPRINT OF THE SOUND THE OWNER ACTUALLY HEARS.
 *
 * <p><b>Why this file exists, and it matters.</b> Until 2026-12-25 this repository had exactly two sound
 * fingerprints, and Build 3's whole promise rested on them: "with every new control at its default, both
 * fingerprints are still bit-identical, therefore the shipped sound is unchanged". Checking which classes those
 * two actually execute showed the promise did not hold:</p>
 * <ul>
 * <li>{@code RendererFingerprint} calls {@code Binaural.Bank.prepare} — the ARCHIVED renderer.</li>
 * <li>{@code Ship1OutputFingerprint} runs {@code Binaural.Processor} — also the ARCHIVED renderer.</li>
 * <li>The shipped audio path — {@code AudioEngine}, {@code ShellStream} and {@code PlaybackCaptureStream} —
 *     runs {@code BinauralEnhanced.Processor}, and <b>neither fingerprint executes a single line of it</b>.</li>
 * </ul>
 * <p>So both hashes would have stayed identical even if the owner's actual sound had been changed. Every item in
 * Build 3 changes {@code BinauralEnhanced}, which means the proof the plan relied on was worthless for exactly
 * the thing it was supposed to protect. This file closes that hole: it hashes the real float output of
 * {@code BinauralEnhanced.Processor}, the renderer the owner listens to.</p>
 *
 * <p><b>What it covers.</b> All 11 layouts, a fixed RNG seed so it is reproducible, per-object position, level,
 * mute and solo, width, rear share, trim, facing, ambience on and off, dialogue clarity off and on, the
 * dynamics defaults, and scene changes in the middle of the stream — because a control that only misbehaves
 * while changing is exactly what this build must catch.</p>
 *
 * <p><b>The rule it enforces for Build 3.</b> Every new control added in Build 3 must leave THIS hash
 * bit-identical while that control sits at its default. That, and not the two older hashes, is what "proved
 * not to make the existing sound worse" now means.</p>
 */
public final class ShippedSoundFingerprint {

 public static void main(String[] args)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));
  MessageDigest md=MessageDigest.getInstance("SHA-256");
  DataOutputStream stream=new DataOutputStream(new DigestOutputStream(new OutputStream(){public void write(int b){}},md));
  Random rng=new Random(20261225);
  float[] in=new float[512],out=new float[512];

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
    BinauralEnhanced.Bank bank=BinauralEnhanced.Bank.prepare(data,s,amb.enabled);
    BinauralEnhanced.Processor p=new BinauralEnhanced.Processor(bank,dyn,dlg,amb);
    p.ambienceEnabled=amb.enabled;p.ambienceGainDb=amb.gainDb;
    // 24 blocks per trial, and the scene is changed in the middle for trials above zero, so a control that
    // behaves differently WHILE changing cannot hide from this hash.
    for(int block=0;block<24;block++){
     if(trial>0&&block==12){
      Scene t=mode>=9?Scene.movie(mode):new Scene();
      t.mode=mode;t.width=rng.nextFloat();t.rear=rng.nextFloat()*.5f;t.facing=rng.nextFloat()*360-180;t.trim=-rng.nextFloat()*18;
      t.mute[(trial+1)%8]=true;t.db[1]=rng.nextFloat()*24-12;
      p.pending=BinauralEnhanced.Bank.prepare(data,t,amb.enabled);
     }
     for(int n=0;n<512;n++)in[n]=(rng.nextFloat()-.5f)*(block%7==0?2f:.2f);
     p.process(in,out);
     for(float v:out)stream.writeFloat(v);
    }
   }
  }
  stream.close();
  StringBuilder hex=new StringBuilder();
  for(byte b:md.digest())hex.append(String.format(Locale.US,"%02x",b&255));
  System.out.println(hex+"  shipped BinauralEnhanced output: 11 layouts x 4 trials x 24 blocks, scene changed mid-stream");
 }
}
