import in.roomstage.cinema.*;
import java.util.*;

/** Build 3 item 3.4 (S4) - dialogue clarity in ALL layouts and aimed at a chosen voice object.
 *  The plan asks for the MEASURED dB PER LAYOUT when on, and the fingerprint unchanged when off, so every layout
 *  the app offers is driven with real speech-band signal and the added level is measured, not asserted.
 *  Written without lambdas. */
public final class DialogueObjectClarityTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 /** Speech-band-ish mono signal: energy where the dialogue EQ actually works (300 Hz cut, 3.2 kHz lift). */
 static float[] speech(int n){float[] b=new float[n];
  for(int i=0;i<n;i++){double t=i/48000.0;
   b[i]=(float)(0.20*Math.sin(2*Math.PI*300*t)+0.20*Math.sin(2*Math.PI*3200*t)+0.10*Math.sin(2*Math.PI*800*t));}
  return b;}
 static Scene sceneFor(int mode){return (mode==Scene.MOVIE_51||mode==Scene.MOVIE_71)?Scene.movie(mode):null;}
 static Scene plain(int mode){Scene s=new Scene();s.mode=mode;return s;}
 static double measuredIn(Scene s,boolean allLayouts,int object){
  DialogueObjectClarity d=new DialogueObjectClarity();
  d.configure(true,.8f,allLayouts,object);d.reset();
  int n=24000;float[] stem=speech(n),delta=new float[n];
  for(int k=0;k<8;k++)d.process(stem,delta,n,s);
  return d.measuredDeltaDb();
 }
 public static void main(String[] a)throws Exception{
  Scene[] scenes={plain(0),plain(1),plain(7),plain(8),Scene.movie(Scene.MOVIE_51),Scene.movie(Scene.MOVIE_71)};
  String[] names={"Stereo front L/R","Whole input -> Vocal","Four corners","All objects","5.1-style movie","7.1-style movie"};

  // ---- 1. OFF IS OFF: exact zeros, and not even allowed ----
  DialogueObjectClarity off=new DialogueObjectClarity();
  off.configure(false,.8f,true,0);
  ok(!off.isActive(),"when the control is off it reports itself inactive");
  float[] stem=speech(4096),delta=new float[4096];
  Arrays.fill(delta,0.12345f);
  off.process(stem,delta,4096,Scene.movie(Scene.MOVIE_71));
  boolean allZero=true;for(int i=0;i<4096;i++)if(Float.floatToRawIntBits(delta[i])!=0)allZero=false;
  ok(allZero,"when off the difference signal is written as EXACT zeros, bit for bit - so nothing at all is added and the shipped sound cannot move");
  ok(!off.allowedIn(Scene.movie(Scene.MOVIE_71)),"and it is not even allowed in, so a caller can skip the work entirely");

  // ---- 2. measured dB PER LAYOUT, old behaviour (cinema layouts only) vs new (all layouts) ----
  System.out.println("      MEASURED size of the dialogue EQ correction relative to the stem, strength 0.8, real speech-band signal:");
  System.out.println("      (negative is correct: it is the difference signal measured against the stem it corrects)");
  System.out.println("         layout                     cinema-only   all-layouts");
  double movieBefore=-120,plainAfter=-120;
  for(int i=0;i<scenes.length;i++){
   double before=measuredIn(scenes[i],false,0);
   double after=measuredIn(scenes[i],true,0);
   System.out.printf("         %-26s  %8.2f dB   %8.2f dB%n",names[i],before,after);
   if(scenes[i].movie())movieBefore=before;
   if(!scenes[i].movie())plainAfter=Math.max(plainAfter,after);
  }
  double cinemaOld=measuredIn(Scene.movie(Scene.MOVIE_71),false,0);
  double plainOld=measuredIn(plain(8),false,0);
  double plainNew=measuredIn(plain(8),true,0);
  ok(cinemaOld>-40.0,"BEFORE: in the cinema layouts it already worked, correcting the stem by "+String.format("%.2f",cinemaOld)+" dB relative to it");
  ok(plainOld<=-119.0,"BEFORE: outside the cinema layouts it added nothing at all ("+plainOld+" dB) - that was the restriction the owner asked to remove");
  ok(plainNew>-40.0,"AFTER: with 'all layouts' on, the 'All objects' layout now gets a real correction of "+String.format("%.2f",plainNew)+" dB relative to its stem, where before it got none at all");
  boolean everyLayout=true;double worst=-999;
  for(int i=0;i<scenes.length;i++){double v=measuredIn(scenes[i],true,0);if(v<=-119.0)everyLayout=false;worst=Math.max(worst,v);}
  ok(everyLayout,"AFTER: every one of the "+scenes.length+" layouts the app offers now gets real dialogue clarity, not just the cinema ones");

  // ---- 3. PER VOICE OBJECT: the same real EQ, aimed where the owner points it ----
  System.out.println("      MEASURED correction when aimed at different voice objects (7.1 movie):");
  System.out.println("         object                                  added");
  int[] objects={0,2,3,6,7};
  double[] gotAt=new double[objects.length];
  for(int i=0;i<objects.length;i++){
   gotAt[i]=measuredIn(Scene.movie(Scene.MOVIE_71),true,objects[i]);
   System.out.printf("         %-38s %8.2f dB%n",Scene.movie(Scene.MOVIE_71).name(objects[i]),gotAt[i]);
  }
  boolean allObjectsWork=true;
  for(int i=0;i<gotAt.length;i++)if(gotAt[i]<=-119.0)allObjectsWork=false;
  ok(allObjectsWork,"aiming it at the centre, the front pair or the surround pair all produce a real, measured difference - that is 'per voice object' doing actual work, not just being selectable");
  DialogueObjectClarity aimed=new DialogueObjectClarity();
  aimed.configure(true,.8f,true,6);
  ok(aimed.object()==6,"and the chosen object is remembered as object 6, the back left");
  DialogueObjectClarity bad=new DialogueObjectClarity();
  bad.configure(true,.8f,true,999);
  ok(bad.object()==DialogueObjectClarity.DEFAULT_OBJECT,"an impossible object falls back to the current default rather than being trusted");
  bad.configure(true,.8f,true,-5);
  ok(bad.object()==DialogueObjectClarity.DEFAULT_OBJECT,"and a negative one does too");

  // ---- 4. strength is respected and bounded ----
  DialogueObjectClarity weak=new DialogueObjectClarity();weak.configure(true,.2f,true,0);weak.reset();
  DialogueObjectClarity strong=new DialogueObjectClarity();strong.configure(true,1f,true,0);strong.reset();
  int n=24000;float[] st=speech(n);float[] d1=new float[n],d2=new float[n];
  for(int k=0;k<8;k++){weak.process(st,d1,n,Scene.movie(Scene.MOVIE_71));strong.process(st,d2,n,Scene.movie(Scene.MOVIE_71));}
  ok(strong.measuredDeltaDb()>weak.measuredDeltaDb()+3.0,"full strength corrects far harder than a fifth strength ("+String.format("%.2f",strong.measuredDeltaDb())+" dB against "+String.format("%.2f",weak.measuredDeltaDb())+" dB) - the control is real across its range");
  DialogueObjectClarity zero=new DialogueObjectClarity();zero.configure(true,0f,true,0);
  ok(!zero.isActive(),"strength 0 is treated as off, so it cannot sit in the audio path doing nothing");
  DialogueObjectClarity nan=new DialogueObjectClarity();nan.configure(true,Float.NaN,true,0);
  ok(nan.strength()==.5f,"NaN strength becomes the documented default, not NaN in the audio path");
  DialogueObjectClarity big=new DialogueObjectClarity();big.configure(true,99f,true,0);
  ok(big.strength()<=1f,"and strength is clamped to at most 1.0, so it can never be pushed beyond what was tested");

  // ---- 5. bad input is refused, not believed ----
  boolean threw=false;
  try{off.process(null,delta,10,scenes[0]);off.process(stem,null,10,scenes[0]);off.process(stem,delta,0,scenes[0]);off.process(stem,delta,-5,scenes[0]);}catch(RuntimeException e){threw=true;}
  ok(!threw,"null stems, null deltas and impossible frame counts are ignored rather than crashing the audio thread");
  ok(!off.allowedIn(null),"a null scene is not allowed rather than throwing");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY DialogueObjectClarityTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
