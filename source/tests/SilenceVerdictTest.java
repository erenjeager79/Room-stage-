import in.roomstage.cinema.*;

/** N6 of agents/PLAN-NO-SHIZUKU.md - host acceptance for the silence verdict.
 *  Driven with synthetic silence and synthetic signal, so the decision is measured rather than asserted.
 *  Written without lambdas: the repository's own suite compiles every test against the Android
 *  bootclasspath, where invokedynamic cannot be linked. */
public final class SilenceVerdictTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static void eq(int a,int b,String s){ok(a==b,s+" ["+SilenceVerdict.name(a)+"]");}

 /** A block of perfect digital silence, exactly what an opted-out app delivers. */
 static float[] silence(int n){return new float[n];}
 /** A block with real programme material in it. */
 static float[] tone(int n,float amp){float[] b=new float[n];for(int i=0;i<n;i++)b[i]=(float)(amp*Math.sin(i*0.3));return b;}

 public static void main(String[] args)throws Exception{
  final int N=512;

  // ---- 1. digital silence while the app PLAYING must become BLOCKED, and not before -------------------
  SilenceVerdict v=new SilenceVerdict();
  eq(v.verdict(),SilenceVerdict.ANALYSING,"a fresh verdict is ANALYSING, claiming nothing yet");
  long t=1000;
  v.feed(silence(N),N,true,t);
  ok(v.verdict()!=SilenceVerdict.BLOCKED,"one silent block while playing is NOT enough to accuse the app");
  for(int i=0;i<10;i++){t+=100;v.feed(silence(N),N,true,t);}
  ok(v.silentWhilePlayingMs()>=1000&&v.silentWhilePlayingMs()<SilenceVerdict.BLOCKED_AFTER_MS,
     "after about one second of silence while playing it is still ANALYSING, not BLOCKED ("+v.silentWhilePlayingMs()+" ms)");
  int before=v.verdict();
  for(int i=0;i<30;i++){t+=100;v.feed(silence(N),N,true,t);}
  eq(v.verdict(),SilenceVerdict.BLOCKED,"after "+SilenceVerdict.BLOCKED_AFTER_MS+" ms of silence while the app plays, the verdict is BLOCKED");
  ok(v.silentWhilePlayingMs()>=SilenceVerdict.BLOCKED_AFTER_MS,"and the measured silent time is reported as a number ("+v.silentWhilePlayingMs()+" ms)");
  ok(before!=SilenceVerdict.BLOCKED,"the accusation was not made early");

  // ---- 2. but an app that is simply NOT PLAYING is never called blocked --------------------------------
  SilenceVerdict idle=new SilenceVerdict();
  long u=5000;
  for(int i=0;i<100;i++){u+=100;idle.feed(silence(N),N,false,u);}
  eq(idle.verdict(),SilenceVerdict.IDLE_SOURCE,"silence from an app that is NOT playing gives IDLE_SOURCE, never BLOCKED");
  ok(idle.silentWhilePlayingMs()==0,"and the silent-while-playing counter stays at zero");
  ok(idle.explain().indexOf("not playing")>=0,"the words say the app is not playing: \""+idle.explain()+"\"");

  // ---- 3. real signal gives SIGNAL, and clears a pending accusation ------------------------------------
  SilenceVerdict sig=new SilenceVerdict();
  long w=0;
  for(int i=0;i<10;i++){w+=100;sig.feed(silence(N),N,true,w);}
  eq(sig.verdict(),SilenceVerdict.ANALYSING,"one second of silence while playing: still only ANALYSING");
  sig.feed(tone(N,0.2f),N,true,w+=100);
  eq(sig.verdict(),SilenceVerdict.SIGNAL,"the moment real audio arrives, the verdict is SIGNAL");
  ok(sig.everSawSignal(),"everSawSignal() records that real audio was seen");
  ok(sig.silentWhilePlayingMs()==0,"and the pending accusation is cancelled completely");
  ok(sig.lastRms()>SilenceVerdict.SILENCE_RMS,"the measured RMS is above the silence floor ("+sig.lastRms()+")");
  ok(sig.lastRmsDb()>-40&&sig.lastRmsDb()<0,"and it is reported in dBFS ("+sig.lastRmsDb()+" dBFS)");
  ok(sig.explain().indexOf("arriving")>=0,"the words say audio is arriving");

  // ---- 4. a signal that has been seen and then stops is NOT instantly "blocked" -------------------------
  long x=w;
  for(int i=0;i<5;i++){x+=100;sig.feed(silence(N),N,true,x);}
  ok(sig.verdict()!=SilenceVerdict.BLOCKED,"a short gap after real audio does not immediately accuse the app");
  ok(sig.everSawSignal(),"and the earlier signal is not forgotten");

  // ---- 5. the floor is where it says it is, and the numbers are honest ---------------------------------
  SilenceVerdict edge=new SilenceVerdict();
  long y=0;
  float[] tiny=new float[N];for(int i=0;i<N;i++)tiny[i]=SilenceVerdict.SILENCE_RMS*0.1f;
  for(int i=0;i<40;i++){y+=100;edge.feed(tiny,N,true,y);}
  eq(edge.verdict(),SilenceVerdict.BLOCKED,"a signal far below the floor still counts as digital silence");
  SilenceVerdict loud=new SilenceVerdict();
  long z=0;float[] just=new float[N];for(int i=0;i<N;i++)just[i]=SilenceVerdict.SILENCE_RMS*1000f;
  for(int i=0;i<40;i++){z+=100;loud.feed(just,N,true,z);}
  eq(loud.verdict(),SilenceVerdict.SIGNAL,"a signal well above the floor is real audio, not silence");
  ok(edge.lastRmsDb()<loud.lastRmsDb(),"and the reported dBFS orders them correctly ("+edge.lastRmsDb()+" < "+loud.lastRmsDb()+")");

  // ---- 6. reset really resets, and bad input is refused rather than believed ---------------------------
  v.reset();
  eq(v.verdict(),SilenceVerdict.ANALYSING,"reset() returns the verdict to ANALYSING");
  ok(v.silentWhilePlayingMs()==0&&!v.everSawSignal(),"reset() clears the counters and the memory of signal");
  boolean threw=false;try{v.feed(null,N,true,0);}catch(IllegalArgumentException e){threw=true;}
  ok(threw,"a null block is refused instead of being treated as silence");
  threw=false;try{v.feed(new float[4],8,true,0);}catch(IllegalArgumentException e){threw=true;}
  ok(threw,"a length longer than the block is refused");
  threw=false;try{v.feed(new float[4],0,true,0);}catch(IllegalArgumentException e){threw=true;}
  ok(threw,"a zero-length block is refused");

  // ---- 7. the words never promise a bypass that does not exist -----------------------------------------
  SilenceVerdict say=new SilenceVerdict();
  long q=0;for(int i=0;i<50;i++){q+=100;say.feed(silence(N),N,true,q);}
  String text=say.explain();
  ok(text.indexOf("Shizuku route")>=0,"the BLOCKED message points the user at the Shizuku route");
  ok(text.indexOf("Android does not allow any app to bypass")>=0,
     "and it says plainly that no app can bypass it, so the user is never sold a workaround: \""+text+"\"");
  ok(SilenceVerdict.name(SilenceVerdict.BLOCKED).equals("BLOCKED"),"verdicts have names for logs");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY SilenceVerdictTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
