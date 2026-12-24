import in.roomstage.cinema.*;

/** Build 3 (items 3.2-3.9) of agents/PLAN-BUILDS.md - host acceptance for the new sound controls.
 *  The point of this test is not that the controls exist. It is that EVERY ONE OF THEM IS NEUTRAL AT ITS
 *  DEFAULT, to the exact bit, because the build's promise is that the shipped sound does not move until the
 *  owner turns something on. Nothing here is loosened to make a check pass. */
public final class UserControlsTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static boolean bits(float a,float b){return Float.floatToRawIntBits(a)==Float.floatToRawIntBits(b);}

 public static void main(String[] args)throws Exception{
  UserControls n=UserControls.neutral();

  // ---- 1. the default state is neutral in every single field ------------------------------------------
  ok(n.isNeutral(),"UserControls.neutral() reports itself neutral");
  ok(n.clickFreeMs==0,"3.2 S1 click-free ramp defaults to 0 ms (off), so it cannot alter a moving control in the shipped sound");
  ok(n.balanceDb==0f,"3.3 S3 balance defaults to exactly 0 dB");
  ok(n.centreVoiceDb==0f,"3.3 S3 centre voice level defaults to exactly 0 dB");
  ok(!n.dialogueAllLayouts&&n.dialogueObject<0,"3.4 S4 dialogue clarity outside the cinema layouts defaults to OFF");
  ok(n.bassDb==0f&&n.bassSplitHz==80,"3.5 S5 bass bus defaults to 0 dB and the current 80 Hz split");
  ok(bits(n.roomSize,1f),"3.6 S6 room size defaults to exactly 1.0, the present geometry");
  ok(!n.nightMode&&bits(n.loudnessTargetDb,-18f),"3.7 S10 night setting off and the loudness target at the current -18 dBFS");
  ok(n.stopFadeMs==0,"3.8 S11 fade on stop defaults to 0 ms (the current hard cut)");
  ok(n.safeStartMs==0&&n.volumeCapDb==0f,"3.9 F8 safe start and the volume cap are both off by default");

  // ---- 2. and every neutral control produces EXACTLY the neutral number, bit for bit -------------------
  float[] bg=n.balanceGains();
  ok(bits(bg[0],1f)&&bits(bg[1],1f),"neutral balance gives gains of exactly 1.0 and 1.0, not 0.9999999");
  ok(bits(n.centreVoiceGain(),1f),"neutral centre voice level gives exactly 1.0");
  ok(bits(n.bassGain(),1f),"neutral bass level gives exactly 1.0");
  ok(bits(n.effectiveTargetDb(),-18f),"neutral loudness target is exactly -18 dBFS, the current reference");
  ok(bits(n.distanceScale(),1f),"neutral room size gives a distance scale of exactly 1.0");
  ok(!n.hasVolumeCap()&&bits(n.volumeCapLinear(),1f),"no volume cap means a limit of exactly 1.0, i.e. no limit at all");

  // ---- 3. a control that IS turned on really does something, measured ----------------------------------
  UserControls bal=n.withBalanceDb(6f);
  float[] g=bal.balanceGains();
  ok(g[0]>g[1],"balance +6 dB makes the left louder than the right (left "+g[0]+", right "+g[1]+")");
  ok(bits(Math.max(g[0],g[1]),1f),"and it ATTENUATES the other side rather than boosting, so balance can never push the output into the limiter");
  UserControls cb=n.withCentreVoiceDb(-6f);
  ok(cb.centreVoiceGain()<1f&&cb.centreVoiceGain()>0f,"centre voice -6 dB gives a real gain below 1 ("+cb.centreVoiceGain()+")");
  UserControls bs=n.withBass(-6f,UserControls.SPLIT_120);
  ok(bs.bassGain()<1f,"bass -6 dB gives a real gain below 1 ("+bs.bassGain()+")");
  ok(bs.bassSplitHz==120,"and the 120 Hz split is accepted as the other choice");
  ok(bits(n.withBass(0f,999).bassSplitHz,80f),"but an unknown split falls back to the current 80 Hz rather than being trusted");
  UserControls room=n.withRoomSize(2f);
  ok(bits(room.distanceScale(),2f),"room size 2.0 gives a distance scale of exactly 2.0");
  UserControls night=n.withNight(true,-18f);
  ok(bits(night.effectiveTargetDb(),-24f),"3.7 night mode pulls the target down to -24 dBFS (got "+night.effectiveTargetDb()+")");
  UserControls loudNight=n.withNight(true,-9f);
  ok(bits(loudNight.effectiveTargetDb(),-24f),"and night mode NEVER raises the target, even if a louder one was asked for");
  UserControls cap=n.withSafeStart(800,-6f);
  ok(cap.hasVolumeCap()&&cap.volumeCapLinear()<1f,"3.9 a -6 dBFS cap gives a real linear peak limit below 1 ("+cap.volumeCapLinear()+")");
  ok(cap.safeStartMs==800,"and the safe-start rise is stored as 800 ms");

  // ---- 4. every range is enforced, so no caller can escape what the tests cover -------------------------
  ok(bits(n.withBalanceDb(999f).balanceDb,UserControls.BALANCE_LIMIT_DB),"balance is clamped to +/-"+UserControls.BALANCE_LIMIT_DB+" dB (asked 999)");
  ok(bits(n.withBalanceDb(-999f).balanceDb,-UserControls.BALANCE_LIMIT_DB),"and the same clamp holds at the other end");
  ok(bits(n.withCentreVoiceDb(999f).centreVoiceDb,UserControls.CENTRE_LIMIT_DB),"centre voice level is clamped too");
  ok(bits(n.withBass(999f,80).bassDb,UserControls.BASS_LIMIT_DB),"bass level is clamped too");
  ok(bits(n.withRoomSize(99f).roomSize,UserControls.ROOM_MAX),"room size is clamped to "+UserControls.ROOM_MAX);
  ok(bits(n.withRoomSize(0f).roomSize,UserControls.ROOM_MIN),"and to "+UserControls.ROOM_MIN+" at the other end");
  ok(bits(n.withNight(false,5f).loudnessTargetDb,UserControls.TARGET_MAX_DB),"the loudness target can never be pushed above "+UserControls.TARGET_MAX_DB+" dBFS");
  ok(bits(n.withNight(false,-99f).loudnessTargetDb,UserControls.TARGET_MIN_DB),"nor below "+UserControls.TARGET_MIN_DB+" dBFS");
  ok(n.withStopFadeMs(999999).stopFadeMs==UserControls.MAX_FADE_MS,"a fade longer than "+UserControls.MAX_FADE_MS+" ms is clamped, so a stop can never appear to hang");
  ok(n.withClickFreeMs(-5).clickFreeMs==0,"a negative fade is clamped to 0");
  ok(bits(n.withSafeStart(0,99f).volumeCapDb,0f),"a volume cap above 0 dBFS is clamped to 0, meaning no cap - it can never be used to boost");

  // ---- 5. nonsense input becomes neutral, never a wild value --------------------------------------------
  ok(bits(n.withBalanceDb(Float.NaN).balanceDb,0f),"NaN balance becomes neutral, not NaN in the audio path");
  ok(bits(n.withRoomSize(Float.POSITIVE_INFINITY).roomSize,1f),"infinite room size becomes neutral, not infinity in the audio path");
  ok(bits(n.withBass(Float.NEGATIVE_INFINITY,80).bassDb,0f),"negative infinite bass becomes neutral");

  // ---- 6. storage round-trips, and damaged text is refused rather than half-believed ---------------------
  UserControls all=n.withClickFreeMs(30).withBalanceDb(-3f).withCentreVoiceDb(2f)
                  .withDialogueAllLayouts(true,4).withBass(1.5f,UserControls.SPLIT_120)
                  .withRoomSize(1.4f).withNight(true,-23f).withStopFadeMs(250).withSafeStart(600,-4f);
  String text=all.encode();
  UserControls back=UserControls.decode(text);
  ok(back.encode().equals(text),"every control survives encode -> decode unchanged ("+text+")");
  ok(back.clickFreeMs==30&&back.bassSplitHz==120&&back.nightMode&&back.dialogueObject==4,"and the individual fields really came back");
  ok(UserControls.decode(null).isNeutral(),"a missing setting decodes to neutral, not to a guess");
  ok(UserControls.decode("").isNeutral(),"an empty setting decodes to neutral");
  ok(UserControls.decode("nonsense").isNeutral(),"a damaged setting decodes to neutral rather than throwing");
  ok(UserControls.decode("UC1,1,2").isNeutral(),"a truncated setting decodes to neutral rather than half-believing it");
  ok(UserControls.decode("XX1,0,0,0,0,-1,0,80,1.0,0,-18.0,0,0,0.0").isNeutral(),"a setting from an unknown version decodes to neutral");

  // ---- 7. changing one control never disturbs another ----------------------------------------------------
  UserControls one=n.withBalanceDb(4f);
  ok(one.centreVoiceDb==0f&&one.bassDb==0f&&!one.nightMode,"setting balance leaves every other control untouched");
  ok(n.balanceDb==0f,"and the original object is unchanged - these are immutable, so nothing can drift by accident");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY UserControlsTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
