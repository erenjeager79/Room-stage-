import in.roomstage.cinema.*;import java.util.*;
/** Host distortion and continuous controller-state regressions, not listening quality. */
public final class ContinuousQualityTest {
 static int checks;
 static void ok(boolean b,String s){if(!b)throw new AssertionError(s);checks++;System.out.println("PASS quality: "+s);}
 public static void main(String[] args){
  for(int rate:new int[]{8000,48000,96000})for(int hz:new int[]{20,40,80,200,997}){
   MasterDynamics d=new MasterDynamics(rate,1,MasterDynamics.Settings.defaults());float[] b=new float[32];double[] sin=new double[8],cos=new double[8];double e=0;int count=0;
   for(int frame=0;frame<rate*22;frame+=32){int n=Math.min(32,rate*22-frame);for(int i=0;i<n;i++)b[i]=(float)(.4*Math.sin(2*Math.PI*hz*(frame+i)/rate));d.process(b,0,n,.5f,MasterDynamics.Settings.defaults());
    if(frame>=rate*20)for(int i=0;i<n;i++){double t=2*Math.PI*hz*(frame+i)/rate;for(int k=1;k<8;k++){sin[k]+=b[i]*Math.sin(k*t);cos[k]+=b[i]*Math.cos(k*t);}e+=b[i]*b[i];count++;}
   }
   double fundamental=sin[1]*sin[1]+cos[1]*cos[1],harm=0;for(int k=2;k<8;k++)harm+=sin[k]*sin[k]+cos[k]*cos[k];double thd=Math.sqrt(harm/fundamental),db=10*Math.log10(e/count);
   System.out.printf(Locale.US,"MEASURE quality %dHz %dHz-tone output %.3fdBFS THD2-7 %.4f%%%n",rate,hz,db,100*thd);
   ok(thd<.01,rate+"Hz "+hz+"Hz steady tone harmonic distortion <1% in measured host output");ok(Math.abs(db+18)<.5,rate+"Hz "+hz+"Hz tone target within .5dB");
  }
  System.out.println("PASS: "+checks+" steady-tone output/distortion checks; not acoustic/perceptual acceptance.");
 }
}
