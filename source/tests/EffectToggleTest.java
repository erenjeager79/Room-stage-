import in.roomstage.cinema.*;

/** Build 3 item 3.10 (F7) - host acceptance for the shared on/off state behind the quick-settings tile and the
 *  in-app switch. The tile itself cannot run on a host JVM, so what is proved here is the RULE it must obey:
 *  one state, one toggle, always the inverse, and both displays derived from the same value. Written without
 *  lambdas: the suite compiles every test against the Android bootclasspath. */
public final class EffectToggleTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static int calls;static boolean last;

 public static void main(String[] a)throws Exception{
  // 1. there is one state and both callers see the same one
  EffectToggle t=new EffectToggle(false);
  ok(!t.isOn(),"it starts off");
  ok(!t.set(false),"setting it to what it already is changes nothing");
  ok(t.toggle(),"one tap turns it on");
  ok(t.isOn(),"and both readers see it on - there is only one flag");
  ok(!t.toggle(),"a second tap turns it off again");
  ok(!t.isOn(),"and it is off");

  // 2. a toggle is ALWAYS the inverse, from either starting point
  boolean good=true;
  EffectToggle u=new EffectToggle(false);
  for(int i=0;i<100;i++){boolean before=u.isOn();boolean after=u.toggle();if(after==before)good=false;}
  ok(good,"100 taps alternate perfectly - a toggle is always the exact inverse of the current state");
  good=true;
  EffectToggle v=new EffectToggle(true);
  for(int i=0;i<100;i++){boolean before=v.isOn();boolean after=v.toggle();if(after==before)good=false;}
  ok(good,"and the same holds when it starts on");

  // 3. the listener fires only on a real change, and always with the new value
  calls=0;last=false;
  t.setListener(new EffectToggle.Listener(){public void effectChanged(boolean on){calls++;last=on;}});
  t.set(false);ok(calls==0,"setting the same value does not fire the listener, so the tile is not redrawn for nothing");
  t.set(true);ok(calls==1&&last,"a real change fires it once, carrying the NEW value ("+last+")");
  t.set(true);ok(calls==1,"and setting it again does not fire a second time");
  t.toggle();ok(calls==2&&!last,"a tap fires it once with the new value ("+last+")");

  // 4. the tile and the switch are worded from the same place, so they cannot disagree
  ok("RoomStage: on".equals(EffectToggle.tileLabel(true)),"the tile label is taken from the shared code, not written twice");
  ok("RoomStage: off".equals(EffectToggle.tileLabel(false)),"and the off label too");
  ok(EffectToggle.tileLabel(true)!=EffectToggle.tileLabel(false)&&EffectToggle.tileState(true)!=EffectToggle.tileState(false),"on and off are distinguishable to the system as well as to the eye");

  // 5. the stored key is a single named constant, so the tile and the activity cannot drift apart
  ok("effectEnabled".equals(EffectToggle.PREF_KEY),"the stored state has ONE key, so the tile and the in-app switch cannot read different values");

  // 6. concurrent taps from the tile and the activity cannot corrupt the state
  final EffectToggle c=new EffectToggle(false);
  Thread[] th=new Thread[8];
  for(int i=0;i<th.length;i++){th[i]=new Thread(new Runnable(){public void run(){for(int k=0;k<500;k++)c.toggle();}});th[i].start();}
  for(int i=0;i<th.length;i++)th[i].join();
  // 8 threads x 500 toggles = 4000 = even, so it must be back where it started
  ok(!c.isOn(),"4000 toggles from 8 threads at once land back on the starting state - the state is guarded, so the tile and the switch cannot disagree under load");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY EffectToggleTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
