// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 3 of {@code agents/PLAN-BUILDS.md}: every new sound control the owner asked for, in one place, and
 * <b>every one of them neutral by default</b>.
 *
 * <p><b>The rule this class exists to make provable.</b> The plan's condition for shipping any Build 3 item is
 * that "with every new control at its default, the shipped sound is unchanged". Rather than trusting each item to
 * remember that, all of them are gathered here, all defaults are exactly neutral, and
 * {@code UserControlsTest} asserts it as a number. {@link #neutral()} is the only state the shipped fingerprints
 * are measured in.</p>
 *
 * <p><b>Why a separate file.</b> It changes nothing that already exists. {@code BinauralEnhanced},
 * {@code MasterDynamics}, {@code Scene} and both engine files are untouched by the mere existence of this class,
 * so the sound cannot move until the owner deliberately turns something on.</p>
 *
 * <p><b>What each control is, in the owner's terms:</b></p>
 * <ul>
 * <li>{@code clickFreeMs} (3.2, S1) — mute, solo, level and layout changes fade over this long instead of
 *     jumping. Default 0 = off, because a non-zero default WOULD change the shipped sound while a control is
 *     moving, and the plan's own rule forbids that. See {@code agents/SANCTIONED-CHANGES.md}.</li>
 * <li>{@code balanceDb} and {@code centreVoiceDb} (3.3, S3) — left/right balance and a separate level for the
 *     centre voice in 5.1 and 7.1. Default 0 dB, which is exactly the present behaviour.</li>
 * <li>{@code dialogueAllLayouts} and {@code dialogueObject} (3.4, S4) — dialogue clarity outside the cinema
 *     layouts, and aimed at one chosen voice object. Default off.</li>
 * <li>{@code bassDb} and {@code bassSplitHz} (3.5, S5) — bass bus level and the 80 / 120 Hz split. Default
 *     0 dB and 80 Hz, the current split.</li>
 * <li>{@code roomSize} (3.6, S6) — room size / speaker distance. Default 1.0, the present geometry.</li>
 * <li>{@code nightMode} and {@code loudnessTargetDb} (3.7, S10) — night setting and the loudness target.
 *     Default off and -18 dBFS, the current reference.</li>
 * <li>{@code stopFadeMs} (3.8, S11) — fade instead of a hard cut when the effect stops. Default 0 = off.</li>
 * <li>{@code safeStartMs} and {@code volumeCapDb} (3.9, F8) — rise quietly at start, and a maximum volume cap.
 *     Default 0 and no cap.</li>
 * </ul>
 *
 * <p>Every setter clamps to a stated range, so no caller can push a control outside what the tests cover, and
 * every value round-trips through {@link #encode()} / {@link #decode(String)} so a stored setting can never
 * silently become something else.</p>
 */
public final class UserControls {

 /** The bass split choices the owner asked for. 80 Hz is what the app does today. */
 public static final int SPLIT_80=80,SPLIT_120=120;

 // ---- ranges, stated once so the UI and the tests cannot disagree ----
 public static final float BALANCE_LIMIT_DB=12f;      // left/right balance, +/- dB
 public static final float CENTRE_LIMIT_DB=12f;       // centre voice level, +/- dB
 public static final float BASS_LIMIT_DB=12f;         // bass bus level, +/- dB
 public static final float ROOM_MIN=0.5f,ROOM_MAX=2f; // room size multiplier
 public static final float TARGET_MIN_DB=-30f,TARGET_MAX_DB=-6f; // loudness target
 public static final int MAX_FADE_MS=2000;            // fades longer than this would feel broken
 public static final float CAP_MIN_DB=-30f,CAP_MAX_DB=0f; // volume cap, 0 dBFS = no cap

 /** 3.2 S1: fade length for control changes. 0 = off (the shipped behaviour). */
 public final int clickFreeMs;
 /** 3.3 S3: left/right balance in dB. Positive = left louder. 0 = neutral. */
 public final float balanceDb;
 /** 3.3 S3: extra level for the centre voice in 5.1 / 7.1, in dB. 0 = neutral. */
 public final float centreVoiceDb;
 /** 3.4 S4: whether dialogue clarity is allowed outside the cinema layouts. */
 public final boolean dialogueAllLayouts;
 /** 3.4 S4: which voice object dialogue clarity is aimed at, or -1 for the current default (centre). */
 public final int dialogueObject;
 /** 3.5 S5: bass bus level in dB. 0 = neutral. */
 public final float bassDb;
 /** 3.5 S5: the bass split in Hz, 80 or 120. 80 is the current behaviour. */
 public final int bassSplitHz;
 /** 3.6 S6: room size / speaker distance multiplier. 1.0 = the present geometry. */
 public final float roomSize;
 /** 3.7 S10: night setting. Off = current behaviour. */
 public final boolean nightMode;
 /** 3.7 S10: the loudness target in dBFS. -18 is the current reference. */
 public final float loudnessTargetDb;
 /** 3.8 S11: fade length when the effect stops. 0 = the current hard cut. */
 public final int stopFadeMs;
 /** 3.9 F8: rise quietly over this long at start. 0 = the current instant start. */
 public final int safeStartMs;
 /** 3.9 F8: maximum volume cap in dBFS, or 0 for no cap. */
 public final float volumeCapDb;
 /** 5.7 S8: headphone crossfeed amount. 0 = off. */
 public final float crossfeed;
 /** 5.6 S7: delay on the surround and back speakers, in ms. 0 = off. */
 public final float surroundDelayMs;

 private UserControls(int clickFreeMs,float balanceDb,float centreVoiceDb,boolean dialogueAllLayouts,int dialogueObject,
                      float bassDb,int bassSplitHz,float roomSize,boolean nightMode,float loudnessTargetDb,
                      int stopFadeMs,int safeStartMs,float volumeCapDb,float crossfeed,float surroundDelayMs){
  this.clickFreeMs=clampMs(clickFreeMs);
  this.balanceDb=clamp(balanceDb,-BALANCE_LIMIT_DB,BALANCE_LIMIT_DB,0f);
  this.centreVoiceDb=clamp(centreVoiceDb,-CENTRE_LIMIT_DB,CENTRE_LIMIT_DB,0f);
  this.dialogueAllLayouts=dialogueAllLayouts;
  this.dialogueObject=dialogueObject;
  this.bassDb=clamp(bassDb,-BASS_LIMIT_DB,BASS_LIMIT_DB,0f);
  this.bassSplitHz=(bassSplitHz==SPLIT_120)?SPLIT_120:SPLIT_80;
  this.roomSize=clamp(roomSize,ROOM_MIN,ROOM_MAX,1f);
  this.nightMode=nightMode;
  this.loudnessTargetDb=clamp(loudnessTargetDb,TARGET_MIN_DB,TARGET_MAX_DB,-18f);
  this.stopFadeMs=clampMs(stopFadeMs);
  this.safeStartMs=clampMs(safeStartMs);
  this.volumeCapDb=clamp(volumeCapDb,CAP_MIN_DB,CAP_MAX_DB,0f);
  this.crossfeed=clamp(crossfeed,0f,Crossfeed.MAX_AMOUNT,0f);
  this.surroundDelayMs=clamp(surroundDelayMs,0f,SurroundDelay.MAX_MS,0f);
 }

 /** The shipped state: every new control neutral, every new behaviour off. This is what the fingerprints measure. */
 public static UserControls neutral(){
  return new UserControls(0,0f,0f,false,-1,0f,SPLIT_80,1f,false,-18f,0,0,0f,0f,0f);
 }

 private static float clamp(float v,float lo,float hi,float fallback){
  if(!Float.isFinite(v))return fallback;
  return v<lo?lo:(v>hi?hi:v);
 }
 private static int clampMs(int v){return v<0?0:(v>MAX_FADE_MS?MAX_FADE_MS:v);}

 /** True when nothing at all is turned on - the condition under which the shipped sound must be bit-identical. */
 public boolean isNeutral(){
  return clickFreeMs==0&&balanceDb==0f&&centreVoiceDb==0f&&!dialogueAllLayouts&&dialogueObject<0
      &&bassDb==0f&&bassSplitHz==SPLIT_80&&roomSize==1f&&!nightMode&&loudnessTargetDb==-18f
      &&stopFadeMs==0&&safeStartMs==0&&volumeCapDb==0f&&crossfeed==0f&&surroundDelayMs==0f;
 }

 /** A copy with one control changed. Each of these returns a new object; nothing is mutated in place. */
 public UserControls withClickFreeMs(int v){return new UserControls(v,balanceDb,centreVoiceDb,dialogueAllLayouts,dialogueObject,bassDb,bassSplitHz,roomSize,nightMode,loudnessTargetDb,stopFadeMs,safeStartMs,volumeCapDb,crossfeed,surroundDelayMs);}
 public UserControls withBalanceDb(float v){return new UserControls(clickFreeMs,v,centreVoiceDb,dialogueAllLayouts,dialogueObject,bassDb,bassSplitHz,roomSize,nightMode,loudnessTargetDb,stopFadeMs,safeStartMs,volumeCapDb,crossfeed,surroundDelayMs);}
 public UserControls withCentreVoiceDb(float v){return new UserControls(clickFreeMs,balanceDb,v,dialogueAllLayouts,dialogueObject,bassDb,bassSplitHz,roomSize,nightMode,loudnessTargetDb,stopFadeMs,safeStartMs,volumeCapDb,crossfeed,surroundDelayMs);}
 public UserControls withDialogueAllLayouts(boolean on,int object){return new UserControls(clickFreeMs,balanceDb,centreVoiceDb,on,object,bassDb,bassSplitHz,roomSize,nightMode,loudnessTargetDb,stopFadeMs,safeStartMs,volumeCapDb,crossfeed,surroundDelayMs);}
 public UserControls withBass(float db,int splitHz){return new UserControls(clickFreeMs,balanceDb,centreVoiceDb,dialogueAllLayouts,dialogueObject,db,splitHz,roomSize,nightMode,loudnessTargetDb,stopFadeMs,safeStartMs,volumeCapDb,crossfeed,surroundDelayMs);}
 public UserControls withRoomSize(float v){return new UserControls(clickFreeMs,balanceDb,centreVoiceDb,dialogueAllLayouts,dialogueObject,bassDb,bassSplitHz,v,nightMode,loudnessTargetDb,stopFadeMs,safeStartMs,volumeCapDb,crossfeed,surroundDelayMs);}
 public UserControls withNight(boolean on,float targetDb){return new UserControls(clickFreeMs,balanceDb,centreVoiceDb,dialogueAllLayouts,dialogueObject,bassDb,bassSplitHz,roomSize,on,targetDb,stopFadeMs,safeStartMs,volumeCapDb,crossfeed,surroundDelayMs);}
 public UserControls withStopFadeMs(int v){return new UserControls(clickFreeMs,balanceDb,centreVoiceDb,dialogueAllLayouts,dialogueObject,bassDb,bassSplitHz,roomSize,nightMode,loudnessTargetDb,v,safeStartMs,volumeCapDb,crossfeed,surroundDelayMs);}
 public UserControls withSafeStart(int ms,float capDb){return new UserControls(clickFreeMs,balanceDb,centreVoiceDb,dialogueAllLayouts,dialogueObject,bassDb,bassSplitHz,roomSize,nightMode,loudnessTargetDb,stopFadeMs,ms,capDb,crossfeed,surroundDelayMs);}
 public UserControls withCrossfeed(float v){return new UserControls(clickFreeMs,balanceDb,centreVoiceDb,dialogueAllLayouts,dialogueObject,bassDb,bassSplitHz,roomSize,nightMode,loudnessTargetDb,stopFadeMs,safeStartMs,volumeCapDb,v,surroundDelayMs);}
 public UserControls withSurroundDelayMs(float v){return new UserControls(clickFreeMs,balanceDb,centreVoiceDb,dialogueAllLayouts,dialogueObject,bassDb,bassSplitHz,roomSize,nightMode,loudnessTargetDb,stopFadeMs,safeStartMs,volumeCapDb,crossfeed,v);}

 // ---------------------------------------------------------------------------------- the gain arithmetic
 // These are the only places a control turns into a number, and each returns EXACTLY the neutral value when the
 // control is neutral, so a neutral control cannot alter a single sample. That is what the test proves.

 /** Left/right balance as a pair of linear gains. At balance 0 both are exactly 1.0. */
 public float[] balanceGains(){
  if(balanceDb==0f)return new float[]{1f,1f};
  float l=(float)Math.pow(10,balanceDb/20.0),r=(float)Math.pow(10,-balanceDb/20.0);
  // never boost: attenuate the other side instead, so balance cannot push the output into the limiter
  float max=Math.max(l,r);
  return new float[]{l/max,r/max};
 }

 /** The centre voice gain, linear. Exactly 1.0 when the control is neutral. */
 public float centreVoiceGain(){return centreVoiceDb==0f?1f:(float)Math.pow(10,centreVoiceDb/20.0);}

 /** The bass bus gain, linear. Exactly 1.0 when neutral. */
 public float bassGain(){return bassDb==0f?1f:(float)Math.pow(10,bassDb/20.0);}

 /** The effective loudness target in dBFS, after the night setting. Exactly -18 when both are neutral. */
 public float effectiveTargetDb(){
  if(!nightMode)return loudnessTargetDb;
  // night mode pulls the target down and the caller also gets a stronger limiter; it never raises it
  return Math.min(loudnessTargetDb,-24f);
 }

 /** The room size as a distance multiplier. Exactly 1.0 when neutral. */
 public float distanceScale(){return roomSize;}

 /** True when a volume cap is set. */
 public boolean hasVolumeCap(){return volumeCapDb<0f;}

 /** The volume cap as a linear peak limit. Exactly 1.0 (no limit) when no cap is set. */
 public float volumeCapLinear(){return volumeCapDb==0f?1f:(float)Math.pow(10,volumeCapDb/20.0);}

 // ---------------------------------------------------------------------------------- storage

 /** One line of text, so a room's controls survive a restart and a copy/paste backup. */
 public String encode(){
  return "UC1,"+clickFreeMs+","+balanceDb+","+centreVoiceDb+","+(dialogueAllLayouts?1:0)+","+dialogueObject
        +","+bassDb+","+bassSplitHz+","+roomSize+","+(nightMode?1:0)+","+loudnessTargetDb
        +","+stopFadeMs+","+safeStartMs+","+volumeCapDb+","+crossfeed+","+surroundDelayMs;
 }

 /** Reads what {@link #encode()} wrote. Anything unreadable or missing becomes the neutral value, never a guess. */
 public static UserControls decode(String value){
  UserControls n=neutral();
  if(value==null)return n;
  try{
   String[] a=value.split(",");
   if(a.length!=16||!"UC1".equals(a[0]))return n;
   return new UserControls(
    Integer.parseInt(a[1]),Float.parseFloat(a[2]),Float.parseFloat(a[3]),"1".equals(a[4]),Integer.parseInt(a[5]),
    Float.parseFloat(a[6]),Integer.parseInt(a[7]),Float.parseFloat(a[8]),"1".equals(a[9]),Float.parseFloat(a[10]),
    Integer.parseInt(a[11]),Integer.parseInt(a[12]),Float.parseFloat(a[13]),Float.parseFloat(a[14]),Float.parseFloat(a[15]));
  }catch(Throwable t){return n;}
 }
}
