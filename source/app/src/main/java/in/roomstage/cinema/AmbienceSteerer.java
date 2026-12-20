// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/** Stage-2 prototype: block-rate ambience/center confidence detector producing ONE
 * linked surround-steer gain g for the enhanced movie renderer. Pure Java; no Android
 * deps, no I/O, no allocation in process(), no lookahead, no audio buffering.
 *
 * This is NOT a source separator, speech detector or level controller. It reads the
 * high-band per-channel statistics of the stereo input (never a mono sum, so anti-phase
 * cannot vanish from detection), produces two bounded confidences, and maps them to a
 * gentle gain around the EXISTING surround feed:
 *   g_dB = clamp(+3.0 * ambience - 2.0 * center, -2.0, +3.0)
 * All constants are the Stage-1 declared values; changing them is a disclosed policy
 * change, not a silent tune. `forcedG` is a test/diagnostic hook (NaN = natural). */
public final class AmbienceSteerer {
 // Declared Stage-1 constants (fixed before implementation).
 public static final double ENERGY_TAU=.100, FEATURE_TAU=.300, ATTACK_SECONDS=.400, RELEASE_SECONDS=.800;
 /** Approved amendment (user decision 2026-12-01, B4 remediation): when the
  * confidence target is fully neutral (<=0.02) the return to g=1 uses this faster
  * constant so the published 1.2 s return deadline holds after correlation
  * transients. Attack and partial-change release are unchanged. */
 public static final double NEUTRAL_RELEASE_SECONDS=0.250;
 public static final double GAIN_TAU=.300, SLEW_DB_PER_S=6.0, SILENCE_REARM=.600;
 public static final double FLOOR_RMS=2e-4, HARD_PAN_RATIO=1e-4;
 public static final double D_AMBI_LO=.35, D_AMBI_SPAN=.30, RHO_AMBI_HI=.80, RHO_AMBI_SPAN=.25;
 public static final double D_CEN_HI=.45, D_CEN_SPAN=.30, RHO_CEN_LO=.70, RHO_CEN_SPAN=.25;
 public static final double UP_DB=3.0, DOWN_DB=2.0, MIN_DB=-2.0, MAX_DB=3.0;
 public static final float MIN_G=(float)Math.pow(10,MIN_DB/20), MAX_G=(float)Math.pow(10,MAX_DB/20);
 public static final int TRACKING=0,SILENT=1,UNRELIABLE=2;
 /** Test/diagnostic override: NaN = natural steering; otherwise g is forced to this
  * value (still clamped to bounds). Never set from production UI. */
 public volatile float forcedG=Float.NaN;
 public volatile float gain=1,ambienceConfidence=0,centerConfidence=0,rho=0,sideDominance=0;
 public volatile int state=SILENT;
 public volatile long blocks=0,silentBlocks=0;
 private double el,er,cc;                 // high-band per-channel power / cross EMAs
 private double rhoEma,dEma;              // feature EMAs
 private double amb,ctr;                  // confidence EMAs (attack/release)
 private double gDb=0;                    // smoothed gain in dB
 private boolean seeded=false;
 private long silentFrames=0;
 /** Release time constant for partial-confidence changes (published 800 ms). */
 public volatile double releaseSeconds=RELEASE_SECONDS;
 /** Fully-neutral-evidence release constant (approved 250 ms, see NEUTRAL_RELEASE_SECONDS). */
 public volatile double neutralReleaseSeconds=NEUTRAL_RELEASE_SECONDS;
 private static double rhoOf(double el,double er,double cc){if(el<=0||er<=0)return 0;
  double v=cc/Math.sqrt(el*er);if(!Double.isFinite(v))return 0;return Math.max(-1,Math.min(1,v));}
 private static double dOf(double el,double er,double cc){double em=(el+er+2*cc)/4,es=(el+er-2*cc)/4;
  return em+es>1e-30?Math.max(0,Math.min(1,es/(em+es))):0;}
 /** Full reset: called from Processor.reset() and whenever detection state must not
  * survive a stop/mode/scene discontinuity. */
 public void reset(){el=er=cc=rhoEma=dEma=amb=ctr=gDb=0;seeded=false;silentFrames=0;
  gain=1;ambienceConfidence=centerConfidence=rho=sideDominance=0;state=SILENT;blocks=silentBlocks=0;}
 /** Disable path: clear everything and pin g to unity. OFF must cost ~nothing. */
 public void clear(){reset();}
 /** One analysis block of high-band inputs (same samples the center stem derives
  * from). Returns the steering gain to apply to this block's surround contribution. */
 public float process(float[] hiL,float[] hiR,int n,int rate,boolean enabled){
  if(n<=0||hiL==null||hiR==null||hiL.length<n||hiR.length<n)return 1;
  if(!enabled){if(seeded||gDb!=0)clear();return 1;}
  double bl=0,br=0,bc=0;
  for(int i=0;i<n;i++){double l=hiL[i],r=hiR[i];if(!Double.isFinite(l))l=0;if(!Double.isFinite(r))r=0;bl+=l*l;br+=r*r;bc+=l*r;}
  bl/=n;br/=n;bc/=n;
  double alphaE=1-Math.exp(-n/(double)(rate*ENERGY_TAU));
  // Floor/silence judged on the CURRENT BLOCK power (the published declaration:
  // "high-band RMS below 2e-4 -> detector silent"), never on the lagging EMA.
  double blockRms=Math.sqrt(Math.max(0,(bl+br)/2));
  boolean audibleNow=blockRms>=FLOOR_RMS;
  if(!audibleNow){
   // Brief pause: hold features and confidences. Sustained silence: snap neutral
   // and mark for a fresh reseed on the next audible block (no stale state).
   silentFrames+=n;
   if(silentFrames>=(long)(rate*SILENCE_REARM)){amb=0;ctr=0;seeded=false;silentBlocks++;}
  }else{
   silentFrames=0;
   if(!seeded){el=bl;er=br;cc=bc;rhoEma=rhoOf(bl,br,bc);dEma=dOf(bl,br,bc);seeded=true;}
   else{el+=(bl-el)*alphaE;er+=(br-er)*alphaE;cc+=(bc-cc)*alphaE;
    rhoEma+= (rhoOf(el,er,cc)-rhoEma)*(1-Math.exp(-n/(double)(rate*FEATURE_TAU)));
    dEma+=(dOf(el,er,cc)-dEma)*(1-Math.exp(-n/(double)(rate*FEATURE_TAU)));}
  }
  // Reliability gates: activity floor (current block) and hard-pan guard.
  boolean reliable=audibleNow&&el>0&&er>0&&Math.min(el,er)>=HARD_PAN_RATIO*Math.max(el,er);
  double targetAmb=0,targetCtr=0;
  if(reliable){
   double satA=Math.max(0,Math.min(1,(dEma-D_AMBI_LO)/D_AMBI_SPAN));
   double satR=Math.max(0,Math.min(1,(RHO_AMBI_HI-Math.abs(rhoEma))/RHO_AMBI_SPAN));
   targetAmb=satA*satR;
   double satC=Math.max(0,Math.min(1,(D_CEN_HI-dEma)/D_CEN_SPAN));
   double satP=Math.max(0,Math.min(1,(rhoEma-RHO_CEN_LO)/RHO_CEN_SPAN));
   targetCtr=satC*satP;
  }else if(audibleNow){
   // unreliable while audible (e.g. hard-panned): return smoothly to neutral
   targetAmb=0;targetCtr=0;
  }else if(silentFrames<(long)(rate*SILENCE_REARM)){
   // brief pause holds current confidences (no release, no attack)
   targetAmb=amb;targetCtr=ctr;
  }
  double tauA=targetAmb>amb?ATTACK_SECONDS:(targetAmb<=.02?neutralReleaseSeconds:releaseSeconds);
  double tauC=targetCtr>ctr?ATTACK_SECONDS:(targetCtr<=.02?neutralReleaseSeconds:releaseSeconds);
  amb+=(targetAmb-amb)*(1-Math.exp(-n/(double)(rate*tauA)));
  ctr+=(targetCtr-ctr)*(1-Math.exp(-n/(double)(rate*tauC)));
  // Gain: bounded dB law -> one-pole smoothing + hard slew cap, per block.
  double targetDb=Math.max(MIN_DB,Math.min(MAX_DB,UP_DB*amb-DOWN_DB*ctr));
  double maxStep=SLEW_DB_PER_S*n/rate;
  double next=gDb+(targetDb-gDb)*(1-Math.exp(-n/(double)(rate*GAIN_TAU)));
  next=Math.max(gDb-maxStep,Math.min(gDb+maxStep,next));
  gDb=Math.max(MIN_DB,Math.min(MAX_DB,next));
  double g=Math.pow(10,gDb/20);
  float out=(float)Math.max(MIN_G,Math.min(MAX_G,g));
  float f=forcedG;
  if(Float.isFinite(f))out=Math.max(MIN_G,Math.min(MAX_G,f));
  gain=out;ambienceConfidence=(float)amb;centerConfidence=(float)ctr;
  rho=(float)rhoEma;sideDominance=(float)dEma;blocks++;
  state=silentFrames>0?SILENT:(reliable?TRACKING:UNRELIABLE);
  return out;
 }
 /** AMB2 settings codec (enabled + user surround offset in dB; default OFF).
  * 0.2.0 approved change: switching ambience ON applies a +1.0 dB default offset so the
  * toggle is audible at defaults (the steering law itself is unchanged). The offset is
  * added to the steering dB and the TOTAL stays clamped to the published −2…+3 dB band.
  * AMB1 (enabled only) migrates to the same ON default. Explicit gains are clamped. */
 public static final class Settings {
  public static final float ON_DEFAULT_GAIN_DB=1.0f;
  public final boolean enabled;public final float gainDb;
  public Settings(boolean on){this(on,on?ON_DEFAULT_GAIN_DB:0f);}
  public Settings(boolean on,float gain){enabled=on;
   gainDb=Float.isFinite(gain)?(float)Math.max(MIN_DB,Math.min(MAX_DB,gain)):0f;}
  private static final Settings DEFAULT=new Settings(false);
  public static Settings defaults(){return DEFAULT;}
  public String encode(){return "AMB2,"+(enabled?1:0)+","+gainDb;}
  public static Settings decode(String value){if(value==null)return defaults();
   try{String[] a=value.split(",");
    if(a.length==2&&a[0].equals("AMB1")&&(a[1].equals("0")||a[1].equals("1")))
     return new Settings(a[1].equals("1"));
    if(a.length==3&&a[0].equals("AMB2")&&(a[1].equals("0")||a[1].equals("1")))
     return new Settings(a[1].equals("1"),Float.parseFloat(a[2]));
    return defaults();}catch(Exception e){return defaults();}}
 }
}
