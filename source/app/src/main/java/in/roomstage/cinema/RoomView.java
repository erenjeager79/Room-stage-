// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import android.content.*;import android.graphics.*;import android.os.*;import android.provider.Settings;import android.view.*;import android.widget.FrameLayout;
import com.google.android.filament.Camera;import com.google.android.filament.Colors;import com.google.android.filament.Engine;import com.google.android.filament.Filament;
import com.google.android.filament.EntityManager;import com.google.android.filament.IndirectLight;import com.google.android.filament.LightManager;import com.google.android.filament.MaterialInstance;import com.google.android.filament.RenderableManager;import com.google.android.filament.Renderer;import com.google.android.filament.Skybox;import com.google.android.filament.SwapChain;import com.google.android.filament.TransformManager;import com.google.android.filament.Viewport;import com.google.android.filament.android.UiHelper;
import com.google.android.filament.gltfio.AssetLoader;import com.google.android.filament.gltfio.FilamentAsset;import com.google.android.filament.gltfio.FilamentInstance;import com.google.android.filament.gltfio.Gltfio;import com.google.android.filament.gltfio.ResourceLoader;import com.google.android.filament.gltfio.UbershaderProvider;
import java.io.*;import java.nio.*;import java.util.*;

/** v0.5.0 spatial scene (Google Filament PBR over an always-available Canvas under-layer).
 *
 *  ROOT-CAUSE FIX (v0.4.0 -> v0.5.0): v0.4.0 changed this class from a plain View into a
 *  FrameLayout but kept the old View.onMeasure override, which called setMeasuredDimension()
 *  without measuring its children (the Canvas layer and the TextureView). Both children were
 *  therefore laid out at 0x0 px: the Canvas never painted and the TextureView never created a
 *  Surface, so Filament never received a native window. The only thing left on screen was this
 *  FrameLayout's own rounded background — the flat, empty "black" region in every 0.4.x build.
 *  v0.5.0 measures and lays out both children at the full view size (see onMeasure).
 *
 *  Further hardening in this file:
 *   - View.invalidate() is no longer hijacked: it keeps the framework contract and additionally
 *     requests a scene frame. Filament frame() runs only on the UI thread, never re-entrantly,
 *     and only with a live swap chain + isReadyToRender().
 *   - The health latch is cleared whenever the TextureView surface is destroyed, so a re-attach
 *     rebuilds the swap chain instead of leaving an opaque black TextureView over a dead one.
 *   - Material animation uses the gltfio FilamentInstance material table (name -> MaterialInstance)
 *     with a RenderableManager fallback, instead of assuming one shared instance per primitive.
 *   - Camera orbit is framed to keep the whole 8 m room, its speakers, rings and Top orb in view.
 *
 *  Layer 0 (ALWAYS visible): Canvas renderer — aurora floor, speaker glyphs, listener capsule,
 *  heading cone, gain-bound flowing beams, particle motes, selection pulse, collision-avoiding
 *  labels. Layer 1 (progressive, Google Filament PBR): the full 3D room loaded from
 *  assets/room.glb via gltfio; it cross-fades in only after a real frame has been rendered AND
 *  swapped. Any Filament failure leaves the canvas untouched — the scene can never be blank.
 *  All visual state is driven by REAL Scene data (gain, selection, facing). The DSP/audio engine
 *  is completely independent of this view. No acoustic room/reflection claim. */
public final class RoomView extends FrameLayout {
 public interface Change{void select(int i);void moved();}
 public static final int[] COLORS={0xffe9c88a,0xff9fd0ff,0xff7fb2f2,0xffefa3c9,0xff8de0cf,0xffb99cf7,0xff6fd8e8,0xfff2b98c,0xffeeedf6,0xffc9b2f5};
 private static final float DEFAULT_CAMERA=-32,DEFAULT_PITCH=(float)Math.toRadians(35),ZOOM_MIN=.55f,ZOOM_MAX=1.8f;
 // v0.5.3 perf: shared immutable objects created once per process, never per frame.
 private static final Typeface TF_MEDIUM=Typeface.create("sans-serif-medium",0);
 private static final int[] SIGN={-1,1};
 private static final DashPathEffect RING_DASH=new DashPathEffect(new float[]{3,4.5f},0);
 /** Cache key for a quantized gradient (0.5 px grid, 16 alpha steps) — never allocates. */
 private static long gradKey(int tag,float a,float b,float c,float d,float e,int c0,int c1){long k=tag;k=k*1000003+Math.round(a*.5f);k=k*1000003+Math.round(b*.5f);k=k*1000003+Math.round(c*.5f);k=k*1000003+Math.round(d*.5f);k=k*1000003+Math.round(e*.5f);k=k*1000003+((c0>>>24)&0xf0)*(1<<16)+(c0&0xffffff);k=k*1000003+((c1>>>24)&0xf0)*(1<<16)+(c1&0xffffff);return k;}
 static final int V_NOTE=0xff8b93c9,V_TEXT=0xff9ad9ff,V_DIM=0xff6f7aa3,V_GRID=0x2a6aa8ff,V_RING=0x3f7c8cff,V_RING_HI=0x66a8c8ff,V_FLOOR=0xff0a0e18,V_STROKE=0xff2a3550,V_CAB_A=0xff232c40,V_CAB_B=0xff121826;
 public Scene scene;public volatile int selected=2;public volatile float camera=DEFAULT_CAMERA;public boolean ambience=false;
 /** v0.5.5 build 2, item 2.5: the head yaw, in degrees, exactly as the AUDIO uses it. The renderer builds
  *  its facing as Scene.facing + headYawDeg (MainActivity.rebuildFilter: copy.facing=wrap180(copy.facing+
  *  headYawDeg)), but all three drawing sites used Scene.facing alone - so with head tracking on, the
  *  soundstage turned and the drawn "which way you face" arrow did not follow it. 0 when head tracking is
  *  off, which is why adding it unconditionally is safe. Visual only. */
 public volatile float headYawDeg=0;
 private final Change change;private final CanvasScene canvas;private final TextureView tex;private final FilamentLayer filament=new FilamentLayer();
 /** v0.5.5 (owner report 2026-12-24, from two screenshots: "the animation is gone completely").
  *  Visual only. No audio value is read or written by any of this. */
 private static final int MOTION_AUTO=0,MOTION_ALWAYS=1,MOTION_OFF=2;
 public volatile int motionMode=MOTION_AUTO;   // 0 = follow the system, 1 = always animate, 2 = never animate
 private boolean reducedMotion;                // NOT final any more: re-read every time (see refreshMotionState)
 private boolean stepPending=false;private int slowFrame=0;
 private final PowerManager power;
 volatile float zoom=1,pitch=DEFAULT_PITCH;private float lastX,lastY,yawVel;private boolean flinging=false,animCam=false;
 private int hit=-1;private final float[][] projected=new float[Scene.COUNT][3];private boolean two,moving;
 private float pinchStart=1;private final ScaleGestureDetector scales;
 private long lastTap=0;
 // frame dispatch: one pending frame at a time, always on the UI thread
 private boolean framePending=false;
 private final Runnable frameRunnable=new Runnable(){public void run(){framePending=false;canvas.invalidate();filament.frame();}};
 public RoomView(Context c,Scene s,Change l){super(c);scene=s;change=l;
  reducedMotion=Settings.Global.getFloat(c.getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1)==0;
  power=(PowerManager)c.getSystemService(Context.POWER_SERVICE);
  setClipChildren(true);
  canvas=new CanvasScene(c);addView(canvas,new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT));
  tex=new TextureView(c);tex.setAlpha(0f);tex.setVisibility(VISIBLE); // surface-active but invisible until verified
  addView(tex,new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT));
  scales=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
   public boolean onScale(ScaleGestureDetector d){if(hit>=0)return true;zoom=Scene.clamp(zoom*d.getScaleFactor()/pinchStart,ZOOM_MIN,ZOOM_MAX);pinchStart=1;render();return true;}});
  setContentDescription("Editable stereo-derived virtual speaker scene. Selected movie mode defines the active sources. Camera rotation is visual only; sliders edit actual positions.");}
 /** FIX v0.5.0: measure BOTH children at the full room size. In v0.4.0 this override called
  *  setMeasuredDimension() only, leaving canvas and TextureView at 0x0 (the black region). */
 @Override protected void onMeasure(int w,int h){int width=MeasureSpec.getSize(w);int height=MeasureSpec.getMode(h)==MeasureSpec.UNSPECIFIED?(int)dp(320):MeasureSpec.getSize(h);height=Math.max((int)dp(210),height);
  setMeasuredDimension(width,height);
  int cw=MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),ch=MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY);
  for(int i=0;i<getChildCount();i++)getChildAt(i).measure(cw,ch);}
 private float dp(float v){return v*getResources().getDisplayMetrics().density;}
 private void render(){canvas.invalidate();filament.frame();}
 /** Framework invalidate() keeps working normally; it also schedules one scene frame. */
 @Override public void invalidate(){super.invalidate();requestFrame();}
 @Override public void postInvalidateOnAnimation(){super.postInvalidateOnAnimation();requestFrame();}
 /** Ask for exactly one frame on the UI thread (safe from any callback, never re-entrant). */
 private void requestFrame(){if(framePending||!isAttachedToWindow())return;framePending=true;postOnAnimation(frameRunnable);}
 @Override protected void onWindowVisibilityChanged(int v){super.onWindowVisibilityChanged(v);
  if(v==VISIBLE){filament.resume();render();ensureAnimating();}else{filament.pause();flinging=false;animCam=false;}}
 @Override protected void onDetachedFromWindow(){removeCallbacks(step);removeCallbacks(frameRunnable);framePending=false;flinging=false;animCam=false;filament.shutdown();canvas.clearCaches();super.onDetachedFromWindow();}
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();filament.start();requestFrame();}
 /** Diagnostics: which layer is actually showing. */
 public String rendererMode(){return filament.healthy()&&tex.getAlpha()>.01f?"Filament PBR":"Canvas";}
 // ---- animation driver (UI thread) ----
 /** What was wrong, and it is exactly what the owner photographed. The loop used to be:
  *    animAllowed() = attached && visible && !reducedMotion && power!=null && !power.isPowerSaveMode()
  *  and `step` ended itself the moment that was false, with nothing able to start it again except a
  *  window-visibility change or a touch. So the first time the device was in battery saver - the phone
  *  in the screenshots is at 21% battery - or the system animator scale was 0, the animation died
  *  permanently: switching battery saver off again did NOT bring it back. reducedMotion was also read
  *  once in the constructor and cached in a final field, so changing that setting could never take
  *  effect either. And nothing on the screen said any of this: the level numbers beside the view kept
  *  updating every 350 ms while the view itself was pixel-for-pixel frozen, so the app looked broken.
  *  Measured on the owner's two screenshots, taken 2 s apart: the 3D view area (y 200-1450) has ZERO
  *  changed pixels, while the "Input -16 / DSP out -18 dBFS" line below it changed.
  *  Now, five changes, all of them visual:
  *   1. the system state is re-read on every check, never cached;
  *   2. BATTERY SAVER NO LONGER STOPS THE ANIMATION - it halves the frame rate instead;
  *   3. "remove animations" (an accessibility setting) is still obeyed in MOTION_AUTO, but the user can
  *      now override it with the Room animation control;
  *   4. ensureAnimating() re-arms the loop from the UI heartbeat, so it always comes back by itself;
  *   5. the reason is written on the view instead of being silent. */
 private void refreshMotionState(){try{reducedMotion=Settings.Global.getFloat(getContext().getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1)==0;}catch(Exception ignored){}}
 private boolean batterySaver(){try{return power!=null&&power.isPowerSaveMode();}catch(Exception e){return false;}}
 private boolean animAllowed(){
  if(motionMode==MOTION_OFF)return false;
  if(!isAttachedToWindow()||getWindowVisibility()!=VISIBLE)return false;
  refreshMotionState();
  if(motionMode==MOTION_ALWAYS)return true;
  return !reducedMotion;}
 /** true when this frame should be skipped to halve the rate in battery saver */
 private boolean slowFrameSkip(){if(motionMode!=MOTION_AUTO||!batterySaver())return false;return (slowFrame++&1)==1;}
 /** Re-arm the animation loop if it is allowed and not already running. Called from the 350 ms UI tick,
  *  so the animation always returns by itself after battery saver, a settings change or a lost frame. */
 public void ensureAnimating(){if(!animAllowed()||stepPending)return;stepPending=true;postOnAnimation(step);}
 /** One short line for the view and for the control panel: why the animation is off or slow. */
 public String motionNote(){
  if(motionMode==MOTION_OFF)return "Animation off - your choice";
  if(!isAttachedToWindow()||getWindowVisibility()!=VISIBLE)return "";
  refreshMotionState();
  if(motionMode==MOTION_AUTO&&reducedMotion)return "Animation off - system 'remove animations' is on";
  if(motionMode==MOTION_AUTO&&batterySaver())return "Animation slowed - battery saver is on";
  if(motionMode==MOTION_ALWAYS&&reducedMotion)return "Animation on - overriding the system 'remove animations' setting";
  return "";}
 public boolean animationRunning(){return animAllowed();}
 private final Runnable step=new Runnable(){public void run(){stepPending=false;boolean more=false;
  if(flinging){camera+=yawVel;yawVel*=.92f;if(Math.abs(yawVel)<.06f){flinging=false;yawVel=0;}else more=true;}
  if(animCam){float d=DEFAULT_CAMERA-camera,dp=DEFAULT_PITCH-pitch;camera+=d*.2f;zoom+=(1-zoom)*.2f;pitch+=dp*.2f;if(Math.abs(d)<.4f&&Math.abs(dp)<.01f){camera=DEFAULT_CAMERA;pitch=DEFAULT_PITCH;animCam=false;}else more=true;}
  if(animAllowed()){if(!slowFrameSkip()){canvas.postInvalidateOnAnimation();filament.frame();}more=true;}
  if(more){stepPending=true;postOnAnimation(this);}}};
 void kick(){refreshMotionState();if(!reducedMotion&&!flinging&&!animCam){flinging=true;ensureAnimating();}else if(reducedMotion)render();}
 // ---- touch: container-level, same gesture contract as 0.2.x ----
 @Override public boolean dispatchTouchEvent(MotionEvent e){float x=e.getX(),y=e.getY();switch(e.getActionMasked()){
  case MotionEvent.ACTION_DOWN:lastX=x;lastY=y;hit=-1;moving=false;flinging=false;yawVel=0;animCam=false;pinchStart=1;
   canvas.projectAll();float nearest=dp(26);for(int i=0;i<Scene.COUNT;i++){if(i==Scene.TOP&&!scene.movie())continue;
    float distance=(float)Math.hypot(x-projected[i][0],y-projected[i][1]);if(distance<nearest){nearest=distance;hit=i;}}
   if(hit>=0){selected=hit;change.select(hit);}getParent().requestDisallowInterceptTouchEvent(true);render();return true;
  case MotionEvent.ACTION_POINTER_DOWN:two=true;lastY=(e.getY(0)+e.getY(1))/2;if(hit<0&&e.getPointerCount()>1){pinchStart=1;try{scales.onTouchEvent(e);}catch(Exception ignored){}}return true;
  case MotionEvent.ACTION_MOVE:if(two&&e.getPointerCount()>1){float yy=(e.getY(0)+e.getY(1))/2;
    if(hit>=0){scene.y[hit]=Scene.clamp(scene.y[hit]-(yy-lastY)*8.5f/(.72f*Math.max(1,getWidth())),0,3.5f);change.moved();}
    else{try{scales.onTouchEvent(e);}catch(Exception ignored){}}
    lastY=yy;}
   else if(!two){float dx=x-lastX,dy=y-lastY;
    if(hit>=0){double a=Math.toRadians(camera);float sens=8f/Math.max(1,getWidth());
     // v0.5.3 display-chirality fix: the projection draws -x (audio LEFT) on screen-left at every
     // yaw, so the on-screen x increment is negated to keep the marker following the finger 1:1.
     scene.x[hit]=Scene.clamp(scene.x[hit]-(float)((dx*Math.cos(a)+dy*Math.sin(a))*sens),-3,3);
     scene.z[hit]=Scene.clamp(scene.z[hit]+(float)((-dx*Math.sin(a)+dy*Math.cos(a))*sens),-3,3);change.moved();}
    else{camera+=dx*.28f;yawVel=dx*.28f;pitch=Scene.clamp(pitch-dy*.0055f,(float)Math.toRadians(8),(float)Math.toRadians(62));}
    lastX=x;lastY=y;}
   moving=true;render();return true;
  case MotionEvent.ACTION_POINTER_UP:two=false;int remaining=e.getActionIndex()==0?1:0;lastX=e.getX(remaining);lastY=e.getY(remaining);return true;
  case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:two=false;getParent().requestDisallowInterceptTouchEvent(false);
   if(!moving)performClick();else if(hit<0&&!reducedMotion)kick();return true;
 }return true;}
 @Override public boolean performClick(){super.performClick();long now=SystemClock.uptimeMillis();
  if(now-lastTap<320){lastTap=0;if(reducedMotion){camera=DEFAULT_CAMERA;pitch=DEFAULT_PITCH;zoom=1;render();}else{animCam=true;kick();}}else lastTap=now;
  return true;}
 // ================= Layer 0: canvas scene (always visible; carries every effect) =================
 // v0.5.2: rotating PERSPECTIVE hologram of the real Scene data (orbit yaw + elevation pitch), with
 // layered lighting, floor reflections, glow halos, a live level silhouette and 84 depth-sorted
 // motes. Pure Android Canvas: painted on every device. Layer 1 (Filament PBR) fades in on top
 // only after it has rendered real frames; this layer stays underneath it as the guaranteed view.
 private final class CanvasScene extends View{
  private final Paint p=new Paint(3),beamP=new Paint(3),cabP=new Paint(3),glowP=new Paint(3),blP=new Paint(3);
  private final Path ringPath=new Path(),beamPath=new Path(),arcPath=new Path(),beamDot=new Path(){{addCircle(0,0,1.5f,Path.Direction.CW);}},wavePath=new Path(),silPath=new Path(),reflPath=new Path(),floorPath=new Path(),boxPath=new Path();
  // perspective camera state, rebuilt each frame
  private float camf,ccx,ccy,ex,ey,ez,ca,sa,cb,sb,fwx,fwy,fwz,rvx,rvy,rvz,uvx,uvy,uvz,R0,px,py,pz;
  private final int PN=84;private final float[] pbx=new float[PN],pby=new float[PN],pbz=new float[PN],pph=new float[PN],psp=new float[PN],prad=new float[PN];
  private final int[] pcol=new int[PN];
  private final int BMAX=40;private final float[] bx=new float[BMAX],by=new float[BMAX],bvx=new float[BMAX],bvy=new float[BMAX],bl=new float[BMAX];private final int[] bcol=new int[BMAX];
  private int bnext=0,lastSel=-1;private long lastT=0;private final int[] drawIdx=new int[Scene.COUNT];
  // v0.5.3: allocation-free frame (gradient cache + pooled boxes) and adaptive quality tiers.
  private final HashMap<Long,Shader> grads=new HashMap<Long,Shader>();
  private final RectF scratch=new RectF(),best=new RectF();private final RectF[] usedBox=new RectF[Scene.COUNT];
  private final int[] depthOrder=new int[Scene.COUNT];private final RadialGradient[] packetSh=new RadialGradient[Scene.COUNT];private final Matrix mtx=new Matrix();
  private PathDashPathEffect[] dashCache;private int cacheW=-1,cacheH=-1;
  private float emaMs=6f;private int tier=0,warmup=0,calm=0;private long lastTierChange=0;
  CanvasScene(Context c){super(c);
   for(int i=0;i<PN;i++){double a=i*2.399963;float rr=.5f+(i%11)*.27f;
    pbx[i]=(float)(Math.cos(a)*rr);pbz[i]=(float)(Math.sin(a)*rr);pby[i]=.15f+(i%9)*.34f;
    pph[i]=(float)a;psp[i]=.09f+(i%6)*.045f;prad[i]=dp(.9f)+(i%5)*dp(.32f);
    pcol[i]=i%4==0?0xffa8c8ff:i%4==1?0xff6fd8f4:i%4==2?0xffb8a6ff:0xffffe9c4;}
   cabP.setAntiAlias(true);glowP.setAntiAlias(true);glowP.setStyle(Paint.Style.FILL);blP.setAntiAlias(true);
   for(int i=0;i<Scene.COUNT;i++)usedBox[i]=new RectF();}
  // cached framing fit (recomputed only when size or pitch changes — never per frame cost)
  private int fitW=-1,fitH=-1;private float fitPitch=-9f,fitR=9f,fitCY=0f;
  /** Rebuild the perspective camera: orbit yaw (camera), elevation (pitch), zoom. */
  private void setupCam(int W,int H){if(W<=0||H<=0)return;if(W!=cacheW||H!=cacheH){cacheW=W;cacheH=H;grads.clear();}
   float yaw=(float)Math.toRadians(camera),pit=pitch; // pitch stored in radians (8°..62°)
   ca=(float)Math.cos(yaw);sa=(float)Math.sin(yaw);cb=(float)Math.cos(pit);sb=(float)Math.sin(pit);
   rvx=ca;rvy=0;rvz=-sa;uvx=-sa*sb;uvy=cb;uvz=-ca*sb;fwx=-sa*cb;fwy=-sb;fwz=-ca*cb;
   camf=(H*.5f)/(float)Math.tan(Math.toRadians(25));ccx=W*.5f;
   fitCamera(W,H);
   float R=Scene.clamp(fitR/zoom,3.2f,30f);
   ex=R*sa*cb;ey=0.9f+R*sb;ez=R*ca*cb;ccy=fitCY;}
  /** Auto-frame: minimal orbit radius so the whole 7 m floor disc + Top orb fit the safe area,
   *  then vertically centre that extent between the caption strip and the gesture hint. */
  private void fitCamera(int W,int H){if(W==fitW&&H==fitH&&Math.abs(fitPitch-pitch)<1e-4f)return;
   fitW=W;fitH=H;fitPitch=pitch;
   float padX=dp(7),padTop=dp(34),padBot=dp(22);
   float bestR=24f;
   for(float R=3.5f;R<=24f;R+=.25f){
    setEyeFor(R);
    float x0=1e9f,x1=-1e9f,y0=1e9f,y1=-1e9f;
    for(int i=0;i<32;i++){double a=i*Math.PI/16;rawProj((float)Math.cos(a)*3.55f,0,(float)Math.sin(a)*3.55f,H);if(px<x0)x0=px;if(px>x1)x1=px;if(py<y0)y0=py;if(py>y1)y1=py;}
    rawProj(0,3.5f,0.5f,H);if(py<y0)y0=py;rawProj(0,0,3.7f,H);if(py>y1)y1=py;rawProj(0,0,-3.7f,H);if(py>y1)y1=py;
    if((x1-x0)<=W-2*padX&&(y1-y0)<=H-padTop-padBot){bestR=R;fitCY=H*.5f+((padTop+H-padBot)*.5f-(y0+y1)*.5f);break;}}
   fitR=bestR;}
  private void setEyeFor(float R){ex=R*sa*cb;ey=0.9f+R*sb;ez=R*ca*cb;}
  private void rawProj(float x,float y,float z,int H){x=-x; // v0.5.3 display chirality (see project)
   float dx=x-ex,dy=y-ey,dz=z-ez;
   float zc=dx*fwx+dy*fwy+dz*fwz;float xc=dx*rvx+dy*rvy+dz*rvz,yc=dx*uvx+dy*uvy+dz*uvz;
   float zz=zc<.3f?.3f:zc;px=ccx+xc*camf/zz;py=H*.5f-yc*camf/zz;}
  @Override protected void onDraw(Canvas c){RoomView v=RoomView.this;Scene sc=v.scene;
   final int W=getWidth(),H=getHeight();if(W<=0||H<=0)return;
   long drawT0=System.nanoTime();long now=SystemClock.uptimeMillis();float t=(now%1000000L)/1000f;float dt=lastT==0?.016f:Math.min(.05f,(now-lastT)/1000f);lastT=now;
   boolean anim=v.animAllowed(),pbr=v.filament.healthy()&&v.tex.getAlpha()>.01f;
   setupCam(W,H);
   // ---- 1. backdrop: deep gradient, halo, soft vignette
   p.setStyle(Paint.Style.FILL);p.setShader(lin(1,0,0,0,H,0xff111f3c,0xff05070f));c.drawRect(0,0,W,H,p);
   p.setShader(rad(2,ccx,ccy*.94f,Math.max(W,H)*.72f,0x404d7cff,0x00000000));c.drawRect(0,0,W,H,p);
   p.setShader(null);
   // ---- 2. captions (camera != listener, ambience, active renderer)
   p.setTypeface(TF_MEDIUM);p.setTextAlign(Paint.Align.LEFT);p.setTextSize(dp(8.5f));p.setColor(V_NOTE);
   c.drawText("HOLOGRAPHIC VIEW · CAMERA ≠ LISTENER",dp(12),dp(16),p);
   if(v.ambience){p.setColor(0xff6fd8f4);c.drawText("AMBIENCE STEERING ON",dp(12),dp(27),p);}
  String mn=v.motionNote();
  if(mn.length()>0){p.setColor(0xffffbb77);c.drawText(mn.toUpperCase(java.util.Locale.US),dp(12),dp(v.ambience?38:27),p);}
   p.setTextAlign(Paint.Align.RIGHT);p.setColor(0x99a7b6d8);p.setTextSize(dp(8));
   c.drawText(pbr?"FILAMENT PBR · LIVE 3D":"CANVAS HOLO · PERSPECTIVE",W-dp(12),dp(16),p);p.setTextAlign(Paint.Align.LEFT);
   // ---- 3. floor: perspective disc, radial sheen, grid, energy rings, corner posts
   project(0,0,0);float fcx=px,fcy=py;float fr=0;for(int i=0;i<12;i++){double a=i*Math.PI/6;project((float)Math.cos(a)*3.45f,0,(float)Math.sin(a)*3.45f);fr=Math.max(fr,(float)Math.hypot(px-fcx,py-fcy));}
   floorPath.rewind();for(int i=0;i<=56;i++){double a=i*2*Math.PI/56;project((float)Math.cos(a)*3.5f,0,(float)Math.sin(a)*3.5f);if(i==0)floorPath.moveTo(px,py);else floorPath.lineTo(px,py);}floorPath.close();
   p.setColor(0xcc0a1223);c.drawPath(floorPath,p);
   p.setShader(rad(3,fcx,fcy,Math.max(dp(24),fr),0x553d68d8,0x00000000));c.drawPath(floorPath,p);p.setShader(null);
   for(int n=-5;n<=5;n++){float u=n*.7f;int col=n==0?0x4a7fb8ff:0x2e6aa8ff;seg(c,u,0,-3.5f,u,0,3.5f,col,dp(.7f));seg(c,-3.5f,0,u,3.5f,0,u,col,dp(.7f));}
   ring(c,.02f,3.5f,0x7fa8c8ff,dp(1.1f),false);ring(c,1.35f,3.5f,V_RING,dp(.8f),true);ring(c,3.2f,3.5f,V_RING,dp(.8f),true);ring(c,3.5f,3.5f,0x266fd8f4,dp(.7f),true);
   for(int sx:SIGN)for(int sz:SIGN)seg(c,sx*3.5f,0,sz*3.5f,sx*3.5f,3.5f,sz*3.5f,0x2a6aa8ff,dp(.7f));
   p.setTextAlign(Paint.Align.CENTER);p.setColor(0xff8d9bc4);p.setTextSize(dp(8));
   project(0,0,3.62f);float fpx=px,fpy=py;project(0,0,-3.62f);c.drawText("FRONT",fpx,fpy+dp(7),p);c.drawText("REAR",px,py-dp(4),p);
   // ---- 4. floor reflections under active speakers (mirror across y=0) + listener pulse rings
   if(tier<1)for(int i=0;i<8;i++){if(!sc.active(i))continue;float g=sc.gain(i);if(g<=0)continue;
    float st=strength(g);project(sc.x[i],0,sc.z[i]);float rx=px,ry=py;
    project(sc.x[i],-0.9f,sc.z[i]);int col=COLORS[i];
    reflPath.rewind();reflPath.moveTo(rx,ry);reflPath.lineTo(px,py);
    beamP.setStyle(Paint.Style.STROKE);beamP.setStrokeCap(Paint.Cap.ROUND);beamP.setStrokeWidth(dp(3.2f+3.2f*st));
    beamP.setShader(lin(4,rx,ry,px,py,(int)(90*st)<<24|(col&0xffffff),0x00000000));
    c.drawPath(reflPath,beamP);beamP.setShader(null);beamP.setPathEffect(null);}
   if(anim){for(int k=0;k<2;k++){float ph=((t*.55f+k*.5f)%1f);float rr=.35f+ph*2.4f;int al=(int)(90*(1-ph));project(sc.x[Scene.LISTENER],.03f,sc.z[Scene.LISTENER]);float lx0=px,ly0=py;ringPath.rewind();
     for(int n=0;n<=40;n++){double a=n*2*Math.PI/40;project(sc.x[Scene.LISTENER]+(float)Math.cos(a)*rr,.03f,sc.z[Scene.LISTENER]+(float)Math.sin(a)*rr);if(n==0)ringPath.moveTo(px,py);else ringPath.lineTo(px,py);}
     p.setColor((al<<24)|0x9ab4ff);p.setStrokeWidth(dp(1));p.setStyle(Paint.Style.STROKE);c.drawPath(ringPath,p);p.setStyle(Paint.Style.FILL);}}
   // ---- 5. heading cone on the floor (world-lock cue, ±35°)
   arcPath.rewind();boolean first=true;for(int n=-7;n<=7;n++){double a=Math.toRadians(sc.facing+v.headYawDeg+n*5);
    project(sc.x[Scene.LISTENER]+(float)Math.sin(a)*.72f,.02f,sc.z[Scene.LISTENER]+(float)Math.cos(a)*.72f);
    if(first){arcPath.moveTo(px,py);first=false;}else arcPath.lineTo(px,py);}
   p.setColor(0x8a9ad9ff);p.setStrokeWidth(dp(1.3f));p.setStyle(Paint.Style.STROKE);c.drawPath(arcPath,p);p.setStyle(Paint.Style.FILL);
   // ---- 6. rear dust motes (behind the listener plane)
   project(sc.x[Scene.LISTENER],sc.y[Scene.LISTENER],sc.z[Scene.LISTENER]);float lnx=px,lny=py,lnz=pz;
   float tt=anim?t:2f;
   for(int i=0;i<PN;i++){if(tier>=2){if(i%3!=0)continue;}else if(tier==1&&(i&1)!=0)continue;float wx=pbx[i]*(float)Math.cos(tt*psp[i]+pph[i]),wz=pbz[i]*(float)Math.sin(tt*psp[i]+pph[i]),wy=pby[i]+(float)Math.sin(tt*.7f+pph[i]*1.7f)*.22f;
    project(wx,wy,wz);if(pz>=lnz)continue;
    float tw=.35f+.30f*(float)Math.sin(tt*1.6f+pph[i]*2.3f);if(tw<.05f)tw=.05f;float fog=Scene.clamp(1.05f-(pz-4f)*.045f,.25f,1f);
    drawMote(c,pcol[i],tw*fog,prad[i]);}
   // ---- 7. gain-bound flowing beams speaker -> listener (glow pass + gradient + dash flow + wave packet)
   float phase=anim?(t*52f)%340f:0;
   int nOrder=sortDepth(sc);
   for(int oi=0;oi<nOrder;oi++){int i=depthOrder[oi];if(i==Scene.LISTENER||!sc.active(i))continue;float g=sc.gain(i);if(g<=0)continue;
    float st=strength(g);project(sc.x[i],sc.y[i],sc.z[i]);float ax=px,ay=py,az=pz;float fog=Scene.clamp(1.08f-(az-5f)*.05f,.3f,1f);
    int col=COLORS[i];float mx=(ax+lnx)/2f,my=(ay+lny)/2f-dp(8)-dp(7)*st;
    beamPath.rewind();beamPath.moveTo(ax,ay);beamPath.quadTo(mx,my,lnx,lny);beamP.setStyle(Paint.Style.STROKE);beamP.setStrokeCap(Paint.Cap.ROUND);
    // wide soft glow (adaptive tier keeps the crisp beam below)
    if(tier<1){beamP.setShader(lin(5,ax,ay,lnx,lny,(int)(60*fog*st+26)<<24|(col&0xffffff),0x00000000));
     beamP.setStrokeWidth(dp(4.5f+3.5f*st));beamP.setPathEffect(null);c.drawPath(beamPath,beamP);}
    // crisp beam
    beamP.setShader(lin(6,ax,ay,lnx,lny,(int)(140*fog*st+40)<<24|(col&0xffffff),(int)(30*st)<<24|(col&0xffffff)));
    beamP.setStrokeWidth(dp(1.4f+1.7f*st));
    if(anim&&tier<2)beamP.setPathEffect(dashFor(-phase));else beamP.setPathEffect(null);
    c.drawPath(beamPath,beamP);beamP.setShader(null);beamP.setPathEffect(null);
    // travelling wave packet (matrix-driven shader: one allocation per speaker per process)
    if(anim&&tier<2){float u=(t*.55f+i*.13f)%1f;float m=1-u;float qx=m*m*ax+2*m*u*mx+u*u*lnx,qy=m*m*ay+2*m*u*my+u*u*lny;
     packet(c,qx,qy,dp(6+5*st),i,col);}}
   // ---- 8. floor selection pulse for the selected item
   if(selected>=0&&selected<Scene.COUNT&&(selected!=Scene.TOP||sc.movie())){float rr=dp(10)+dp(3.2f)*(anim?(float)Math.sin(t*3.4f):0);
    project(sc.x[selected],.025f,sc.z[selected]);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.1f));p.setColor(0x99b8a5f0);c.drawCircle(px,py,rr,p);p.setColor(0x55b8a5f0);c.drawCircle(px,py,rr+dp(3),p);p.setStyle(Paint.Style.FILL);}
   // ---- 9. objects, depth sorted far->near (selected always last)
   int dn=0;for(int i=0;i<Scene.COUNT;i++)if((i!=Scene.TOP||sc.movie()))drawIdx[dn++]=i;
   for(int a=1;a<dn;a++){int key=drawIdx[a];float kd=depth(sc.x[key],sc.z[key]);int b=a-1;
    while(b>=0&&depth(sc.x[drawIdx[b]],sc.z[drawIdx[b]])>kd){drawIdx[b+1]=drawIdx[b];b--;}drawIdx[b+1]=key;}
   if(selected>=0&&selected<Scene.COUNT&&(selected!=Scene.TOP||sc.movie())){int pos=-1;for(int a=0;a<dn;a++)if(drawIdx[a]==selected){pos=a;break;}
    if(pos>=0){for(int a=pos;a<dn-1;a++)drawIdx[a]=drawIdx[a+1];drawIdx[dn-1]=selected;}}
   projectAll();
   for(int oi=0;oi<dn;oi++){int i=drawIdx[oi];
    project(sc.x[i],sc.y[i],sc.z[i]);float atz=pz;project(sc.x[i],0,sc.z[i]);float flx=px,fly=py;
    projected[i][2]=depth(sc.x[i],sc.z[i]);
    float atx=projected[i][0],aty=projected[i][1];   // already separated by separateMarkers()
    boolean active=i==Scene.LISTENER||(sc.active(i)&&sc.gain(i)>0);int col=COLORS[i];
    float fog=Scene.clamp(1.1f-(atz-5f)*.05f,.35f,1f);
    float st=i==Scene.LISTENER?1f:active?strength(sc.gain(i)):0f;
    // shadow disc + coloured floor ring
    p.setStyle(Paint.Style.FILL);p.setColor(0x99000000);p.setAlpha((int)(120*fog));c.drawOval(flx-dp(9),fly-dp(2.6f),flx+dp(9),fly+dp(2.6f),p);
    p.setColor(col);p.setAlpha(active?(int)(120*fog):40);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(.8f));c.drawOval(flx-dp(11),fly-dp(3.1f),flx+dp(11),fly+dp(3.1f),p);
    // stem
    p.setColor(col);p.setAlpha(active?(int)(130*fog):(int)(40*fog));p.setStrokeWidth(dp(.9f));p.setPathEffect(StemDash);c.drawLine(atx,aty,flx,fly,p);p.setPathEffect(null);p.setStyle(Paint.Style.FILL);
    // luminous halo behind the marker (gain-driven)
    if(active&&st>0&&tier<1){float hr=dp(12)+dp(13)*st;glowP.setShader(rad(20,atx,aty,hr,tint(col,(int)(86*st*fog)),tint(col,0)));c.drawCircle(atx,aty,hr,glowP);glowP.setShader(null);}
    float radius=dp(i==Scene.LISTENER?8.5f:6.6f);
    if(i==Scene.LISTENER){
     p.setColor(col);p.setAlpha(active?255:75);
     p.setShader(rad(21,atx-radius*.35f,aty-radius*.35f,radius*1.9f,0xffffffff,0xffb9a4f5));c.drawCircle(atx,aty,radius,p);p.setShader(null);p.setAlpha(255);
     double facing=Math.toRadians(sc.facing+v.headYawDeg);project(sc.x[i]+(float)Math.sin(facing)*.55f,sc.y[i],sc.z[i]+(float)Math.cos(facing)*.55f);
     p.setColor(0xff17131f);p.setStrokeWidth(dp(3));c.drawLine(atx,aty,px,py,p);p.setColor(0xffe6ddff);p.setStrokeWidth(dp(2));c.drawLine(atx,aty,px,py,p);
     p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.1f));p.setColor(0x8ac9b2f5);c.drawCircle(atx,aty,radius+dp(4),p);
     if(anim){float pr=radius+dp(6)+dp(5)*((t*.8f)%1f);p.setColor((int)(120*(1-((t*.8f)%1f)))<<24|0xb8a5f0);c.drawCircle(atx,aty,pr,p);}
     p.setStyle(Paint.Style.FILL);
    }else if(sc.y[i]>=2f){
     // elevated Top orb: gradient sphere, specular, orbit arcs
     p.setColor(col);p.setAlpha(active?255:70);
     p.setShader(rad(22,atx-radius*.35f,aty-radius*.4f,radius*1.9f,tint(col,255),tint(col,40)));
     c.drawCircle(atx,aty,radius,p);p.setShader(null);p.setAlpha(255);
     if(active){glowP.setShader(rad(23,atx,aty,radius*dp(3.4f),tint(col,(int)(90*fog+30)),tint(col,0)));c.drawCircle(atx,aty,radius*dp(3.4f),glowP);glowP.setShader(null);}
     p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(.9f));p.setColor(tint(col,active?150:60));c.drawCircle(atx,aty,radius+dp(3.5f),p);
     if(anim){float orb=((t*.5f)%1f)*dp(7);p.setColor(tint(col,(int)(110*(1-orb/dp(7)))));c.drawCircle(atx,aty,radius+dp(3.5f)+orb,p);}
     p.setStyle(Paint.Style.FILL);
    }else{
     float w=(i==5?dp(15.5f):dp(11.5f))*(1f+.12f*st),h=(i==5?dp(12.5f):dp(18f))*(1f+.10f*st);
     p.setAlpha(active?255:80);
     cabP.setShader(lin(24,atx-w/2,aty-h/2,atx+w/2,aty+h/2,mixc(0xff141c30,col,active?.12f+.42f*st:.06f),0xff0c1220));
     c.drawRoundRect(atx-w/2,aty-h/2,atx+w/2,aty+h/2,dp(3),dp(3),cabP);cabP.setShader(null);
     p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(.8f));p.setColor(tint(col,active?200:90));c.drawRoundRect(atx-w/2,aty-h/2,atx+w/2,aty+h/2,dp(3),dp(3),p);
     p.setStyle(Paint.Style.FILL);p.setAlpha(active?255:90);
     float cone=dp(3.6f)+dp(1.4f)*st;p.setShader(rad(25,atx,aty,cone,0xffffffff,tint(col,110)));c.drawCircle(atx,aty,cone,p);p.setShader(null);
     p.setColor(0xff17131f);c.drawCircle(atx,aty,dp(1.2f),p);p.setAlpha(255);
    }
    if(i==selected){float rp=dp(4.5f)+dp(1.7f)*(anim?(float)Math.sin(t*4.2f):0);
     p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.6f));p.setColor(0xfff1f2f7);c.drawCircle(atx,aty,radius+rp,p);
     p.setStrokeWidth(dp(1));p.setColor(0x88b8a5f0);c.drawCircle(atx,aty,radius+rp+dp(2.8f),p);p.setStyle(Paint.Style.FILL);}
   }
   // ---- 10. front dust motes + pooled tap bursts (screen space, gravity, fade)
   for(int i=0;i<PN;i++){if(tier>=2){if(i%3!=0)continue;}else if(tier==1&&(i&1)!=0)continue;float wx=pbx[i]*(float)Math.cos(tt*psp[i]+pph[i]),wz=pbz[i]*(float)Math.sin(tt*psp[i]+pph[i]),wy=pby[i]+(float)Math.sin(tt*.7f+pph[i]*1.7f)*.22f;
    project(wx,wy,wz);if(pz<lnz)continue;
    float tw=.35f+.30f*(float)Math.sin(tt*1.6f+pph[i]*2.3f);if(tw<.05f)tw=.05f;float fog=Scene.clamp(1.1f-(pz-4f)*.045f,.25f,1f);
    drawMote(c,pcol[i],tw*fog,prad[i]*1.15f);}
   if(anim)for(int i=0;i<BMAX;i++){if(bl[i]<=0)continue;bl[i]-=dt;float u=bl[i]/.55f;if(u<=0)continue;
    bx[i]+=bvx[i]*dt;by[i]+=bvy[i]*dt;bvy[i]+=90f*dt;bvx[i]*=.985f;
    p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(tint(bcol[i],(int)(200*u)));c.drawCircle(bx[i],by[i],dp(1.6f)*u+dp(.5f),p);}
   // selection-change sparkle (tap anywhere / slider select)
   if(selected!=lastSel){if(lastSel!=-1&&anim&&selected>=0&&selected<Scene.COUNT)spawnBurst(projected[selected][0],projected[selected][1],COLORS[selected],10);lastSel=selected;}
   // ---- 11. live level silhouette (sum of audible gains) along the front edge
   float lvl=0;for(int i=0;i<8;i++)if(sc.active(i))lvl+=sc.gain(i);lvl=Scene.clamp(lvl,0,1.6f);
   float amp=dp(1.5f)+dp(11)*Math.min(1f,lvl/1.4f);
   silPath.rewind();int SW=tier>=2?24:40;for(int i=0;i<=SW;i++){float u=i/(float)SW,xx=dp(16)+u*(W-dp(32));float env=(float)Math.sin(u*Math.PI);
    float ph=anim?(t*3.2f+u*7f):u*7f;float yy=H-dp(21)-env*amp*(.55f+.45f*(float)Math.sin(ph*3.1f+Math.sin(ph)*1.4f));if(i==0)silPath.moveTo(xx,yy);else silPath.lineTo(xx,yy);}
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.2f));p.setColor(0x7a5fd4f4);c.drawPath(silPath,p);p.setStyle(Paint.Style.FILL);
   // ---- 12. labels: glass chips, short names, leader lines, collision avoiding
   int usedCount=0;
   p.setTypeface(TF_MEDIUM);p.setTextSize(dp(10));p.setShadowLayer(dp(2.4f),0,dp(.8f),0xe6000000);
   for(int pass=0;pass<4;pass++)for(int oi=0;oi<nOrder;oi++){int i=depthOrder[oi];
    int key=i==selected?0:i==Scene.LISTENER?1:sc.active(i)?2:3;if(key!=pass)continue;
    if(i==Scene.TOP&&!sc.movie())continue;if(usedCount>=Scene.COUNT)break;
    String text=label(i);float tw=p.measureText(text),th=dp(15),x=projected[i][0],y=projected[i][1];
    float cost=Float.MAX_VALUE;boolean found=false;
    float minX=dp(4)+tw/2+dp(4),maxX=W-dp(4)-tw/2-dp(4),minY=dp(33),maxY=H-dp(30);
    for(int k=0;k<8;k++){
     float ox=k==2?tw/2+dp(15):k==3?-tw/2-dp(15):k==4?tw/2+dp(11):k==5?-tw/2-dp(11):0f;
     float oy=k==0?-dp(16):k==1?dp(17):k==2||k==3?0f:k==4||k==5?dp(13):k==6?-dp(30):dp(31);
     float bx0=Math.max(minX,Math.min(maxX,x+ox)),by0=Math.max(minY,Math.min(maxY,y+oy));
     scratch.set(bx0-tw/2-dp(4),by0-th/2,bx0+tw/2+dp(4),by0+th/2);
     float score=Math.abs(ox)*.1f+Math.abs(oy);
     for(int u=0;u<usedCount;u++)if(RectF.intersects(scratch,usedBox[u]))score+=1000;
     for(int j=0;j<Scene.COUNT;j++)if(j!=i&&scratch.intersects(projected[j][0]-dp(8),projected[j][1]-dp(8),projected[j][0]+dp(8),projected[j][1]+dp(8)))score+=400;
     if(score<cost){cost=score;best.set(scratch);found=true;}}
    if(found){RectF box=usedBox[usedCount++];box.set(best);
     boolean on=i==Scene.LISTENER||(sc.active(i)&&sc.gain(i)>0);
     // leader line from anchor to nearest box edge + anchor dot
     float cx0=Math.max(box.left,Math.min(box.right,x)),cy0=Math.max(box.top,Math.min(box.bottom,y));
     p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(.8f));p.setColor(tint(COLORS[i],on?170:70));p.setPathEffect(null);
     c.drawLine(x,y,cx0,cy0,p);p.setStyle(Paint.Style.FILL);p.setColor(tint(COLORS[i],on?230:110));c.drawCircle(x,y,dp(1.7f),p);
     // glass chip
     boxPath.rewind();boxPath.addRoundRect(box,dp(5),dp(5),Path.Direction.CW);
     blP.setColor(i==selected?0xf0131d33:on?0xd80d1526:0x9a0a1120);c.drawPath(boxPath,blP);
     p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(i==selected?dp(1.1f):dp(.7f));p.setColor(tint(COLORS[i],i==selected?230:on?130:55));c.drawPath(boxPath,p);p.setStyle(Paint.Style.FILL);
     p.setColor(i==selected?0xffffffff:on?0xfff1f4fb:0xff9aa4c0);p.setTextAlign(Paint.Align.CENTER);
     c.drawText(text,box.centerX(),box.centerY()+dp(3.4f),p);}}
   p.clearShadowLayer();
   // ---- 13. gesture hint + vignette
   p.setTextAlign(Paint.Align.CENTER);p.setColor(0xff6f7aa3);p.setTextSize(dp(7.5f));
   c.drawText("Drag: position · two fingers: height · empty space: camera · pinch: zoom · double-tap: reset",W/2f,H-dp(7),p);
   p.setShader(rad(26,ccx,ccy,Math.max(W,H)*.78f,0x00000000,0x66000000));c.drawRect(0,0,W,H,p);p.setShader(null);
   tune(anim,(System.nanoTime()-drawT0)/1e6f);
  }
  /** v0.5.3 adaptive quality: lowers particle/glow workload only when measured frame time needs it and restores it when headroom returns. FPS is never reduced. */
  private void tune(boolean anim,float ms){if(!anim||ms>200f)return;if(++warmup<10)return;emaMs=emaMs*.9f+ms*.1f;
   long now=SystemClock.uptimeMillis();if(now-lastTierChange<650)return;
   if(emaMs>12.5f&&tier<2){tier++;lastTierChange=now;calm=0;}
   else if(emaMs>8.5f&&tier<1){tier=1;lastTierChange=now;calm=0;}
   else if(tier>0&&emaMs<5.2f){if(++calm>=3){tier--;lastTierChange=now;calm=0;}}
   else calm=0;}
  /** Cached linear gradient (quantized key; misses only while the camera is moving). */
  private Shader lin(int tag,float x0,float y0,float x1,float y1,int c0,int c1){long k=gradKey(tag,x0,y0,x1,y1,0,c0,c1);Shader sh=grads.get(k);if(sh!=null)return sh;if(grads.size()>400)grads.clear();sh=new LinearGradient(x0,y0,x1,y1,c0,c1,Shader.TileMode.CLAMP);grads.put(k,sh);return sh;}
  /** Cached radial gradient. */
  private Shader rad(int tag,float cx,float cy,float r,int c0,int c1){long k=gradKey(tag,cx,cy,Math.max(1f,r),0,1,c0,c1);Shader sh=grads.get(k);if(sh!=null)return sh;if(grads.size()>400)grads.clear();sh=new RadialGradient(cx,cy,Math.max(1f,r),c0,c1,Shader.TileMode.CLAMP);grads.put(k,sh);return sh;}
  /** Travelling wave packet glow: one shader per speaker, repositioned with a local matrix (no per-frame allocation). */
  /** v0.5.4: bounds-guarded (TOP=9 is active when Virtual Top Center is ON); cache sized for all Scene.COUNT sources. */
  private void packet(Canvas c,float qx,float qy,float rr,int i,int col){if(i<0||i>=packetSh.length)return;RadialGradient g=packetSh[i];if(g==null){g=new RadialGradient(0,0,1f,0xddffffff,col&0x00ffffff|0x55000000,Shader.TileMode.CLAMP);packetSh[i]=g;}mtx.setScale(rr,rr);mtx.postTranslate(qx,qy);g.setLocalMatrix(mtx);glowP.setShader(g);c.drawCircle(qx,qy,rr,glowP);glowP.setShader(null);}
  /** Beam dash flow effect cached per integer pixel of phase (pattern repeats every dp(8)). */
  private PathDashPathEffect dashFor(float phase){int iv=Math.max(4,Math.round(dp(8f)));if(dashCache==null||dashCache.length!=iv)dashCache=new PathDashPathEffect[iv];int n=Math.round(phase)%iv;if(n<0)n+=iv;PathDashPathEffect d=dashCache[n];if(d==null){d=new PathDashPathEffect(beamDot,dp(8f),-n,PathDashPathEffect.Style.TRANSLATE);dashCache[n]=d;}return d;}
  /** Stable ascending depth order (same ordering as the old boxed Arrays.sort, without boxing). */
  private int sortDepth(Scene sc){int n=sc.movie()?10:9;for(int i=0;i<n;i++)depthOrder[i]=i;for(int a=1;a<n;a++){int key=depthOrder[a];float kd=depth(sc.x[key],sc.z[key]);int b=a-1;while(b>=0&&depth(sc.x[depthOrder[b]],sc.z[depthOrder[b]])>kd){depthOrder[b+1]=depthOrder[b];b--;}depthOrder[b+1]=key;}return n;}
  /** Release cached shaders when the surface goes away (no retained GPU resources). */
  void clearCaches(){grads.clear();if(dashCache!=null)Arrays.fill(dashCache,null);Arrays.fill(packetSh,null);cacheW=-1;}
  void burstAt(int i){if(i<0||i>=Scene.COUNT)return;spawnBurst(projected[i][0],projected[i][1],COLORS[i],10);}
  private void spawnBurst(float x,float y,int col,int n){if(!animAllowed()||x<=0||y<=0)return;
   for(int k=0;k<n;k++){int i=bnext;bnext=(bnext+1)%BMAX;double a=Math.random()*6.2832;float sp=dp(26)+ (float)Math.random()*dp(66);
    bx[i]=x;by[i]=y;bvx[i]=(float)Math.cos(a)*sp;bvy[i]=(float)Math.sin(a)*sp-dp(10);bl[i]=.55f;bcol[i]=k%2==0?col:0xffffffff;}}
  private int mixc(int a,int b,float u){u=Scene.clamp(u,0f,1f);int ar=a>>16&255,ag=a>>8&255,ab=a&255,br=b>>16&255,bg=b>>8&255,bb=b&255;return 0xff000000|((int)(ar+(br-ar)*u)<<16)|((int)(ag+(bg-ag)*u)<<8)|(int)(ab+(bb-ab)*u);}
  private float strength(float g){float db=20f*(float)Math.log10(Math.max(1e-4f,g));return Scene.clamp(.22f+.78f*(float)Math.pow(10,db/40f),0f,1f);}
  private void drawMote(Canvas c,int col,float a,float rad){if(pz<.3f)return;int al=(int)(a*255);if(al<=4)return;
   p.setStyle(Paint.Style.FILL);p.setShader(null);p.setColor(tint(col,al/4));c.drawCircle(px,py,rad*2f,p);p.setColor(tint(col,al));c.drawCircle(px,py,rad,p);}
  /** Perspective projection of a world point -> (px,py) screen and pz depth (metres in front of the camera). */
  private void project(float x,float y,float z){x=-x; // v0.5.3 DISPLAY-ONLY chirality fix: Scene/DSP use -x = listener LEFT
   float dx=x-ex,dy=y-ey,dz=z-ez;
   float zc=dx*fwx+dy*fwy+dz*fwz;float xc=dx*rvx+dy*rvy+dz*rvz,yc=dx*uvx+dy*uvy+dz*uvz;
   pz=zc;float zz=zc<.3f?.3f:zc;px=ccx+xc*camf/zz;py=ccy-yc*camf/zz;}
  /** Depth along the view axis (used only for painter's-order sorting). */
  private float depth(float x,float z){double a=Math.toRadians(camera);return (float)(-x*Math.sin(a)+z*Math.cos(a));} // matches mirrored projection
  private void seg(Canvas c,float x,float y,float z,float xx,float yy,float zz,int col,float width){project(x,y,z);float ax=px,ay=py;project(xx,yy,zz);
   p.setColor(col);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);p.setPathEffect(null);c.drawLine(ax,ay,px,py,p);p.setStyle(Paint.Style.FILL);}
  private final DashPathEffect StemDash=new DashPathEffect(new float[]{2.5f,4f},0);
  private void ring(Canvas c,float y,float radius,int color,float width,boolean dash){ringPath.rewind();
   for(int i=0;i<=64;i++){double a=i*2*Math.PI/64;project((float)Math.cos(a)*radius,y,(float)Math.sin(a)*radius);
    if(i==0)ringPath.moveTo(px,py);else ringPath.lineTo(px,py);}
   p.setColor(color);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);p.setPathEffect(dash?RING_DASH:null);
   c.drawPath(ringPath,p);p.setPathEffect(null);p.setStyle(Paint.Style.FILL);}
  void projectAll(){int W=getWidth(),H=getHeight();if(W>0&&H>0)setupCam(W,H);for(int i=0;i<Scene.COUNT;i++){project(scene.x[i],scene.y[i],scene.z[i]);projected[i][0]=px;projected[i][1]=py;projected[i][2]=depth(scene.x[i],scene.z[i]);}separateMarkers();}
  /** v0.5.5 (owner request 2026-12-24, item 3): two objects can sit on exactly the same point. In the
   *  5.1-style and 7.1-style layouts "Center mid" and "Bass bus" both do, at (0, 1.3, 1.2), so their
   *  markers were drawn on top of each other - one dot for two speakers, neither of which could be told
   *  apart or grabbed on its own. This is visible in the owner's own screenshot as "BB" over "C".
   *  Lowering the Bass bus was tried first and REVERTED: it moved the renderer fingerprint (measured: a
   *  one-ULP gain change, 8.9e-8, inaudible but bit-visible) and it broke the repository's own MovieTest,
   *  which pins every cinema speaker to ear height. So the scene model and the audio are left exactly as
   *  they were and the SEPARATION HAPPENS ONLY ON SCREEN: any two markers that land on top of each other
   *  are nudged apart in projected space, and the nudged position is what is drawn, what is hit-tested and
   *  where the label goes. The saved room, the positions the sliders show and the audio are untouched. */
  private void separateMarkers(){float gap=dp(15);
   for(int i=0;i<Scene.COUNT;i++){if(i==Scene.TOP&&!scene.movie())continue;
    for(int j=0;j<i;j++){if(j==Scene.TOP&&!scene.movie())continue;
     float dx=projected[i][0]-projected[j][0],dy=projected[i][1]-projected[j][1],d=(float)Math.hypot(dx,dy);
     if(d<gap){if(d<.01f){dx=0;dy=-1;d=1;}
      float push=(gap-d)*.5f+dp(1.5f);
      projected[i][0]+=dx/d*push;projected[i][1]+=dy/d*push;
      projected[j][0]-=dx/d*push;projected[j][1]-=dy/d*push;}}}}
 }
 /** Marker codes drawn next to each speaker. DISPLAY ONLY: no position, level, routing or
  * audio value is read from or written to this function.
  * Fixed 2026-12-24 (finding 1.4 in agents/11-findings-verified.md): in the 5.1-style layout the two
  * UNUSED objects were drawn as "SL"/"SR" - the codes that mean Side Left / Side Right in 7.1-style -
  * while the real surround speakers were drawn as "BL"/"BR", the codes for Back Left / Back Right.
  * The picture therefore named the wrong speakers. Now: unused objects are "UL"/"UR", and the 5.1
  * surrounds are "SL"/"SR", which is the standard 5.1 notation and is unambiguous inside that layout.
  * Still true, and deliberate: "SL"/"SR" mean Surround Left/Right in 5.1-style and Side Left/Right in
  * 7.1-style. No code can be made unique across both layouts without leaving the standard notation;
  * the owner may prefer different codes. NOTE: source/tests/verify-package.py pins the exact text of
  * the "Top Center"->"TC", "Bass bus"->"BB" and "You"->"YOU" cases and the method signature, so those
  * three cases and the signature must stay byte-identical. */
 static String shortLabel(String n){if(n==null)return "";switch(n){case "Top Center":return "TC";case "Center mid":return "C";case "Front Left":return "FL";case "Front Right":return "FR";case "Back Left":return "BL";case "Back Right":return "BR";case "Side Left":return "SL";case "Side Right":return "SR";case "Bass bus":return "BB";case "You":return "YOU";case "Unused L":return "UL";case "Unused R":return "UR";case "Surround Left":return "SL";case "Surround Right":return "SR";default:return n;}}
 /** Short marker codes (v0.5.2): display-only; Scene positions/channel mapping untouched. */
 private String label(int i){return shortLabel(scene.name(i));}
 private static int tint(int col,int a){return a<<24|(col&0xffffff);}
 /** Let the activity sparkle the newly selected marker (tap-select path). */
 void burstSelection(){canvas.burstAt(selected);}
 /** Human-readable renderer state for diagnostics (which layer is showing, and why if Canvas). */
 public String rendererInfo(){return filament.healthy()&&tex.getAlpha()>.01f?"Filament PBR":"Canvas holo"+(""+filament.diag)+" · q"+canvas.tier;}
 // ================= Layer 1: Google Filament PBR (shown only after a verified frame) =================
 private final class FilamentLayer{
  private Engine engine;private UiHelper ui;private Renderer renderer;private com.google.android.filament.Scene filScene;private com.google.android.filament.View view;private Camera cam;private SwapChain swap;
  private AssetLoader loader;private UbershaderProvider uber;private FilamentAsset asset;private ResourceLoader resLoader;private FilamentInstance instance;
  private TransformManager tf;private RenderableManager rm;private LightManager lm;private EntityManager em;
  private final int[] ents=new int[8];              // speaker cabinet entities
  private final int[] beamEnts=new int[8];          // beam entities
  private final int[] drvPrim=new int[8];           // driver primitive index within each cabinet
  private final MaterialInstance[] drvMat=new MaterialInstance[8];  // gltfio instance material per driver
  private final MaterialInstance[] beamMat=new MaterialInstance[8]; // gltfio instance material per beam
  private MaterialInstance selMat,orbMat,noseMat;
  // FIX v0.5.0b: only poke material parameters that really exist with the expected type.
  // Filament logs/panics natively on an unknown parameter name or a type mismatch.
  private boolean beamBaseOk,beamEmisOk,drvEmisOk,orbEmisOk,selEmisOk;
  private int selRing=-1,orbEnt=-1,listenerEnt=-1,noseEnt=-1;
  private final float[] mT=new float[16];
  private long lastFrameNs=0;private int lastVw=-1,lastVh=-1;private float lastAspect=-1f,lastOrb=-1f,lastSel=-1f;private final float[] lastBeam=new float[8],lastDrv=new float[8];
  private volatile boolean ready=false,healthy=false,paused=false,inFrame=false;
  volatile String diag="";
  private int frameCount=0;
  boolean healthy(){return healthy;}
  void resume(){paused=false;}
  void pause(){paused=true;}
  // ---- lifecycle (UI thread) ----
  void start(){if(ready||engine!=null)return;try{
   Filament.init();Gltfio.init();engine=Engine.create();if(engine==null){fail();return;}
   em=engine.getEntityManager();
   ui=new UiHelper();renderer=engine.createRenderer();filScene=engine.createScene();view=engine.createView();cam=engine.createCamera(em.create());
   ui.setRenderCallback(new UiHelper.RendererCallback(){
    // FIX v0.5.0b (launch crash): these callbacks run from the TextureView's surface listener.
    // They must never touch a null/partial engine: if Filament setup fails we tear the layer
    // down (fail()) instead of leaving a live UiHelper attached to a dead engine.
    public void onNativeWindowChanged(Surface s){if(!ready||engine==null||ui==null||s==null)return;try{if(swap!=null){engine.destroySwapChain(swap);swap=null;}swap=engine.createSwapChain(s,ui.getSwapChainFlags());lastVw=-1;requestFrame();}catch(Throwable ignored){}}
    public void onDetachedFromSurface(){if(engine==null)return;try{if(swap!=null){engine.destroySwapChain(swap);swap=null;}}catch(Throwable ignored){}
     // FIX v0.5.0: a lost surface must also clear the health latch; otherwise a re-attached
     // TextureView would stay fully opaque over a dead swap chain (the black-region failure).
     healthy=false;frameCount=0;lastVw=-1;tex.setAlpha(0f);}
    public void onResized(int w,int h){if(!ready||w<=0||h<=0||ui==null||view==null)return;ui.setDesiredSize(w,h);try{view.setViewport(new Viewport(0,0,w,h));}catch(Throwable ignored){}}});
   // lighting: a cool key sun with shadows + a strong violet-blue rim fill + an indirect
   // "holographic dome" so the room interior is clearly readable (never a pure-black frame)
   // while staying cinematic. (Filament 1.51.0 has no hemisphere light type; indirect + fill cover it.)
   lm=engine.getLightManager();
   LightManager.ShadowOptions so=new LightManager.ShadowOptions();so.mapSize=1024;so.shadowCascades=4;so.stable=true;so.normalBias=.02f;
   int sunEnt=em.create();new LightManager.Builder(LightManager.Type.SUN).direction(-.45f,-.80f,-.40f).intensity(6.5e4f).color(1f,.96f,.92f).castShadows(true).shadowOptions(so).build(engine,sunEnt);filScene.addEntity(sunEnt);
   // soft cool fill (no shadows) to lift the room so nothing renders near-black
   int fillEnt=em.create();new LightManager.Builder(LightManager.Type.DIRECTIONAL).direction(.55f,-.35f,.55f).intensity(3.2e4f).color(.42f,.55f,.95f).castShadows(false).build(engine,fillEnt);filScene.addEntity(fillEnt);
   // faint violet counter-fill from behind for rim separation on cabinets
   int rimEnt=em.create();new LightManager.Builder(LightManager.Type.DIRECTIONAL).direction(.1f,-.2f,-1f).intensity(1.6e4f).color(.55f,.42f,.95f).castShadows(false).build(engine,rimEnt);filScene.addEntity(rimEnt);
   IndirectLight inl=new IndirectLight.Builder().irradiance(3,new float[]{.30f,.34f,.52f, .26f,.30f,.46f, .34f,.38f,.58f, 0,0,0, 0,0,0, 0,0,0, 0,0,0, 0,0,0, 0,0,0}).intensity(2.6e4f).rotation(new float[]{0f,0f,0f,1f}).build(engine);
   filScene.setIndirectLight(inl);
   Skybox sky=new Skybox.Builder().color(.010f,.014f,.028f,1f).build(engine);
   filScene.setSkybox(sky);
   Renderer.ClearOptions co=new Renderer.ClearOptions();co.clearColor=new float[]{.010f,.014f,.028f,1f};co.clear=true;co.discard=true;
   renderer.setClearOptions(co);
   view.setScene(filScene);view.setCamera(cam);view.setAntiAliasing(com.google.android.filament.View.AntiAliasing.FXAA);view.setToneMapping(com.google.android.filament.View.ToneMapping.ACES);
   // scene geometry
   tf=engine.getTransformManager();rm=engine.getRenderableManager();
   uber=new UbershaderProvider(engine);loader=new AssetLoader(engine,uber,em);
   byte[] glb;try(InputStream is=getContext().getAssets().open("room.glb")){ByteArrayOutputStream bos=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=is.read(buf))>0)bos.write(buf,0,n);glb=bos.toByteArray();}catch(Exception e){fail();return;}
   // FIX v0.5.0b: gltfio's JNI accesses the buffer with GetDirectBufferAddress; a heap
   // ByteBuffer.wrap() gives it a NULL pointer. Copy into a direct buffer.
   ByteBuffer direct=ByteBuffer.allocateDirect(glb.length);direct.put(glb);direct.flip();
   asset=loader.createAsset(direct);if(asset==null){fail();return;}
   resLoader=new ResourceLoader(engine);resLoader.loadResources(asset);
   for(int r:asset.getEntities())filScene.addEntity(r);
   // FIX v0.5.0: gltfio material instances come from the asset instance
   // (FilamentInstance.getMaterialInstances(), ordered like room.glb's material array), not
   // from RenderableManager.getMaterialInstanceAt(), which returns the shared default slot.
   // room.glb material order (tools/make_room_glb.py, 27 entries): 0 floor, 1 grid, 2 ring_hi,
   // 3 ring, 4 wall, 5 cab, 6 cab_dark, 7 listener, 8 nose, 9 orb, 10 selring,
   // 11..18 drv0..7, 19..26 beam0..7.
   MaterialInstance[] instMats=new MaterialInstance[0];
   Map<String,MaterialInstance> byName=new HashMap<>();
   try{instance=asset.getInstance();if(instance!=null){MaterialInstance[] mis=instance.getMaterialInstances();
    if(mis!=null){instMats=mis;for(MaterialInstance mi:mis){try{String nm=mi.getName();if(nm!=null)byName.put(nm,mi);}catch(Throwable ignored){}}}}}
   catch(Throwable ignored){}
   final MaterialInstance[] instMatsF=instMats;
   java.util.function.IntFunction<MaterialInstance> instAt=idx->(idx>=0&&idx<instMatsF.length)?instMatsF[idx]:null;
   // bind named entities
   listenerEnt=asset.getFirstEntityByName("listener");noseEnt=asset.getFirstEntityByName("nose");
   orbEnt=asset.getFirstEntityByName("orb9");selRing=asset.getFirstEntityByName("selring");
   // FIX v0.5.0b: RenderableManager/TransformManager take EntityInstance indices (getInstance),
   // not raw Entity ids. Passing the entity id indexed native arrays out of range -> UB/abort.
   for(int i=0;i<8;i++){int[] eq=asset.getEntitiesByPrefix("cab"+i);ents[i]=eq.length>0?eq[0]:0;drvPrim[i]=2; // body, plate, drivers
    int ri=ents[i]!=0?rm.getInstance(ents[i]):0;
    if(ri!=0){for(int prim=0;prim<rm.getPrimitiveCount(ri);prim++){MaterialInstance mi=rm.getMaterialInstanceAt(ri,prim);
      if(mi!=null&&mi.getName()!=null&&mi.getName().startsWith("drv"+i)){drvPrim[i]=prim;break;}}}
    drvMat[i]=byName.get("drv"+i);if(drvMat[i]==null)drvMat[i]=instAt.apply(11+i);if(drvMat[i]==null&&ri!=0)drvMat[i]=rm.getMaterialInstanceAt(ri,drvPrim[i]);}
   for(int i=0;i<8;i++){int[] eq=asset.getEntitiesByPrefix("beam"+i);beamEnts[i]=eq.length>0?eq[0]:0;
    int ri=beamEnts[i]!=0?rm.getInstance(beamEnts[i]):0;
    beamMat[i]=byName.get("beam"+i);if(beamMat[i]==null)beamMat[i]=instAt.apply(19+i);if(beamMat[i]==null&&ri!=0)beamMat[i]=rm.getMaterialInstanceAt(ri,0);}
   selMat=byName.get("selring");if(selMat==null)selMat=instAt.apply(10);if(selMat==null&&selRing!=0){int ri=rm.getInstance(selRing);if(ri!=0)selMat=rm.getMaterialInstanceAt(ri,0);}
   orbMat=byName.get("orb");if(orbMat==null)orbMat=instAt.apply(9);
   noseMat=byName.get("nose");if(noseMat==null)noseMat=instAt.apply(8);
   // FIX v0.5.0b: resolve which parameters can be animated safely.
   beamBaseOk=canSet(beamMat[0],"baseColorFactor",com.google.android.filament.Material.Parameter.Type.FLOAT4);
   beamEmisOk=canSet(beamMat[0],"emissiveFactor",com.google.android.filament.Material.Parameter.Type.FLOAT3);
   drvEmisOk=canSet(drvMat[0],"emissiveFactor",com.google.android.filament.Material.Parameter.Type.FLOAT3);
   orbEmisOk=canSet(orbMat,"emissiveFactor",com.google.android.filament.Material.Parameter.Type.FLOAT3);
   selEmisOk=canSet(selMat,"emissiveFactor",com.google.android.filament.Material.Parameter.Type.FLOAT3);
   healthy=false;frameCount=0;ready=true;lastFrameNs=0;lastVw=-1;lastVh=-1;lastAspect=-1;lastOrb=-1;lastSel=-1;Arrays.fill(lastBeam,-1);Arrays.fill(lastDrv,-1);
   // FIX v0.5.0b: attach the UiHelper to the TextureView LAST. Previously attachTo() ran before the
   // lighting setup; when IndirectLight.Builder.irradiance() threw (9 floats instead of 27 for
   // 3-band SH), the catch block nulled engine while the helper stayed attached to a now-sized
   // TextureView. Its first surface callback then called engine.createSwapChain(...) -> NPE on
   // the UI thread during the first layout pass -> the process died before any frame (the
   // "app killed before opening" launch crash).
   ui.setOpaque(false);ui.attachTo(tex);
   requestFrame();
  }catch(Throwable t){diag=" · start failed: "+t;fail();}}
  /** FIX v0.5.0b: tear a partially built layer down completely and stay on the canvas layer. */
  private void fail(){ready=false;healthy=false;paused=true;
   try{if(ui!=null)ui.detach();}catch(Throwable ignored){}
   try{if(asset!=null&&loader!=null)loader.destroyAsset(asset);}catch(Throwable ignored){}
   try{if(uber!=null)uber.destroy();}catch(Throwable ignored){}
   try{if(resLoader!=null)resLoader.destroy();}catch(Throwable ignored){}
   try{if(engine!=null){if(renderer!=null)engine.destroyRenderer(renderer);if(view!=null)engine.destroyView(view);if(filScene!=null)engine.destroyScene(filScene);engine.destroy();}}catch(Throwable ignored){}
   engine=null;ui=null;renderer=null;filScene=null;view=null;cam=null;swap=null;loader=null;uber=null;asset=null;resLoader=null;instance=null;
   tf=null;rm=null;lm=null;em=null;selMat=null;orbMat=null;noseMat=null;Arrays.fill(drvMat,null);Arrays.fill(beamMat,null);}
  void shutdown(){ready=false;healthy=false;paused=true;inFrame=false;
   try{if(ui!=null)ui.detach();}catch(Throwable ignored){}
   try{if(asset!=null&&loader!=null)loader.destroyAsset(asset);}catch(Throwable ignored){}
   try{if(uber!=null)uber.destroy();}catch(Throwable ignored){}
   try{if(resLoader!=null)resLoader.destroy();}catch(Throwable ignored){}
   try{if(engine!=null){if(renderer!=null)engine.destroyRenderer(renderer);if(view!=null)engine.destroyView(view);if(filScene!=null)engine.destroyScene(filScene);engine.destroy();}}catch(Throwable ignored){}
   engine=null;ui=null;renderer=null;filScene=null;view=null;cam=null;swap=null;loader=null;uber=null;asset=null;resLoader=null;instance=null;
   tf=null;rm=null;lm=null;em=null;selMat=null;orbMat=null;noseMat=null;Arrays.fill(drvMat,null);Arrays.fill(beamMat,null);
   try{tex.setAlpha(0f);}catch(Throwable ignored){}}
  // ---- per-frame update + render (UI thread only, never re-entrant) ----
  void frame(){if(!ready||paused||inFrame||swap==null||engine==null||ui==null)return;
   if(!ui.isReadyToRender())return;
   long now=System.nanoTime();if(now-lastFrameNs<4_000_000L)return; // at most one Filament frame per vsync
   lastFrameNs=now;
   inFrame=true;
   try{
    Scene sc=RoomView.this.scene;
    // viewport sync: keep the viewport matched to the real TextureView size even if
    // onResized was missed/stale (a zero viewport would render nothing).
    int vw=tex.getWidth(),vh=tex.getHeight();
    if(vw<=0||vh<=0)return;
    if(vw!=lastVw||vh!=lastVh){view.setViewport(new Viewport(0,0,vw,vh));lastVw=vw;lastVh=vh;float as=Math.max(.4f,vw/(float)Math.max(1,vh));
     if(Math.abs(as-lastAspect)>1e-3f){cam.setProjection(38f,as,.5f,80f,Camera.Fov.VERTICAL);lastAspect=as;}}
    // camera orbit around the listener; the framing keeps the 8x8 room, its rings, every
    // speaker and the Top orb inside the viewport at default zoom 1.
    double yaw=Math.toRadians(camera);float R=Scene.clamp(2.8f/zoom,1.6f,3.4f);float el=0.35f;
    // v0.5.3 display chirality: the PBR layer mirrors x exactly like the canvas projection so
    // cabinets, beams, listener and the Top orb sit on the same side as their canvas labels.
    float lx=-sc.x[Scene.LISTENER],ly=sc.y[Scene.LISTENER],lz=sc.z[Scene.LISTENER];
    // eye orbits in the MIRRORED frame (x -> -x) so the PBR camera matches the canvas camera
    float ex=lx-(float)(Math.sin(yaw)*R*Math.cos(el)),ey=ly+1.25f+(float)(R*Math.sin(el)),ez=lz+(float)(Math.cos(yaw)*R*Math.cos(el));
    cam.lookAt(ex,ey,ez,lx,ly,lz,0,1,0);
    // transforms from real scene data
    setTransform(listenerEnt,lx,ly,lz,1,1,1,0,0,0);
    double facing=Math.toRadians(sc.facing+headYawDeg);
    setTransform(noseEnt,lx-(float)Math.sin(facing)*.5f,ly,lz+(float)Math.cos(facing)*.5f,1,1,1,0,0,0); // mirrored facing offset
    setTransform(orbEnt,-sc.x[Scene.TOP],sc.y[Scene.TOP],sc.z[Scene.TOP],1,1,1,0,0,0);
    // v0.5.5 build 2, item 2.2: every cabinet used to be placed at a hard-coded y=0.23, so lifting a
    // speaker with two fingers raised it in the 2D canvas view but NOT in the 3D view - the two views
    // disagreed, and neither agreed with the audio. The Top Center orb on the line above already used its
    // real scene height, and the 2D view already draws each marker at its real height with a stem to the
    // floor, so the real height is the established convention. Ear-height speakers now appear level with
    // the listener's own head, which is what "ear height" means. Visual only.
    for(int i=0;i<8;i++)if(ents[i]>=0)setTransform(ents[i],-sc.x[i],sc.y[i],sc.z[i],1,1,1,0,0,0);
    // selection ring under the selected item (speaker, listener or Top Center)
    // v0.5.5 build 2, item 2.1: this used to be `int sel=selected<8?selected:2;`, so selecting "You"
    // (Scene.LISTENER = 8) or Top Center (9) forced sel = 2 and the ring was drawn under FRONT LEFT -
    // the ring was even scaled 1.6x for the listener while standing at the wrong speaker. Now each case
    // uses its own position. Visual only.
    int sel=selected<8?selected:2;
    float sx0,sz0;
    if(selected==Scene.LISTENER){sx0=lx;sz0=lz;}                    // the listener's own position (already in 3D space)
    else if(selected==Scene.TOP){sx0=-sc.x[Scene.TOP];sz0=sc.z[Scene.TOP];}
    else{sx0=-sc.x[sel];sz0=sc.z[sel];}
    float ringScale=selected==Scene.LISTENER?1.6f:1f;
    setTransform(selRing,sx0,0.012f,sz0,ringScale,1,ringScale,0,0,0);
    // beams: from speaker pos toward listener, full length; visibility from real gain
    for(int i=0;i<8;i++){if(beamEnts[i]<0)continue;
     float g=sc.active(i)?sc.gain(i):0f;
     float strength=g>0?Scene.clamp(.22f+.78f*(float)Math.pow(10,20f*Math.log10(Math.max(1e-4,g))/40),0,1):0f;
     float sx=-sc.x[i],sy=sc.y[i],sz=sc.z[i];
     float dx=lx-sx,dy=ly-sy,dz=lz-sz;float len=Math.max(.05f,(float)Math.sqrt(dx*dx+dy*dy+dz*dz));
     float nx=dx/len,ny=dy/len,nz=dz/len;
     // unit cylinder along +Y: rotate +Y onto (nx,ny,nz)
     float ux=0,uy=1,uz=0;
     float cx=uy*nz-uz*ny,cy=uz*nx-ux*nz,cz=ux*ny-uy*nx;
     float dot=ux*nx+uy*ny+uz*nz;
     float qx,qy,qz,qw;
     if(dot>.99999f){qx=0;qy=0;qz=0;qw=1;}else if(dot<-.99999f){qx=1;qy=0;qz=0;qw=0;}
     else{float inv=1f/(float)Math.sqrt(2f+2f*dot);qx=cx*inv;qy=cy*inv;qz=cz*inv;qw=(1f+dot)*inv;}
     float xx=qx*qx,yy=qy*qy,zz=qz*qz,xy=qx*qy,xz=qx*qz,yz=qy*qz,wx=qw*qx,wy=qw*qy,wz=qw*qz;
     float m00=1-2*(yy+zz),m01=2*(xy-wz),m02=2*(xz+wy),m10=2*(xy+wz),m11=1-2*(xx+zz),m12=2*(yz-wx),m20=2*(xz-wy),m21=2*(yz+wx),m22=1-2*(xx+yy);
     setTransformRaw(beamEnts[i],m00,m01,m02,(sx+lx)/2f,m10,m11,m12,(sy+ly)/2f,m20,m21,m22,(sz+lz)/2f,1f,len,1f);
     // beam material: tint + glow from real gain
     MaterialInstance bm=beamMat[i];
     float qs=(int)(strength*64f+.5f)/64f;
     if(bm!=null&&(lastBeam[i]<0||Math.abs(qs-lastBeam[i])>1e-4f)){int col=COLORS[i];lastBeam[i]=qs;
      if(beamBaseOk)bm.setParameter("baseColorFactor",.05f,.05f,.07f,.04f+.22f*strength);
      if(beamEmisOk)bm.setParameter("emissiveFactor",Colors.RgbType.SRGB,(col>>16&255)/255f*strength,(col>>8&255)/255f*strength,(col&255)/255f*strength);}
     // driver glow from real gain
     MaterialInstance dm=drvMat[i];
     if(dm!=null&&drvEmisOk){float glow=g>0?Scene.clamp(.25f+.75f*(float)Math.pow(10,20f*Math.log10(Math.max(1e-4,g))/40),0,1):.08f;
      float qg=(int)(glow*64f+.5f)/64f;
      if(lastDrv[i]<0||Math.abs(qg-lastDrv[i])>1e-4f){int col=COLORS[i];lastDrv[i]=qg;
       dm.setParameter("emissiveFactor",Colors.RgbType.SRGB,(col>>16&255)/255f*glow,(col>>8&255)/255f*glow,(col&255)/255f*glow);}}}
    // Top orb: lit when Top Center is active in the current movie layout, dim otherwise
    if(orbMat!=null&&orbEmisOk){boolean topOn=sc.movie()&&sc.topEnabled;float o=topOn?.55f:.12f;
     if(lastOrb<0||Math.abs(o-lastOrb)>1e-4f){lastOrb=o;orbMat.setParameter("emissiveFactor",Colors.RgbType.SRGB,.58f*o*2f,.48f*o*2f,.95f*o*2f);}}
    // selection pulse on the ring material
    if(selMat!=null&&selEmisOk){float pulse=Math.round(((float)Math.sin(SystemClock.uptimeMillis()/238f)*.12f+.5f)*24f)/24f;
     if(Math.abs(pulse-lastSel)>1e-4f){lastSel=pulse;selMat.setParameter("emissiveFactor",Colors.RgbType.SRGB,.30f*pulse,.42f*pulse,.75f*pulse);}}
    if(renderer.beginFrame(swap,now)){renderer.render(view);renderer.endFrame();
     frameCount++;
     if(!healthy&&frameCount>=2){healthy=true;post(new Runnable(){public void run(){if(healthy){if(reducedMotion)tex.setAlpha(1f);else if(tex.getAlpha()<.99f)tex.animate().alpha(1f).setDuration(300).start();}}});}}
   }catch(Throwable t){if(diag.length()==0)diag=" \u00b7 frame error: "+t;/* keep the canvas layer alive on any Filament error */}
   finally{inFrame=false;}
  }
  /** True only if the material instance really exposes that parameter with that exact type. */
  private boolean canSet(MaterialInstance mi,String name,com.google.android.filament.Material.Parameter.Type type){
   if(mi==null||name==null||type==null)return false;
   try{com.google.android.filament.Material m=mi.getMaterial();if(m==null)return false;
    for(com.google.android.filament.Material.Parameter p:m.getParameters())if(p!=null&&name.equals(p.name))return p.type==type;
   }catch(Throwable ignored){}
   return false;}
  // setTransform: translation + euler rotation (degrees) + scale; column-major 16-float
  private void setTransform(int ent,float tx,float ty,float tz,float sx,float sy,float sz,float rx,float ry,float rz){
   if(ent<=0)return;
   float crx=(float)Math.cos(Math.toRadians(rx)),srx=(float)Math.sin(Math.toRadians(rx));
   float cry=(float)Math.cos(Math.toRadians(ry)),sry=(float)Math.sin(Math.toRadians(ry));
   float crz=(float)Math.cos(Math.toRadians(rz)),srz=(float)Math.sin(Math.toRadians(rz));
   // R = Rz*Ry*Rx
   float m00=crz*cry,m01=crz*sry*srx-srz*crx,m02=crz*sry*crx+srz*srx;
   float m10=srz*cry,m11=srz*sry*srx+crz*crx,m12=srz*sry*crx-crz*srx;
   float m20=-sry,m21=cry*srx,m22=cry*crx;
   setTransformRaw(ent,m00,m01,m02,tx,m10,m11,m12,ty,m20,m21,m22,tz,sx,sy,sz);
  }
  private void setTransformRaw(int ent,float m00,float m01,float m02,float tx,float m10,float m11,float m12,float ty,float m20,float m21,float m22,float tz,float sx,float sy,float sz){
   if(ent<=0||tf==null)return;
   mT[0]=m00*sx;mT[4]=m01*sy;mT[8]=m02*sz;mT[12]=tx;
   mT[1]=m10*sx;mT[5]=m11*sy;mT[9]=m12*sz;mT[13]=ty;
   mT[2]=m20*sx;mT[6]=m21*sy;mT[10]=m22*sz;mT[14]=tz;
   mT[3]=0;mT[7]=0;mT[11]=0;mT[15]=1;
   int inst=tf.getInstance(ent);if(inst==0)return; // FIX v0.5.0b: EntityInstance, not Entity
   tf.setTransform(inst,mT);
  }
 }
}
