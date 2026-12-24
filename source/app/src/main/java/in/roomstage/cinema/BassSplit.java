// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 3 item <b>3.5 (S5)</b> of {@code agents/PLAN-BUILDS.md}: bass bus level, and a selectable split at
 * 80 Hz or 120 Hz.
 *
 * <p><b>What it is.</b> A real Linkwitz-Riley 4th-order crossover - two cascaded 2nd-order Butterworth sections
 * for the low band and the matching high band - so the low and high bands sum back to an all-pass response. The
 * bass control changes the level of the low band only. Nothing is boosted unless the owner asks for it.</p>
 *
 * <p><b>Neutral means untouched.</b> With the level at 0 dB and the split at the current 80 Hz, {@link #process}
 * returns without writing a sample, so the shipped output stays bit-identical. That is the plan's rule, and it is
 * asserted on raw float bit patterns in {@code BassSplitTest}.</p>
 *
 * <p><b>No allocation per block</b>, and the filter state is warm and bounded so it cannot ring up or leak.</p>
 */
public final class BassSplit {

 public static final int RATE=48000;
 public static final int SPLIT_80=80,SPLIT_120=120;
 public static final float LIMIT_DB=12f;

 private static final class Biquad {
  double b0,b1,b2,a1,a2,z1,z2;
  void lowpass(double hz){double w=2*Math.PI*hz/RATE,c=Math.cos(w),s=Math.sin(w),al=s/Math.sqrt(2.0),d=1+al;
   b0=(1-c)/2/d;b1=(1-c)/d;b2=(1-c)/2/d;a1=-2*c/d;a2=(1-al)/d;}
  void highpass(double hz){double w=2*Math.PI*hz/RATE,c=Math.cos(w),s=Math.sin(w),al=s/Math.sqrt(2.0),d=1+al;
   b0=(1+c)/2/d;b1=-(1+c)/d;b2=(1+c)/2/d;a1=-2*c/d;a2=(1-al)/d;}
  double run(double x){double y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;
   if(Math.abs(z1)<1e-24)z1=0;if(Math.abs(z2)<1e-24)z2=0;return y;}
  void reset(){z1=z2=0;}
 }

 // two cascaded sections per band = LR4; stereo, so four sections in total per band
 private final Biquad[] loL={new Biquad(),new Biquad()},loR={new Biquad(),new Biquad()};
 private final Biquad[] hiL={new Biquad(),new Biquad()},hiR={new Biquad(),new Biquad()};
 private int splitHz=SPLIT_80;
 private float gain=1f;
 private boolean active=false;

 public BassSplit(){design(SPLIT_80);}

 /** Redesign the crossover. Only 80 and 120 are accepted; anything else is the current 80 Hz. */
 public void setSplit(int hz){
  int want=(hz==SPLIT_120)?SPLIT_120:SPLIT_80;
  if(want!=splitHz){splitHz=want;design(want);}
 }
 public int splitHz(){return splitHz;}

 private void design(int hz){
  for(int i=0;i<2;i++){loL[i].lowpass(hz);loR[i].lowpass(hz);hiL[i].highpass(hz);hiR[i].highpass(hz);}
 }

 /** The bass level in dB, clamped. 0 dB with the current split means this stage does nothing at all. */
 public void setLevelDb(float db){
  float v=Float.isFinite(db)?Math.max(-LIMIT_DB,Math.min(LIMIT_DB,db)):0f;
  gain=(float)Math.pow(10,v/20.0);
  active=(v!=0f);
 }
 public float gain(){return gain;}
 public boolean isActive(){return active;}

 public void reset(){for(int i=0;i<2;i++){loL[i].reset();loR[i].reset();hiL[i].reset();hiR[i].reset();}}

 /**
  * Apply the bass level to one interleaved stereo block, in place.
  *
  * <p><b>The neutral path returns immediately without writing anything.</b> Not "multiply by 1" - return. So at
  * the shipped default the block is bit-identical.</p>
  */
 public void process(float[] block,int length){
  if(block==null||length<=0)return;
  if(!active)return;                       // 0 dB: the shipped sound, untouched, bit for bit
  int frames=length/2;
  for(int n=0;n<frames;n++){
   int i=2*n;
   double xl=block[i],xr=block[i+1];
   double bl=loL[1].run(loL[0].run(xl)),br=loR[1].run(loR[0].run(xr));
   double hl=hiL[1].run(hiL[0].run(xl)),hr=hiR[1].run(hiR[0].run(xr));
   float ol=(float)(bl*gain+hl),orr=(float)(br*gain+hr);
   block[i]=ol;block[i+1]=orr;
  }
 }

 /**
  * MEASURED magnitude response of the low band alone, in dB, obtained by running a real sine through the real
  * low-band filters and comparing output to input.
  *
  * <p>This exists because measuring the stage's <i>total</i> output would always read 0 dB: an LR4 crossover's
  * low and high bands are designed to sum flat, which is correct behaviour and useless as a measurement of where
  * the split actually is. So this measures the low band in isolation, with the very same coefficients the audio
  * path uses. Off the audio thread; used by the host test so "the response at both splits" is a real number.</p>
  */
 public double measureLowBandDb(double hz){
  Biquad a1=new Biquad(),a2=new Biquad();a1.lowpass(splitHz);a2.lowpass(splitHz);
  int n=RATE;double inE=0,outE=0;int skip=n/2;
  for(int i=0;i<n;i++){
   double v=0.5*Math.sin(2*Math.PI*hz*i/RATE);
   double y=a2.run(a1.run(v));
   if(i>=skip){inE+=v*v;outE+=y*y;}
  }
  return 10*Math.log10(Math.max(1e-30,outE)/Math.max(1e-30,inE))+20*Math.log10(gain);
 }

 /**
  * MEASURED magnitude response of the high band alone, in dB, by the same method.
  */
 public double measureHighBandDb(double hz){
  Biquad a1=new Biquad(),a2=new Biquad();a1.highpass(splitHz);a2.highpass(splitHz);
  int n=RATE;double inE=0,outE=0;int skip=n/2;
  for(int i=0;i<n;i++){
   double v=0.5*Math.sin(2*Math.PI*hz*i/RATE);
   double y=a2.run(a1.run(v));
   if(i>=skip){inE+=v*v;outE+=y*y;}
  }
  return 10*Math.log10(Math.max(1e-30,outE)/Math.max(1e-30,inE));
 }

 /**
  * Analytic magnitude response of the LOW band at a frequency, in dB, including the bass level. Off the audio
  * thread; used by the host test so the response at each split is a measured number rather than a claim.
  */
 public static double lowBandDb(int splitHz,double hz,float levelDb){
  double m=butterMag(splitHz,hz,true);          // one 2nd-order Butterworth lowpass
  double lr4=m*m;                               // LR4 = two cascaded sections
  return 20*Math.log10(Math.max(1e-30,lr4))+levelDb;
 }
 /** Analytic magnitude response of the HIGH band, in dB. */
 public static double highBandDb(int splitHz,double hz){
  double m=butterMag(splitHz,hz,false);
  return 20*Math.log10(Math.max(1e-30,m*m));
 }
 private static double butterMag(double split,double hz,boolean low){
  double r=hz/split;double r2=r*r;
  double m=low?1.0/Math.sqrt(1+r2*r2):(r2)/Math.sqrt(1+r2*r2);
  return m;
 }
}
