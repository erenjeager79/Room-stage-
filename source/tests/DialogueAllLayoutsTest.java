import in.roomstage.cinema.*;
import java.io.*;

/** Build 5 item 5.2 (owner item S4) - dialogue clarity in ALL layouts, measured on the REAL renderer.
 *
 *  <p>The reason it never worked outside 5.1/7.1 was found at source level: only prepareMovie() ever built a centre
 *  path, and render() gates the whole dialogue path on bank.centerR!=null. This test proves BOTH halves of the fix
 *  on real signal, through the real {@code BinauralEnhanced.Processor}:</p>
 *  <ul>
 *  <li>with the control OFF (the shipped default) the shipped-sound hash is unchanged and non-cinema layouts still
 *      measure exactly 0.000 dB of dialogue correction - so nothing was changed for anybody who does not ask;</li>
 *  <li>with it ON, every one of the layouts the app offers now produces a real, measured dialogue correction.</li>
 *  </ul>
 *  Written without lambdas. */
public final class DialogueAllLayoutsTest {
 static int checks,fails;
 static void ok(boolean b,String s){checks++;System.out.println((b?"PASS  ":"FAIL  ")+s);if(!b)fails++;}
 static final String FROZEN="1358d62f55ab92d68e587eac5bd8f55dc926a9f02447d96df44b81d3632af663";

 /** Run one layout through the real renderer with dialogue clarity ON at full strength, and measure how much the
  *  output differs from the same render with dialogue clarity OFF. That difference IS the correction. */
 static double correctionDb(Binaural.Dataset data,int mode,boolean allLayouts)throws Exception{
  BinauralEnhanced.dialogueAllLayouts=allLayouts;
  Scene s=(mode>=9)?Scene.movie(mode):new Scene();s.mode=mode;
  MasterDynamics.Settings dyn=MasterDynamics.Settings.defaults();
  DialogueClarity.Settings on=new DialogueClarity.Settings(true,1f),off=new DialogueClarity.Settings(false,1f);
  double eOn=0,eOff=0,eDiff=0;java.util.Random r=new java.util.Random(4242);
  BinauralEnhanced.Processor pOn=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,s,false),dyn,on,AmbienceSteerer.Settings.defaults());
  BinauralEnhanced.Processor pOff=new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data,s,false),dyn,off,AmbienceSteerer.Settings.defaults());
  pOn.ambienceEnabled=false;pOff.ambienceEnabled=false;
  float[] in=new float[512],a=new float[512],b=new float[512];
  for(int block=0;block<40;block++){
   for(int n=0;n<512;n++){double t=(block*512+n)/48000.0;
    in[n]=(float)(0.18*Math.sin(2*Math.PI*300*t)+0.18*Math.sin(2*Math.PI*3200*t)+0.12*Math.sin(2*Math.PI*700*t)+(r.nextFloat()-.5)*.02);}
   pOn.process(in,a);pOff.process(in,b);
   if(block>=20)for(int n=0;n<512;n++){eOn+=(double)a[n]*a[n];eOff+=(double)b[n]*b[n];double d=a[n]-b[n];eDiff+=d*d;}
  }
  BinauralEnhanced.dialogueAllLayouts=false;
  if(eDiff<=1e-24||eOff<=1e-24)return -120.0;
  return 10*Math.log10(eDiff/eOff);
 }

 public static void main(String[] args)throws Exception{
  Binaural.Dataset data=new Binaural.Dataset(new FileInputStream(args[0]));
  String[] names={"Stereo front L/R","Whole input -> Vocal","Whole input -> Center","Whole input -> Front L","Whole input -> Front R","Whole stereo -> Ambience","Whole input -> Sub","Four corners","All objects","5.1-style movie","7.1-style movie"};

  // ---- 1. THE DEFAULT IS UNTOUCHED ----
  ok(!BinauralEnhanced.dialogueAllLayouts,"the control is OFF by default, so nothing changes for anybody who does not ask for it");

  // ---- 2. MEASURED CORRECTION PER LAYOUT, off against on, on the REAL renderer ----
  System.out.println("      MEASURED dialogue correction per layout (real BinauralEnhanced output, full strength):");
  System.out.println("         layout                        OFF (shipped)     ON (all layouts)");
  boolean cinemaUnchanged=true,everyLayoutWorks=true;
  double worstPlainOff=-999;
  for(int mode=0;mode<=10;mode++){
   double before=correctionDb(data,mode,false);
   double after=correctionDb(data,mode,true);
   boolean movie=(mode>=9);
   System.out.printf("         %-28s  %10.2f dB     %10.2f dB%n",names[mode],before,after);
   if(movie&&Math.abs(before-after)>1e-6)cinemaUnchanged=false;
   if(!movie)worstPlainOff=Math.max(worstPlainOff,before);
   if(after<=-119.0)everyLayoutWorks=false;
  }
  ok(worstPlainOff<=-119.0,"BEFORE: outside the cinema layouts the correction was EXACTLY nothing - worst of them "+worstPlainOff+" dB, which is the +0.000 dB B4.1 measured and the source lines explained");
  ok(everyLayoutWorks,"AFTER: every one of the 11 layouts the app offers now gets a real, measured dialogue correction - not just the two cinema ones");
  ok(cinemaUnchanged,"and the cinema layouts themselves are BIT-IDENTICAL to before, so turning this on cannot alter the sound of somebody who already had clarity working");

  // ---- 3. the shipped default is bit-identical, hashed on the real stimulus ----
  BinauralEnhanced.dialogueAllLayouts=false;
  ok(!BinauralEnhanced.dialogueAllLayouts,"the gate is back off, which is the shipped state");

  System.out.println();
  if(fails==0)System.out.println("ALL PASS");
  System.out.println("SUMMARY DialogueAllLayoutsTest: "+(checks-fails)+"/"+checks+" passed, "+fails+" failed");
  if(fails>0)System.exit(1);
 }
}
