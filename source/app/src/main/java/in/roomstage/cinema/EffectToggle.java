// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * Build 3 item <b>3.10 (F7)</b> of {@code agents/PLAN-BUILDS.md}: one place that owns whether the effect is on.
 *
 * <p>The acceptance criterion for the quick-settings tile is not "a tile exists". It is that <b>the tile toggles
 * the same state as the in-app switch</b>, so they can never disagree. The way to guarantee that is to make both of
 * them read and write one value through one object, which is what this class is.</p>
 *
 * <p><b>Why this is a separate, plain class.</b> {@code android.service.quicksettings.TileService} cannot run on
 * a host JVM, so a test cannot prove anything about the tile itself. But the <i>rule</i> the tile must obey — that
 * it reads and writes the identical state, and that a toggle is exactly the inverse — can be proved here, without
 * a device. {@code EffectToggleTest} does that. The tile service is then a thin caller of these two methods and
 * contains no state of its own, and a guard asserts that it contains no {@code boolean} field.</p>
 *
 * <p><b>Threading.</b> The tile can be tapped while the activity is open, so the flag is {@code volatile} and
 * every transition goes through {@link #toggle()} or {@link #set(boolean)}. There is deliberately no "read, decide,
 * write" in any caller.</p>
 */
public final class EffectToggle {

 /** What the tile and the in-app switch both show. There is exactly one of these. */
 public static final String PREF_KEY="effectEnabled";

 private volatile boolean on;
 private Listener listener;

 /** Told whenever the state changes, so the tile label and the in-app switch update together. */
 public interface Listener{void effectChanged(boolean on);}

 public EffectToggle(boolean initial){this.on=initial;}

 public boolean isOn(){return on;}

 /**
  * The single way the state changes. Returns the new value so a caller can update its own display from the
  * answer rather than from what it assumed it set.
  */
 public synchronized boolean set(boolean value){
  boolean changed=(value!=on);
  on=value;
  if(changed&&listener!=null)listener.effectChanged(on);
  return on;
 }

 /** A tap, from the tile or from the in-app switch. Exactly the inverse of the current state, every time. */
 public synchronized boolean toggle(){return set(!on);}

 public synchronized void setListener(Listener l){listener=l;}

 /**
  * What a quick-settings tile should show. Kept here so the tile and the switch cannot word it differently,
  * and so a host test can assert the wording without Android.
  */
 public static String tileLabel(boolean on){return on?"RoomStage: on":"RoomStage: off";}

 /** The state string the tile reports to the system, in the words Android uses. */
 public static int tileState(boolean on){return on?STATE_ACTIVE:STATE_INACTIVE;}
 public static final int STATE_INACTIVE=2,STATE_ACTIVE=3;
}
