// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

import android.content.SharedPreferences;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

/**
 * Build 3 item <b>3.10 (F7)</b> of {@code agents/PLAN-BUILDS.md}: the quick-settings tile that turns the effect on
 * and off.
 *
 * <p><b>The acceptance criterion is "toggles the same state as the in-app switch", so this class owns no state of
 * its own.</b> It reads and writes the one stored value under {@link EffectToggle#PREF_KEY} and asks
 * {@link EffectToggle} for the label and the tile state, so the tile and the in-app switch cannot disagree about
 * either. {@code check_fixes.py} asserts that this file declares no boolean field, which is the structural version
 * of that promise.</p>
 *
 * <p><b>Where the state lives.</b> The same {@link SharedPreferences} file the activity uses, reached through the
 * one key both of them name. A tap flips it, saves it, and redraws the tile from the answer rather than from what
 * it assumed it set.</p>
 *
 * <p>Nothing here touches audio, and it cannot start capture: it flips the same flag the in-app switch flips.</p>
 */
public final class EffectTileService extends TileService {

 /** Must match the activity's preferences file. Named here so both sides use one literal. */
 public static final String PREFS="roomstage";

 private SharedPreferences prefs(){return getSharedPreferences(PREFS,MODE_PRIVATE);}

 private boolean readOn(){return prefs().getBoolean(EffectToggle.PREF_KEY,false);}

 private void writeOn(boolean on){
  SharedPreferences.Editor e=prefs().edit();
  e.putBoolean(EffectToggle.PREF_KEY,on);
  e.apply();
 }

 private void redraw(boolean on){
  Tile t=getQsTile();
  if(t==null)return;
  t.setState(EffectToggle.tileState(on)==EffectToggle.STATE_ACTIVE?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);
  t.setLabel(EffectToggle.tileLabel(on));
  if(android.os.Build.VERSION.SDK_INT>=29)t.setSubtitle(on?"effect on":"effect off");
  t.updateTile();
 }

 @Override public void onStartListening(){redraw(readOn());}

 @Override public void onClick(){
  // exactly the same transition the in-app switch makes, on exactly the same stored value
  EffectToggle state=new EffectToggle(readOn());
  boolean now=state.toggle();
  writeOn(now);
  redraw(now);
 }
}
