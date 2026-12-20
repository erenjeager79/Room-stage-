import in.roomstage.cinema.*;import java.util.*;
/** Same synthetic voice+bass experiment on current and archived0.12 classes.
 * Voice amplitude is independently recovered from actual final samples by 50ms lock-in.
 * Opura model re-expresses the inspected source math; not execution of the installed APK. */
public final class BassVocalProbe {
 static class OpuraModel {
  float ema=.126f,gain=1,limit=1;final float a,release;final int ch,rate;
  OpuraModel(int rate,int ch){this.rate=rate;this.ch=ch;a=1-(float)Math.exp(-1.0/(2*rate));release=1-(float)Math.exp(-1.0/(.08*rate));}
  void process(float[] b,int n){float want=ema>.0005f?Math.max(.178f,Math.min(2,.126f/ema)):gain,step=(want-gain)/n;
   for(int i=0;i<n;i++){float l=b[i*ch],r=ch==2?b[i*ch+1]:l;float rms=(float)Math.sqrt((l*l+r*r)/ch);if(rms>.0005f)ema+=(rms-ema)*a;gain+=step;l*=gain;r*=gain;float peak=Math.max(Math.abs(l),Math.abs(r))*limit;limit=peak>.944f?limit*.944f/peak:limit+(1-limit)*release;
    b[i*ch]=pcm(l*limit);if(ch==2)b[i*ch+1]=pcm(r*limit);
   }
  }
  float pcm(float x){double aa=Math.abs(x);double y=aa<=.95?x:Math.copySign(.95+.05*Math.tanh((aa-.95)/.05),x);return (float)(Math.max(-32768,Math.min(32767,Math.round(y*32767)))/32768.0);}
 }
 static double run(int rate,int ch,int bassHz,boolean model){
  MasterDynamics d=new MasterDynamics(rate,ch,MasterDynamics.Settings.defaults());OpuraModel op=new OpuraModel(rate,ch);float[] b=new float[32*ch];double sin=0,cos=0,min=100,max=-100;int count=0;int frames=rate*36;
  for(int frame=0;frame<frames;frame+=32){int n=Math.min(32,frames-frame);
   for(int i=0;i<n;i++){double t=(frame+i)/(double)rate,phase=t%.5;double env=phase<.1?Math.min(1,phase/.005)*Math.min(1,(.1-phase)/.005):0;
    float x=(float)(.16*Math.sin(2*Math.PI*1000*t)+.55*env*Math.sin(2*Math.PI*bassHz*t));for(int c=0;c<ch;c++)b[i*ch+c]=x;
   }
   if(model)op.process(b,n);else d.process(b,0,n,.5f,MasterDynamics.Settings.defaults());
   for(int i=0;i<n;i++){double t=(frame+i)/(double)rate;float x=b[i*ch];if(!Float.isFinite(x)||Math.abs(x)>.944001)throw new AssertionError("peak/finite");sin+=x*Math.sin(2*Math.PI*1000*t);cos+=x*Math.cos(2*Math.PI*1000*t);count++;
    if(count==rate/20){if(frame+i>=rate*30){double db=20*Math.log10(Math.max(1e-12,2*Math.hypot(sin,cos)/count));min=Math.min(min,db);max=Math.max(max,db);}sin=cos=0;count=0;}
   }
  }
  System.out.printf(Locale.US,"MEASURE bass-vocal %s rate%d ch%d bass%dHz: voice-range %.4fdB min %.3f max %.3f%n",model?"Opura-math-model":"production",rate,ch,bassHz,max-min,min,max);return max-min;
 }
 public static void main(String[] args){boolean baseline=Boolean.getBoolean("baseline");int checks=0;
  for(int rate:new int[]{8000,48000,96000})for(int ch:new int[]{1,2})for(int hz:new int[]{40,60,100}){
   double actual=run(rate,ch,hz,false),opura=ch==2?run(rate,ch,hz,true):Double.NaN;
   if(!baseline&&actual>1.0)throw new AssertionError("bass-induced voice variation >1dB "+actual);
   if(!baseline&&ch==2&&actual>opura+.5)throw new AssertionError("voice variation exceeds Opura math model by >.5dB");
   checks++;System.out.println((baseline?"BASELINE: ":"PASS bass-vocal: ")+"rate "+rate+" ch "+ch+" bass "+hz+" voice modulation "+actual+" dB (current acceptance <1dB)");
  }
  System.out.println((baseline?"BASELINE: ":"PASS: ")+checks+" bass/vocal-output modulation cases. Synthetic signal, not listening/device acceptance; Opura math model is not APK execution.");
 }
}
