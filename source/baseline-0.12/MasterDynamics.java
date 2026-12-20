// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/** 0.12 continuous actual-output master: full-authority feedback plus fast onset guard; peak protection retained. No Android dependencies, I/O, lookahead or audio-loop allocation.
 * Normalized float is the app's internal representation of captured PCM16. A PCM16 adapter
 * is provided for deterministic mono/stereo format tests and reuse, not used to requantize
 * the app's float AudioTrack path. This is NOT an imported/bit-identical Opura processor. */
public final class MasterDynamics {
 public static final float TARGET_RMS=(float)Math.pow(10,-18.0/20),MIN_GAIN=.178f,MAX_GAIN=2f,SILENCE=.0005f;
 public static final float KNEE=.95f,CEILING=.944f,HEADROOM=.90f;
 public static final double RMS_SECONDS=2.0,GLIDE_SECONDS=.6,RELEASE_SECONDS=.08;
 // Input-only telemetry. Actual output, not this detector, controls full-strength gain.
 public static final double MEASURE_SECONDS=.010,GAIN_ATTACK=.003,GAIN_RECOVERY=.010,SILENCE_REARM=.60,SILENCE_RETURN=.15;
 public static final double OUTPUT_WINDOW=.20,CONTROL_WINDOW=.010,FEEDBACK_SECONDS=.025,FEEDBACK_DEADBAND=.05,FEEDBACK_RATE_DB=240.0;
 public static final int STEP=32,PCM16=2,NOT_SET=-1;
 public static final int TRACKING=0,BOOST_LIMIT=1,CUT_LIMIT=2,PEAK_LIMITED=3,SILENT=4,PARTIAL_STRENGTH=5,DISABLED=6;
 public static final class Settings {
  public final boolean protection,leveler;public final float strength;
  public Settings(boolean p,boolean l,float s){protection=p;leveler=l;strength=Float.isFinite(s)?Math.max(0,Math.min(1,s)):1;}
  private static final Settings DEFAULT=new Settings(true,true,1);
  public static Settings defaults(){return DEFAULT;}
  public String encode(){return "DYN1,"+(protection?1:0)+","+(leveler?1:0)+","+strength;}
  public static Settings decode(String value){if(value==null)return defaults();try{String[] a=value.split(",");if(a.length!=4||!a[0].equals("DYN1")||!(a[1].equals("0")||a[1].equals("1"))||!(a[2].equals("0")||a[2].equals("1")))return defaults();return new Settings(a[1].equals("1"),a[2].equals("1"),Float.parseFloat(a[3]));}catch(Exception e){return defaults();}}
 }
 private final int sampleRate,channels,glideFrames;private final double releaseAlpha;
 private Settings settings;private double rmsPower,measurementPower;private boolean rmsReady;private long silentFrames;
 private double gain=1,autoGain=1,limiter=1,kneeMix;private int offFrames,protectionOffFrames;
 private double outputPower,controlOutputPower,feedbackDb;private boolean outputReady,controlReady;
 private boolean wasLeveler,wasProtection;private final float[] pcmScratch;
 public volatile float levelerGain=1,autoPreampDb=0,limiterReductionDb=0,detectorDb=-120,chainGain=1;
 // Legacy feedbackTrimDb telemetry key now carries the FULL correction state, not a residual trim.
 public volatile float outputRmsDb=-120,targetRmsDb=-18,targetErrorDb=0,feedbackTrimDb=0;
 public volatile int targetState=SILENT;
 public volatile long limitedSamples=0,processedFrames=0;
 public MasterDynamics(int rate,int count,Settings initial){
  if(rate<8000||rate>192000||count<1||count>2)throw new IllegalArgumentException("Dynamics requires mono/stereo PCM at 8..192 kHz");
  sampleRate=rate;channels=count;glideFrames=Math.max(1,(int)Math.round(rate*GLIDE_SECONDS));releaseAlpha=1-Math.exp(-1/(rate*RELEASE_SECONDS));
  settings=initial==null?Settings.defaults():initial;wasLeveler=settings.leveler&&settings.strength>0;wasProtection=settings.protection;kneeMix=settings.protection?1:0;
  pcmScratch=new float[STEP*count];
 }
 public void reset(){rmsPower=measurementPower=0;rmsReady=false;silentFrames=0;outputPower=controlOutputPower=feedbackDb=0;outputReady=controlReady=false;outputRmsDb=-120;targetRmsDb=-18;targetErrorDb=feedbackTrimDb=0;targetState=SILENT;gain=autoGain=limiter=1;offFrames=protectionOffFrames=0;wasLeveler=settings.leveler&&settings.strength>0;wasProtection=settings.protection;kneeMix=settings.protection?1:0;levelerGain=1;autoPreampDb=limiterReductionDb=0;detectorDb=-120;limitedSamples=processedFrames=0;}
 /** No format conversion/reinterpretation on unsupported input. Mirrors NOT_SET semantics. */
 public static int pcm16Format(int rate,int count,int encoding){return rate>=8000&&rate<=192000&&(count==1||count==2)&&encoding==PCM16?PCM16:NOT_SET;}
 /** In-place canonical master float processing. Frames must be complete mono/stereo frames. */
 public void process(float[] data,int offset,int frames,float estimatedChainGain,Settings requested){
  if(offset<0||frames<0||(long)offset+(long)frames*channels>data.length)throw new IllegalArgumentException("Invalid dynamics block");
  settings=requested==null?settings:requested;Settings s=settings;
  boolean leveling=s.leveler&&s.strength>0;
  if(wasLeveler&&!leveling)offFrames=glideFrames;if(leveling)offFrames=0;wasLeveler=leveling;
  if(wasProtection&&!s.protection)protectionOffFrames=glideFrames;if(s.protection)protectionOffFrames=0;wasProtection=s.protection;
  chainGain=Float.isFinite(estimatedChainGain)?Math.max(0,estimatedChainGain):Float.MAX_VALUE;
  float preTarget=s.protection?Math.min(1,HEADROOM/Math.max(HEADROOM,chainGain)):1;
  // Initial start can use the prepared headroom immediately: there is no preceding audio
  // to click against. Later changes ramp; the final sample limiter catches transients.
  if(processedFrames==0&&s.protection)autoGain=preTarget;
  double worstLimiter=1;
  for(int base=0;base<frames;base+=STEP){
   int n=Math.min(STEP,frames-base),at=offset+base*channels;double power=0;
   for(int j=0;j<n*channels;j++){float v=finite(data[at+j]);data[at+j]=v;power+=(double)v*v;}
   double outputEnergy=0,stepWorstLimiter=1;
   power/=n*channels;boolean audible=power>=(double)SILENCE*SILENCE;
   if(audible){
    silentFrames=0;
    if(!rmsReady){rmsPower=measurementPower=power;rmsReady=true;}
    else {rmsPower+=(power-rmsPower)*(1-Math.exp(-n/(sampleRate*RMS_SECONDS)));
     measurementPower+=(power-measurementPower)*(1-Math.exp(-n/(sampleRate*MEASURE_SECONDS)));
    }
   }else {
    silentFrames=Math.min((long)(sampleRate*60),silentFrames+n);
    // A brief speech pause holds. A sustained pause invalidates the old estimate;
    // the next audible substep seeds a fresh detector, not old quiet-passage gain.
    if(silentFrames>=(long)(sampleRate*SILENCE_REARM)){rmsReady=false;rmsPower=measurementPower=0;feedbackDb=0;controlOutputPower=0;controlReady=false;}
   }
   double desired=gain,endGain=gain,unclampedGain=gain;
   boolean fullTarget=leveling&&s.strength>=.999f;
   if(!fullTarget)feedbackDb=0;
   if(leveling&&audible&&rmsReady){
    // Full strength: the entire correction state is driven by actual output.
    // Input measurement is only a downward onset guard, never a slow recovery gate.
    double nominal=TARGET_RMS/Math.max(1e-12,Math.sqrt(measurementPower)*autoGain);
    if(fullTarget){
     double guardDb=20*Math.log10(Math.max(1e-12,nominal));
     // Only large upward source onsets invoke this one-sided anticipation.
     if(guardDb<feedbackDb-3)feedbackDb=Math.max(20*Math.log10(MIN_GAIN),guardDb);
     unclampedGain=Math.pow(10,feedbackDb/20);
    }else unclampedGain=nominal;
    double correction=Math.max(MIN_GAIN,Math.min(MAX_GAIN,unclampedGain));
    desired=1+s.strength*(correction-1);
    double errorDb=20*Math.log10(Math.max(1e-12,desired/gain));
    double seconds=errorDb<0?GAIN_ATTACK:GAIN_RECOVERY;
    endGain=gain*Math.pow(10,errorDb*(1-Math.exp(-n/(sampleRate*seconds)))/20);
   }else if(leveling&&!rmsReady&&gain>1){
    // Never raise gain during silence. Remove only retained positive boost;
    // previously attenuated gain stays put until new audible evidence arrives.
    endGain=1+(gain-1)*Math.exp(-n/(sampleRate*SILENCE_RETURN));if(endGain-1<1e-6)endGain=1;
   }
   double gainStep=leveling?(endGain-gain)/n:0;
   double autoEnd=autoGain+(preTarget-autoGain)*Math.min(1,n/(float)glideFrames),autoStep=(autoEnd-autoGain)/n;
   for(int j=0;j<n;j++){
    if(leveling)gain+=gainStep;else if(offFrames>0){gain+=(1-gain)/offFrames;if(--offFrames==0)gain=1;}else gain=1;
    if(s.protection){autoGain+=autoStep;kneeMix+=(1-kneeMix)/Math.max(1,glideFrames);}
    else if(protectionOffFrames>0){autoGain+=(1-autoGain)/protectionOffFrames;kneeMix+=(0-kneeMix)/protectionOffFrames;if(--protectionOffFrames==0){autoGain=1;kneeMix=0;}}
    else {autoGain=1;kneeMix=0;}
    int ix=at+j*channels;float l=(float)(data[ix]*gain*autoGain),r=channels==2?(float)(data[ix+1]*gain*autoGain):l;
    float peak=Math.max(Math.abs(l),Math.abs(r));
    if(peak>KNEE&&kneeMix>0){float shaped=KNEE+(1-KNEE)*(float)Math.tanh((peak-KNEE)/(1-KNEE));float kg=(float)(1+kneeMix*(shaped/peak-1));l*=kg;r*=kg;peak=Math.max(Math.abs(l),Math.abs(r));}
    // Protection OFF disables the .944 limiter and preamp/knee after the glide.
    // A permanent full-scale numerical guard remains: no NaN, wraparound or >1 output.
    float ceiling=s.protection?CEILING:1,needed=peak>ceiling?ceiling/peak:1;
    limiter=needed<limiter?needed:limiter+(needed-limiter)*releaseAlpha;
    limiter=Math.min(limiter,needed);if(!s.protection&&needed==1&&1-limiter<1e-7f)limiter=1;
    l*=limiter;r*=limiter;
    data[ix]=Math.max(-ceiling,Math.min(ceiling,l));if(channels==2)data[ix+1]=Math.max(-ceiling,Math.min(ceiling,r));
    if(needed<.999999f)limitedSamples++;worstLimiter=Math.min(worstLimiter,limiter);processedFrames++;
    // Read the ACTUAL floats after applied gain, knee, final limiter and clamp.
    // Not an estimate from input level, and not an acoustical/DAC measurement.
    double ol=data[ix],orr=channels==2?data[ix+1]:ol;
    outputEnergy+=(ol*ol+(channels==2?orr*orr:0))/channels;stepWorstLimiter=Math.min(stepWorstLimiter,limiter);
   }
   double measuredOutputPower=outputEnergy/n;
   if(!outputReady&&audible){outputPower=measuredOutputPower;outputReady=true;}
   else if(outputReady){
    outputPower+=(measuredOutputPower-outputPower)*(1-Math.exp(-n/(sampleRate*OUTPUT_WINDOW)));
   }
   if(!controlReady&&audible){controlOutputPower=measuredOutputPower;controlReady=true;}
   else if(controlReady)controlOutputPower+=(measuredOutputPower-controlOutputPower)*(1-Math.exp(-n/(sampleRate*CONTROL_WINDOW)));
   if(outputPower<1e-12)outputPower=0;
   double error=20*Math.log10(TARGET_RMS/Math.sqrt(Math.max(1e-24,outputPower)));
   double controlError=20*Math.log10(TARGET_RMS/Math.sqrt(Math.max(1e-24,controlOutputPower)));
   // No SETTLING hold, no residual +/-3dB restriction and no slow recovery timer.
   // Clamp the correction state itself: no hidden integrator can wind past gain caps.
   if(fullTarget&&audible&&rmsReady&&outputReady){
    boolean peakBlocked=stepWorstLimiter<.989f&&controlError>0;
    if(Math.abs(controlError)>FEEDBACK_DEADBAND&&!peakBlocked){
     double maxStep=FEEDBACK_RATE_DB*n/sampleRate;
     double delta=Math.max(-maxStep,Math.min(maxStep,controlError*n/(sampleRate*FEEDBACK_SECONDS)));
     feedbackDb=Math.max(20*Math.log10(MIN_GAIN),Math.min(20*Math.log10(MAX_GAIN),feedbackDb+delta));
    }
   }
   outputRmsDb=outputPower>0?(float)(10*Math.log10(outputPower)):-120;
   targetErrorDb=outputReady?(float)error:0;feedbackTrimDb=(float)feedbackDb;
   targetState=!leveling?DISABLED:!audible?SILENT:!fullTarget?PARTIAL_STRENGTH:stepWorstLimiter<.989f?PEAK_LIMITED:feedbackDb>=20*Math.log10(MAX_GAIN)-.01&&error>.5?BOOST_LIMIT:feedbackDb<=20*Math.log10(MIN_GAIN)+.01&&error<-.5?CUT_LIMIT:TRACKING;
  }
  levelerGain=(float)gain;autoPreampDb=(float)(20*Math.log10(Math.max(1e-12,autoGain)));limiterReductionDb=(float)(-20*Math.log10(Math.max(1e-12,worstLimiter)));
  detectorDb=rmsReady?(float)(10*Math.log10(Math.max(1e-12,rmsPower))):-120;
 }
 /** PCM16 mono/stereo utility; unsupported format is byte-for-byte pass-through.
  * The app itself calls process(float[]) after its spatial renderer, avoiding quantization. */
 public int processPcm16(short[] input,int inOffset,short[] output,int outOffset,int frames,int rate,int count,int encoding,float estimate,Settings requested){
  long required=(long)frames*count;
  if(frames<0||count<1||required>Integer.MAX_VALUE||inOffset<0||outOffset<0||(long)inOffset+required>input.length||(long)outOffset+required>output.length)throw new IllegalArgumentException("Invalid PCM16 block");
  int length=(int)required;
  if(pcm16Format(rate,count,encoding)==NOT_SET||count!=channels||rate!=sampleRate){System.arraycopy(input,inOffset,output,outOffset,length);return NOT_SET;}
  for(int base=0;base<frames;base+=STEP){int n=Math.min(STEP,frames-base);for(int j=0;j<n*channels;j++)pcmScratch[j]=input[inOffset+base*channels+j]/32768f;
   process(pcmScratch,0,n,estimate,requested);for(int j=0;j<n*channels;j++)output[outOffset+base*channels+j]=(short)Math.max(-32768,Math.min(32767,Math.round(pcmScratch[j]*32768)));}
  return PCM16;
 }
 private static float finite(float v){return Float.isFinite(v)?Math.max(-64,Math.min(64,v)):0;}
}
