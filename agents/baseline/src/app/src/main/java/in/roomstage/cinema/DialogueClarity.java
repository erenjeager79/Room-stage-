// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/** Independent pre-render Center-mid EQ. Returns only EQ-minus-original, so the
 * existing linear scene keeps its unmodified center feed and the renderer adds
 * this difference through the SAME center HRIR. Never processes the master bus.
 * Fixed biquad coefficients and warm state; only wet strength is automated. */
public final class DialogueClarity {
 public static final int RATE=48000;
 public static final double MUD_HZ=300,MUD_DB=-4,MUD_Q=.8,PRESENCE_HZ=3200,PRESENCE_DB=4,PRESENCE_Q=.8,GLIDE_SECONDS=.1;
 public static final class Settings {
  public final boolean enabled;public final float strength;
  public Settings(boolean on,float value){enabled=on;strength=Float.isFinite(value)?Math.max(0,Math.min(1,value)):.5f;}
  private static final Settings DEFAULT=new Settings(false,.5f);
  public static Settings defaults(){return DEFAULT;}
  public String encode(){return "DIA1,"+(enabled?1:0)+","+strength;}
  public static Settings decode(String value){if(value==null)return defaults();try{String[] a=value.split(",");if(a.length!=3||!a[0].equals("DIA1")||!(a[1].equals("0")||a[1].equals("1")))return defaults();return new Settings(a[1].equals("1"),Float.parseFloat(a[2]));}catch(Exception e){return defaults();}}
 }
 private static final class Coeff {
  final double b0,b1,b2,a1,a2;
  Coeff(double hz,double db,double q){double a=Math.pow(10,db/40),w=2*Math.PI*hz/RATE,alpha=Math.sin(w)/(2*q),den=1+alpha/a;
   b0=(1+alpha*a)/den;b1=-2*Math.cos(w)/den;b2=(1-alpha*a)/den;a1=-2*Math.cos(w)/den;a2=(1-alpha/a)/den;}
  void response(double w,double[] out){double c=Math.cos(w),s=-Math.sin(w),c2=Math.cos(2*w),s2=-Math.sin(2*w),nr=b0+b1*c+b2*c2,ni=b1*s+b2*s2,dr=1+a1*c+a2*c2,di=a1*s+a2*s2,den=dr*dr+di*di;out[0]=(nr*dr+ni*di)/den;out[1]=(ni*dr-nr*di)/den;}
 }
 private static final Coeff CUT=new Coeff(MUD_HZ,MUD_DB,MUD_Q),PRESENCE=new Coeff(PRESENCE_HZ,PRESENCE_DB,PRESENCE_Q);
 private static final class Filter {
  final Coeff c;double z1,z2;Filter(Coeff c){this.c=c;}
  double sample(double x){double y=c.b0*x+z1;z1=c.b1*x-c.a1*y+z2;z2=c.b2*x-c.a2*y;if(Math.abs(z1)<1e-24)z1=0;if(Math.abs(z2)<1e-24)z2=0;return y;}
  void reset(){z1=z2=0;}
 }
 private final Filter cut=new Filter(CUT),presence=new Filter(PRESENCE);
 private double mix=0,target=0;private int ramp=0;private static final int GLIDE=(int)Math.round(RATE*GLIDE_SECONDS);
 public volatile float currentMix=0,blockMaxMix=0;public volatile long processedFrames=0;
 public void reset(){cut.reset();presence.reset();mix=target=0;ramp=0;currentMix=blockMaxMix=0;processedFrames=0;}
 /** Only a mono center stem may enter here. No allocation, coefficient mutation,
  * I/O, lookahead, limiter, automatic extraction or master dynamics changes. */
 public void process(float[] center,float[] delta,int frames,Settings settings){
  if(frames<0||frames>center.length||frames>delta.length)throw new IllegalArgumentException("Short center-stem block");
  Settings s=settings==null?Settings.defaults():settings;double desired=s.enabled?s.strength:0;
  if(desired!=target){target=desired;ramp=GLIDE;}
  double maximum=mix;
  for(int n=0;n<frames;n++){
   double x=Float.isFinite(center[n])?Math.max(-16,Math.min(16,center[n])):0,y=presence.sample(cut.sample(x));
   if(ramp>0){mix+=(target-mix)/ramp;if(--ramp==0)mix=target;}
   delta[n]=mix==0?0:(float)((y-x)*mix);maximum=Math.max(maximum,mix);processedFrames++;
  }
  currentMix=(float)mix;blockMaxMix=(float)maximum;
 }
 /** Off-worker analytic cascade response, for testing and headroom metadata. */
 public static void response(double hz,double[] result){double[] a=new double[2],b=new double[2];double w=2*Math.PI*hz/RATE;CUT.response(w,a);PRESENCE.response(w,b);result[0]=a[0]*b[0]-a[1]*b[1];result[1]=a[0]*b[1]+a[1]*b[0];}
 public static double deltaMagnitude(double hz){double[] r=new double[2];response(hz,r);return Math.hypot(r[0]-1,r[1]);}
}
