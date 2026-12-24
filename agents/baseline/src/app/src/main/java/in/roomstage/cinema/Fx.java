// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import android.content.Context;import android.graphics.*;import android.graphics.drawable.Drawable;import android.os.SystemClock;import android.provider.Settings;import android.view.*;import android.view.animation.DecelerateInterpolator;import android.view.animation.OvershootInterpolator;import android.widget.SeekBar;
/** v0.5.2 lightweight press feedback (Canvas-only, UI thread, no allocations while animating).
 *  Burst: expanding circular ring + luminous core glow + 8-particle burst, drawn as the view's
 *  foreground on top of the existing RippleDrawable. FxSeek: glowing progress + pulsing
 *  luminous thumb + particle trail while dragging. Nothing here touches the audio/DSP path. */
final class Fx{
 private Fx(){}
 static boolean reduced(Context c){return Settings.Global.getFloat(c.getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1)==0;}
 static float dp(View v,float x){return x*v.getResources().getDisplayMetrics().density;}
 /** Attach press-in / release animation + touch burst to any clickable view (click still fires). */
 static void press(final View v){
  if(v==null||reduced(v.getContext()))return;
  final Burst b=new Burst();b.setDensity(v.getResources().getDisplayMetrics().density);
  try{v.setForeground(b);}catch(Throwable ignored){return;}
  v.setOnTouchListener(new View.OnTouchListener(){public boolean onTouch(View view,MotionEvent e){switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:b.fire(e.getX(),e.getY());view.animate().scaleX(.93f).scaleY(.93f).setDuration(70).setInterpolator(new DecelerateInterpolator()).start();break;
   case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:view.animate().scaleX(1f).scaleY(1f).setDuration(170).setInterpolator(new OvershootInterpolator(1.8f)).start();break;}
   return false;}});}
 /** Fire a burst at the view centre without a touch (programmatic state change). */
 static void flash(View v){if(v==null||reduced(v.getContext()))return;Drawable f=v.getForeground();if(f instanceof Burst)((Burst)f).fire(v.getWidth()*.5f,v.getHeight()*.5f);
  v.animate().cancel();v.animate().scaleX(1.05f).scaleY(1.05f).setDuration(80).setInterpolator(new DecelerateInterpolator()).withEndAction(new Runnable(){public void run(){v.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(new OvershootInterpolator(1.6f)).start();}}).start();}
 /** Foreground drawable: expanding ring + glow + particles, self-scheduling until done (<0.6 s). */
 static final class Burst extends Drawable implements Runnable{
  private final Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG),dot=new Paint(Paint.ANTI_ALIAS_FLAG);
  private static final int NP=8;private final float[] ang=new float[NP],vel=new float[NP];
  private boolean active;private long t0;private float x,y;private float density=1;
  Burst(){ring.setStyle(Paint.Style.STROKE);}
  void setDensity(float d){if(d>0)density=d;}
  void fire(float x0,float y0){
   x=x0;y=y0;t0=SystemClock.uptimeMillis();active=true;
   for(int i=0;i<NP;i++){ang[i]=(float)(Math.random()*6.2832);vel[i]=.55f+(float)Math.random()*.75f;}
   invalidateSelf();scheduleSelf(this,t0+16);}
  public void run(){if(!active)return;invalidateSelf();scheduleSelf(this,SystemClock.uptimeMillis()+16);}
  @Override public void draw(Canvas c){if(!active)return;long now=SystemClock.uptimeMillis();float t=(now-t0)/560f;if(t>=1f){active=false;return;}
   float k=1f-(1f-t)*(1f-t);float r=(6f+k*30f)*density;
   ring.setStrokeWidth((2.4f-1.5f*t)*density);ring.setColor(Color.argb((int)(185*(1-t)),0x9f,0xc4,0xff));c.drawCircle(x,y,r,ring);
   ring.setStrokeWidth(1f*density);ring.setColor(Color.argb((int)(110*(1-t)*(1-t)),0xe6,0xf4,0xff));c.drawCircle(x,y,r*.55f,ring);
   dot.setColor(Color.argb((int)(120*(1-t)*(1-t)),0xbf,0xd8,0xff));c.drawCircle(x,y,(3f+9f*(1-t))*density,dot);
   for(int i=0;i<NP;i++){float d=(6f+vel[i]*34f*k)*density;float px=x+(float)Math.cos(ang[i])*d,py=y+(float)Math.sin(ang[i])*d+10f*t*t*density;
    dot.setColor(i%2==0?Color.argb((int)(220*(1-t)),0xff,0xff,0xff):Color.argb((int)(200*(1-t)),0x8f,0xb6,0xff));
    c.drawCircle(px,py,(1.2f+1.3f*(1-t))*density,dot);}}
  @Override public void setAlpha(int a){}@Override public void setColorFilter(ColorFilter cf){}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}}
}
/** SeekBar with a pulsing luminous glow on the progress track + thumb and a particle trail while
 *  dragging. Draws only inside its own bounds on the normal View invalidate cycle. */
final class FxSeek extends SeekBar{
 private final Paint glow=new Paint(Paint.ANTI_ALIAS_FLAG),spark=new Paint(Paint.ANTI_ALIAS_FLAG);
 // v0.5.3: one halo shader per FxSeek, repositioned with a local matrix (no per-frame allocation)
 private RadialGradient haloSh;private final Matrix haloM=new Matrix();
 private static final int PN=18;private final float[] bx=new float[PN],by=new float[PN],bvx=new float[PN],bvy=new float[PN];private final long[] born=new long[PN];private int bi=0;
 private boolean drag=false;private long lastSpawn=0;
 FxSeek(Context c){super(c);}
 @Override public boolean onTouchEvent(MotionEvent e){int a=e.getActionMasked();
  if(a==MotionEvent.ACTION_DOWN){drag=true;}
  boolean r=super.onTouchEvent(e);
  if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){drag=false;}
  postInvalidateOnAnimation();return r;}
 private float dp(float v){return v*getResources().getDisplayMetrics().density;}
 private float thumbX(){Drawable t=getThumb();if(t!=null&&t.getBounds().width()>0)return getPaddingLeft()-getThumbOffset()+t.getBounds().centerX();
  int max=getMax();float f=max>0?getProgress()/(float)max:0;return getPaddingLeft()+(getWidth()-getPaddingLeft()-getPaddingRight())*f;}
 @Override protected void onDraw(Canvas c){super.onDraw(c);
  int W=getWidth();if(W<=0)return;float cy=getHeight()*.5f;float tx=thumbX();float left=getPaddingLeft();
  // glowing progressive track (under the thumb glow, over the track)
  glow.setStyle(Paint.Style.STROKE);glow.setStrokeCap(Paint.Cap.ROUND);glow.setShader(null);
  if(tx>left+dp(1)){glow.setStrokeWidth(dp(9));glow.setColor(0x1f6fd0f4);c.drawLine(left,cy,tx,cy,glow);
   glow.setStrokeWidth(dp(4));glow.setColor(0x3a6fd0f4);c.drawLine(left,cy,tx,cy,glow);}
  // luminous thumb halo (breathes while dragging, steady soft otherwise)
  long now=SystemClock.uptimeMillis();float pulse=drag?.72f+.28f*(float)Math.sin(now/95.0):1f;
  glow.setStyle(Paint.Style.FILL);float hr=dp(21)*pulse;
  if(haloSh==null)haloSh=new RadialGradient(0,0,1f,0x8a6fd0f4,0x00000000,Shader.TileMode.CLAMP);
  haloM.setScale(hr,hr);haloM.postTranslate(tx,cy);haloSh.setLocalMatrix(haloM);
  glow.setShader(haloSh);c.drawCircle(tx,cy,hr,glow);glow.setShader(null);
  if(drag){
   if(now-lastSpawn>30){lastSpawn=now;for(int k=0;k<2;k++){int i=bi;bi=(bi+1)%PN;born[i]=now;bx[i]=tx+(float)(Math.random()*10-5)*dp(1);by[i]=cy+(float)(Math.random()*6-3)*dp(1);bvx[i]=(float)(Math.random()*2-1)*dp(26);bvy[i]=-dp(22)-(float)Math.random()*dp(30);}}
   boolean any=false;
   for(int i=0;i<PN;i++){if(born[i]==0)continue;float age=(now-born[i])/520f;if(age>=1f){born[i]=0;continue;}any=true;
    float px=bx[i]+bvx[i]*age,py=by[i]+bvy[i]*age+dp(40)*age*age;
    spark.setColor(Color.argb((int)(210*(1-age)),0xbf,0xd8,0xff));spark.setStyle(Paint.Style.FILL);c.drawCircle(px,py,dp(1.7f)*(1-age)+dp(.5f),spark);}
   postInvalidateOnAnimation();}
 }
}

/** Switch with a soft glow ring that blooms on toggle (drawn over the framework track/thumb). */
final class FxSwitch extends android.widget.Switch{
 private final Paint halo=new Paint(Paint.ANTI_ALIAS_FLAG);private long t0=-1;private boolean on;
 FxSwitch(Context c){super(c);halo.setStyle(Paint.Style.FILL);setOnCheckedChangeListener(null);}
 @Override public void setChecked(boolean v){boolean changed=v!=isChecked();super.setChecked(v);if(changed&&t0<0&&!Fx.reduced(getContext())){t0=SystemClock.uptimeMillis();postInvalidateOnAnimation();}}
 @Override protected void onDraw(Canvas c){super.onDraw(c);if(t0<0)return;long now=SystemClock.uptimeMillis();float t=(now-t0)/420f;if(t>=1f){t0=-1;return;}
  float W=getWidth(),H=getHeight();float cx=W-H*.5f-dp(2),cy=H*.5f;
  float r=H*.5f+dp(2)+dp(14)*(1f-(1f-t)*(1f-t));
  halo.setShader(new RadialGradient(cx,cy,r,isChecked()?Color.argb((int)(110*(1-t)),0x8f,0xb6,0xff):Color.argb((int)(80*(1-t)),0x9f,0xb4,0xd8),0x00000000,Shader.TileMode.CLAMP));
  c.drawCircle(cx,cy,r,halo);halo.setShader(null);postInvalidateOnAnimation();}
 private float dp(float v){return v*getResources().getDisplayMetrics().density;}
}
