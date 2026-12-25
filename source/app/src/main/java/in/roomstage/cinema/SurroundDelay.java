// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 5 item <b>5.6 (owner item S7)</b>: a small optional delay on the surround and back speakers. OFF by default.
 *
 * <p><b>Why a delay at all.</b> In a real cinema the surrounds are further from you than the screen speakers, so
 * their sound arrives later. Adding a few milliseconds can make the rear field feel genuinely behind you. Too much,
 * though, blurs the image and smears transients - which is exactly why the owner's own note said "off by default,
 * must be measured, too much blurs".</p>
 *
 * <p><b>How it is applied, and why that is the honest way.</b> Per-object identity is destroyed when
 * {@code BinauralEnhanced.Bank} sums every source into one combined HRIR, so a delay cannot be applied to "the
 * surrounds" after rendering. It is instead applied where the objects still exist: as a sample-accurate delay baked
 * into the HRIR taps of the surround and back sources (6 and 7) while the bank is being prepared. Delaying an HRIR
 * by N samples is exact, not an approximation.</p>
 *
 * <p><b>Neutral means untouched.</b> At 0 ms {@link #samples} is 0 and the prepare path takes the original
 * branch, so the bank and the shipped sound are bit-identical.</p>
 */
public final class SurroundDelay {

 public static final int RATE=48000;
 /** Beyond this the rear field audibly smears, so it is refused rather than allowed. */
 public static final float MAX_MS=25f;
 /** The two sources this applies to: Rear/Back Left and Rear/Back Right. */
 public static final int FIRST_SURROUND=6,LAST_SURROUND=7;

 private SurroundDelay(){}

 /** Is this source one of the surround/back pair the control affects? */
 public static boolean affects(int source){return source>=FIRST_SURROUND&&source<=LAST_SURROUND;}

 /**
  * The delay in whole samples for a setting in milliseconds. 0 ms gives exactly 0 samples, so the neutral path is
  * not "a delay of zero" but no delay at all. Clamped, and NaN refused.
  */
 public static int samples(float ms){
  if(!Float.isFinite(ms)||ms<=0f)return 0;
  float clamped=Math.min(ms,MAX_MS);
  return Math.round(clamped*RATE/1000f);
 }

 /** The largest delay that can be applied, in samples, so a caller can size a buffer once. */
 public static int maxSamples(){return Math.round(MAX_MS*RATE/1000f);}
}
