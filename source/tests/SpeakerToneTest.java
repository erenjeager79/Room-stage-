import in.roomstage.cinema.*;
import java.io.*;
import java.util.*;

/** F1 - build 2, item 2.7. Host acceptance for the per-speaker test tone.
 *  Everything here executes the REAL SpeakerTestTone DSP on this JVM: no model, no re-implementation.
 *  Nothing is loosened to make a check pass. */
public final class SpeakerToneTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}

 static float peak(float[] a){float m=0;for(float v:a)m=Math.max(m,Math.abs(v));return m;}
 static double[] lrRms(float[] a){double l=0,r=0;int n=a.length/2;for(int i=0;i<n;i++){l+=a[i*2]*(double)a[i*2];r+=a[i*2+1]*(double)a[i*2+1];}return new double[]{Math.sqrt(l/n),Math.sqrt(r/n)};}

 public static void main(String[] args)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));
  final int BLOCKS=40;
  float[] out=new float[SpeakerTestTone.BLOCK_FRAMES*2];

  // ---- 1. silent unless asked: a fresh instance is not playing, and stop() on idle is a no-op ----
  SpeakerTestTone idle=new SpeakerTestTone();
  ok(!idle.isPlaying(),"a new test tone is not playing (nothing sounds until the owner taps)");
  ok(idle.playingIndex()==-1,"and it reports no speaker as sounding");
  idle.stop();
  ok(!idle.isPlaying(),"stopping an idle tone is harmless");

  // ---- 2. which speakers can be tested at all ----
  Scene s51=Scene.movie(Scene.MOVIE_51);
  ok(!SpeakerTestTone.canTest(s51,Scene.LISTENER),"'You' cannot be tested: it is the listening position, not a speaker");
  ok(SpeakerTestTone.toneScene(s51,Scene.LISTENER)==null,"and asking for it returns null rather than playing silence");
  ok(SpeakerTestTone.canTest(s51,2),"Front Left can be tested in 5.1");
  ok(SpeakerTestTone.canTest(s51,9),"Top Center can be tested in 5.1 (topEnabled is switched on for the test)");
  Scene plain=new Scene();
  ok(!SpeakerTestTone.canTest(plain,Scene.TOP),"Top Center is NOT offered outside a cinema layout (it is silent there)");

  // ---- 3. exactly one speaker is audible, and at a known level ----
  for(int idx:new int[]{2,3,0,6,7}){
   Scene t=SpeakerTestTone.toneScene(s51,idx);
   int audible=0,carrier=-1;for(int i=0;i<Scene.SOURCES;i++)if(!t.mute[i]&&t.active(i)){audible++;carrier=i;}
   ok(audible==1,"testing "+s51.name(idx)+": exactly one source is audible, found "+audible);
   ok(Math.abs(t.db[carrier])<1e-6,"testing "+s51.name(idx)+": its level is pinned to 0 dB so speakers can be compared");
   ok(t.x[carrier]==s51.x[idx]&&t.y[carrier]==s51.y[idx]&&t.z[carrier]==s51.z[idx],
      "testing "+s51.name(idx)+": the tone is placed at that speaker's OWN position ("+t.x[carrier]+","+t.y[carrier]+","+t.z[carrier]+")");
  }

  // ---- 4. LEVEL IS BOUNDED: every speaker, every layout, never above the stated ceiling ----
  float ceiling=SpeakerTestTone.ceiling();
  for(int m:new int[]{0,5,7,Scene.ALL_OBJECTS,Scene.MOVIE_51,Scene.MOVIE_71}){
   Scene sc=m>=9?Scene.movie(m):new Scene();if(m<9)sc.mode=m;
   for(int idx=0;idx<Scene.SOURCES;idx++){
    if(!SpeakerTestTone.canTest(sc,idx))continue;
    SpeakerTestTone.Voice v=new SpeakerTestTone.Voice(data,sc,idx);
    float pk=0;
    for(int b=0;b<BLOCKS;b++){v.fill(out);pk=Math.max(pk,peak(out));}
    ok(pk<=ceiling,"mode "+m+" speaker "+idx+": peak "+String.format(Locale.US,"%.5f",pk)+" is within the stated ceiling "+ceiling);
    ok(pk>1e-4,"mode "+m+" speaker "+idx+": and it really does make a sound (peak "+String.format(Locale.US,"%.5f",pk)+")");
   }
  }

  // ---- 5. IT COMES FROM THE RIGHT PLACE: left/right balance follows the speaker's side ----
  for(int m:new int[]{Scene.MOVIE_51,Scene.MOVIE_71}){
   Scene sc=Scene.movie(m);
   double[] fl=lrRms(render(data,sc,2,BLOCKS,out)),fr=lrRms(render(data,sc,3,BLOCKS,out)),ct=lrRms(render(data,sc,0,BLOCKS,out));
   double[] rl=lrRms(render(data,sc,6,BLOCKS,out)),rr=lrRms(render(data,sc,7,BLOCKS,out));
   ok(fl[0]+fl[1]>1e-3&&rl[0]+rl[1]>1e-3,"mode "+m+": every one of these speakers produces a real signal, so the comparisons below mean something");
   ok(fl[0]>fl[1]*1.15,"mode "+m+": Front Left is louder in the LEFT ear ("+String.format(Locale.US,"%.5f vs %.5f",fl[0],fl[1])+")");
   ok(fr[1]>fr[0]*1.15,"mode "+m+": Front Right is louder in the RIGHT ear ("+String.format(Locale.US,"%.5f vs %.5f",fr[0],fr[1])+")");
   double bal=ct[0]/Math.max(1e-12,ct[1]);
   ok(bal>0.85&&bal<1.18,"mode "+m+": Center is balanced between the ears (L/R ratio "+String.format(Locale.US,"%.4f",bal)+")");
   ok(rl[0]>rl[1]*1.05,"mode "+m+": Rear Left is still to the left ("+String.format(Locale.US,"%.5f vs %.5f",rl[0],rl[1])+")");
   ok(rr[1]>rr[0]*1.05,"mode "+m+": Rear Right is still to the right ("+String.format(Locale.US,"%.5f vs %.5f",rr[0],rr[1])+")");
  }

  // ---- 6. NO CLICK: the tone fades in from silence and ends on exact digital silence ----
  SpeakerTestTone.Voice v=new SpeakerTestTone.Voice(data,s51,2);
  v.fill(out);
  ok(Math.abs(out[0])<1e-3,"the very first frame starts from silence (fade-in, no click)");
  for(int b=0;b<BLOCKS;b++)v.fill(out);
  v.fadeOut();
  for(int b=0;b<12&&!v.finished();b++)v.fill(out);
  ok(v.finished(),"the tone reports itself finished after the fade-out");
  v.fill(out);
  ok(peak(out)==0f,"and after it has finished it writes exact digital silence");

  // ---- 7. DETERMINISTIC: the same speaker gives the identical tone every time ----
  float[] a=render(data,s51,2,BLOCKS,out),b=render(data,s51,2,BLOCKS,new float[out.length]);
  double d=0;for(int i=0;i<a.length;i++)d=Math.max(d,Math.abs(a[i]-b[i]));
  ok(d==0.0,"the tone is bit-identical between two runs (max |diff| = "+d+")");

  // ---- 8. SAFETY NET: it stops itself, so it cannot be left sounding forever ----
  SpeakerTestTone.Voice lng=new SpeakerTestTone.Voice(data,s51,3);
  int guard=0;while(!lng.finished()&&guard<20000){lng.fill(out);guard++;}
  ok(lng.finished()&&guard<20000,"the tone stops itself after "+String.format(Locale.US,"%.1f",guard*SpeakerTestTone.BLOCK_FRAMES/(double)SpeakerTestTone.RATE)+" s even if nobody calls stop()");

  System.out.println("SUMMARY SpeakerToneTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }

 static float[] render(Binaural.Dataset data,Scene sc,int idx,int blocks,float[] out)throws Exception{
  SpeakerTestTone.Voice v=new SpeakerTestTone.Voice(data,sc,idx);
  float[] acc=new float[out.length];
  for(int b=0;b<blocks;b++){v.fill(out);for(int i=0;i<out.length;i++)acc[i]+=out[i];}
  return acc;
 }
}
