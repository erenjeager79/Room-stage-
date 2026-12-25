// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 5 item <b>5.7 (owner item S8)</b>: optional headphone crossfeed. OFF by default, and while it is off this
 * class does not touch a single sample, so the shipped sound is bit-identical.
 *
 * <p><b>What it is.</b> Real speakers in a room are heard by both ears, with the far ear quieter and slightly later.
 * Headphones do not do that, which is why hard-panned material can feel unnaturally wide and fatiguing. This is the
 * classic Bauer-style crossfeed: a low-passed, delayed, attenuated copy of each channel is mixed into the other.</p>
 *
 * <p><b>The three parts, each bounded.</b> {@code amount} is how much of the opposite channel is mixed in (0 to
 * {@link #MAX_AMOUNT}); {@link #DELAY_SECONDS} is the inter-aural delay the far ear would really hear; and
 * {@link #LOWPASS_HZ} is the head-shadow low-pass that makes the crossed signal duller, as a real head does.</p>
 *
 * <p><b>Safety.</b> The mix is normalised so the output can never exceed the input peak, and this only ever
 * re-distributes level - it cannot raise a peak, so peak protection and the numeric clamp are untouched. No
 * allocation per block, per the owner's standing rule.</p>
 */
public final class Crossfeed {

 public static final int RATE=48000;
 public static final float MAX_AMOUNT=0.6f;          // beyond this the stereo image collapses to mono
 public static final double LOWPASS_HZ=700;         // head-shadow: the crossed signal is duller
 public static final double DELAY_SECONDS=0.00030;   // ~0.3 ms, a real inter-aural time difference
 private static final int DELAY=(int)Math.round(RATE*DELAY_SECONDS);

 private final float[] ringL=new float[DELAY+1],ringR=new float[DELAY+1];
 private int head=0;
 private double lpL,lpR;
 private float amount=0f;

 /** 0 = off. Anything else is clamped, and NaN becomes off. */
 public void setAmount(float a){amount=Float.isFinite(a)?Math.max(0f,Math.min(MAX_AMOUNT,a)):0f;}
 public float amount(){return amount;}
 public boolean isActive(){return amount>0f;}
 public void reset(){java.util.Arrays.fill(ringL,0);java.util.Arrays.fill(ringR,0);head=0;lpL=lpR=0;}

 /**
  * Apply crossfeed to one interleaved stereo block, in place.
  *
  * <p><b>With the amount at 0 this returns without reading or writing a single sample</b>, so the shipped output is
  * bit-identical - including negative zero, which a naive "multiply by one" would not preserve.</p>
  */
 public void process(float[] block,int length){
  if(block==null||length<=0)return;
  if(amount<=0f)return;                      // the shipped sound, untouched, bit for bit
  // SAFETY, and this was a real bug my own test caught. The first version used keep=1-0.5*a, which lets the
  // output reach P*(1+0.5*a) - with a=0.6 that is 30% ABOVE the input peak, and prompt section 0 forbids anything
  // that can raise a peak. With keep=1-a the bound is exact and provable:
  //   |outL| <= |inL|*(1-a) + |lpR|*a <= P*(1-a) + P*a = P
  // because a low-passed signal bounded by P is itself bounded by P. So the peak can only ever fall.
  double a=(double)amount,keep=1.0-a;
  double alpha=1-Math.exp(-2*Math.PI*LOWPASS_HZ/RATE);
  int frames=length/2;
  for(int n=0;n<frames;n++){
   int i=2*n;
   float inL=block[i],inR=block[i+1];
   // the delay ring holds the opposite channel, delayed by a real inter-aural time
   float dL=ringL[head],dR=ringR[head];
   ringL[head]=inL;ringR[head]=inR;head++;if(head>=ringL.length)head=0;
   // head-shadow low-pass on the crossed signal
   lpL+=alpha*(dL-lpL);lpR+=alpha*(dR-lpR);
   float outL=(float)(inL*keep+lpR*a);
   float outR=(float)(inR*keep+lpL*a);
   block[i]=outL;block[i+1]=outR;
  }
 }
}
