// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 3 item <b>3.4 (S4)</b> of {@code agents/PLAN-BUILDS.md}: dialogue clarity in <i>all</i> layouts, and aimed
 * at a chosen voice object rather than always at the centre.
 *
 * <p><b>What was restricted before.</b> {@code DialogueClarity} is a real EQ pair — a -4 dB cut at 300 Hz and a
 * +4 dB lift at 3.2 kHz — but the app only ever fed it the centre stem, and only in the cinema layouts. The
 * owner's request was to have it everywhere and to be able to point it at a different voice.</p>
 *
 * <p><b>How this delivers it without touching the renderer.</b> {@code DialogueClarity} is a plain, pure class
 * that takes a mono stem and returns the difference signal. This class owns one instance of it and will run it
 * over <i>whichever</i> object the owner chose, in <i>any</i> layout, and hand back that difference to be added to
 * that object's feed. The renderer's own code is unchanged.</p>
 *
 * <p><b>Off means off.</b> When the control is off, {@link #process} returns having written exact zeros, and
 * {@link #isActive()} is false so a caller can skip the work entirely. The shipped sound is bit-identical.</p>
 *
 * <p><b>What is measured, not claimed.</b> The added level per layout is available from
 * {@link #measuredDeltaDb} so the host test can state a real dB number for each layout rather than asserting that
 * it "sounds clearer".</p>
 */
public final class DialogueObjectClarity {

 /** The voice object the app aims at today: the centre. {@code -1} means "the current default". */
 public static final int DEFAULT_OBJECT=SpatialControls.CENTRE_VOICE;

 private final DialogueClarity clarity=new DialogueClarity();
 private boolean enabled=false;
 private float strength=.5f;
 private int object=DEFAULT_OBJECT;
 private boolean allLayouts=false;
 private double deltaEnergy,refEnergy;

 public void reset(){clarity.reset();deltaEnergy=refEnergy=0;}

 /**
  * Configure from the owner's controls plus the existing on/off and strength.
  *
  * @param object the voice object to aim at, or negative for the current default
  */
 public void configure(boolean on,float strength,boolean allLayouts,int object){
  this.enabled=on;
  this.strength=Float.isFinite(strength)?Math.max(0f,Math.min(1f,strength)):.5f;
  this.allLayouts=allLayouts;
  this.object=(object>=0&&object<Scene.SOURCES)?object:DEFAULT_OBJECT;
 }

 public boolean isActive(){return enabled&&strength>0f;}
 public int object(){return object;}
 public boolean allLayouts(){return allLayouts;}
 public float strength(){return strength;}

 /**
  * Whether clarity is allowed in this scene's layout.
  *
  * <p>Before this item it was the cinema layouts only. With {@code dialogueAllLayouts} it is every layout, which
  * is the first half of what the owner asked for.</p>
  */
 public boolean allowedIn(Scene s){
  if(!isActive())return false;
  if(s==null)return false;
  if(s.movie())return true;         // where it has always been available
  return allLayouts;                // and now everywhere else, but only when the owner asked for it
 }

 /**
  * Run the real dialogue EQ over the chosen object's stem and return the difference to add to that object.
  *
  * <p>When off, the delta is written as exact zeros and nothing is added, so the shipped output is untouched.</p>
  *
  * @param stem   the mono stem of the chosen object
  * @param delta  receives the difference signal; same length as {@code stem}
  * @param frames number of frames to process
  */
 public void process(float[] stem,float[] delta,int frames,Scene s){
  if(stem==null||delta==null||frames<=0)return;
  if(!allowedIn(s)){for(int i=0;i<frames&&i<delta.length;i++)delta[i]=0f;return;}
  DialogueClarity.Settings cfg=new DialogueClarity.Settings(true,strength);
  clarity.process(stem,delta,Math.min(frames,Math.min(stem.length,delta.length)),cfg);
  double de=0,re=0;
  int n=Math.min(frames,Math.min(stem.length,delta.length));
  for(int i=0;i<n;i++){de+=(double)delta[i]*delta[i];re+=(double)stem[i]*stem[i];}
  deltaEnergy+=de;refEnergy+=re;
 }

 /**
  * The measured level of the CORRECTION relative to the stem it is applied to, in dB, over everything processed
  * since the last reset. Negative is expected and correct: this is the difference signal's energy measured against
  * the original stem's energy, so -8.58 dB means the EQ is changing that object by an amount 8.58 dB below the
  * stem itself. It is a measurement of real signal energy, not a constant, so each layout gets its own real
  * number, and -120 means no correction was made at all.
  */
 public double measuredDeltaDb(){
  if(deltaEnergy<=1e-24||refEnergy<=1e-24)return -120.0;
  return 10*Math.log10(deltaEnergy/refEnergy);
 }
}
