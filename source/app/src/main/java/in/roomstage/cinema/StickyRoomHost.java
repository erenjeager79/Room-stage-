// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import android.content.Context;import android.graphics.Canvas;import android.graphics.Paint;import android.graphics.Path;import android.view.View;import android.view.ViewParent;import android.widget.FrameLayout;import android.widget.ScrollView;

/** v0.5.3 — seamless sticky 3D scene host.
 *
 *  One scrolling page (brand header + room slot + settings card) fills this FrameLayout; the
 *  live {@link RoomView} is an overlay child of the host and is positioned from the scroll
 *  offset on every scroll change. The room is never placed inside the ScrollView and never
 *  re-parented, so the Canvas/Filament layers keep their surface while scrolling.
 *
 *  Three phases, all driven by the same scroll offset (no timers, no animations that can
 *  disagree with the finger, so reversing the scroll retraces them exactly):
 *
 *   1. NATURAL SCROLL   scrollY in [0, s1]
 *        roomTop = spacerTop - scrollY      (1:1 with the page — the room travels with content)
 *        roomH   = fullH                    (aspect and framing unchanged while it travels)
 *      s1 is the scroll offset at which the room's top edge reaches the host's top edge
 *      (the host sits directly below the status-bar / cutout inset, so "top" = pinned
 *      immediately under the status bar).
 *
 *   2. PIN + CONDENSE   scrollY in [s1, s1 + (fullH - compactH)]
 *        roomTop = 0                        (sticky at the top of the host)
 *        roomH   = fullH - (scrollY - s1)   (reduces at exactly the scroll rate, never jumps)
 *      The room's bottom edge and the settings card both move up 1 px per scrolled px, so the
 *      card stays glued to the room's bottom edge (same gap) while the room condenses. The
 *      RoomView re-projects its perspective camera for the new viewport (fitCamera), so the
 *      hologram is reframed, never squashed or clipped.
 *
 *   3. STICKY SCROLL-UNDER   scrollY > s1 + delta
 *        roomTop = 0, roomH = compactH      (fixed — no further resizing while sticky)
 *      the settings card slides underneath the pinned room. The page ends with a small tail
 *      spacer so the last setting can always be scrolled out from under the room.
 *
 *  Only integer math and the existing views are touched here; nothing in the audio/DSP path. */
public final class StickyRoomHost extends FrameLayout{
 private ScrollView scroll;private View spacer;private RoomView room;private int fullH;
 private final int[] out=new int[4]; // left, top, right, bottom of the room (never reallocated)
 private int compactH;
 // Backing painted under the room's rounded corners so scrolling settings never peek through
 // the corner cut-outs while the pinned scene covers them.
 private final Paint back=new Paint(Paint.ANTI_ALIAS_FLAG);private final Path backPath=new Path();private float backRadius=-1;
 public StickyRoomHost(Context c){super(c);setClipChildren(false);setClipToPadding(false);back.setColor(0xff070c16);back.setStyle(Paint.Style.FILL);}
 @Override protected boolean drawChild(Canvas canvas,View child,long drawingTime){
  if(child==room&&room!=null&&backRadius>0){backPath.rewind();backPath.addRoundRect(room.getLeft(),room.getTop(),room.getRight(),room.getBottom(),backRadius,backRadius,Path.Direction.CW);canvas.drawPath(backPath,back);}
  return super.drawChild(canvas,child,drawingTime);}
 private void initRadius(){if(backRadius<0)backRadius=26*getResources().getDisplayMetrics().density;}
 /** Wire the host once all views exist. Sizes are in px; the ScrollView and the room become
  *  children of this host (ScrollView first = below, room second = overlay on top). */
 public void setup(ScrollView scroll,View spacer,RoomView room,int fullH){
  this.scroll=scroll;this.spacer=spacer;this.room=room;this.fullH=Math.max(1,fullH);
  addView(scroll,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT));
  addView(room,new LayoutParams(LayoutParams.MATCH_PARENT,this.fullH));
  scroll.setOnScrollChangeListener(new View.OnScrollChangeListener(){@Override public void onScrollChange(View v,int sx,int sy,int osx,int osy){sync();}});
 }
 /** Current room bounds as laid out by the last sync(): {left,top,right,bottom}. */
 public void roomBounds(int[] dst){System.arraycopy(out,0,dst,0,4);}
 /** Sticky (pinned) height for the current host height: ~58% of the natural room height,
  *  never below the RoomView 210 dp floor and never more than half the host. */
 private int compactFor(int availH){float d=getResources().getDisplayMetrics().density;int floor=(int)(210*d+.5f);
  int want=Math.round(fullH*.58f);if(want<floor)want=floor;
  int cap=Math.round(availH*.5f);if(cap<floor)cap=floor;
  if(want>cap)want=cap;if(want>fullH)want=fullH;return want;}
 @Override protected void onMeasure(int w,int h){measureHost(w,h);}
 private void measureHost(int w,int h){
  initRadius();int W=MeasureSpec.getSize(w),H=MeasureSpec.getSize(h);
  setMeasuredDimension(W,H);
  if(scroll!=null)scroll.measure(MeasureSpec.makeMeasureSpec(Math.max(0,W-getPaddingLeft()-getPaddingRight()),MeasureSpec.EXACTLY),
   MeasureSpec.makeMeasureSpec(Math.max(0,H-getPaddingTop()-getPaddingBottom()),MeasureSpec.EXACTLY));
 }
 @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
  int pl=getPaddingLeft(),pt=getPaddingTop(),w=Math.max(0,(r-l)-pl-getPaddingRight()),h=Math.max(0,(b-t)-pt-getPaddingBottom());
  if(scroll!=null)scroll.layout(pl,pt,pl+w,pt+h);
  sync();
 }
 @Override protected void onSizeChanged(int w,int h,int ow,int oh){super.onSizeChanged(w,h,ow,oh);sync();}
 /** Recompute the room rectangle from the current scroll offset. Integer math only, no
  *  allocations; called from scroll callbacks, layout and size changes. */
 public void sync(){
  if(scroll==null||spacer==null||room==null)return;
  int W=getWidth()-getPaddingLeft()-getPaddingRight();if(W<=0||getHeight()<=0)return;
  int availH=Math.max(0,getHeight()-getPaddingTop()-getPaddingBottom());
  compactH=compactFor(availH);
  int pinTop=getPaddingTop();int pinLeft=getPaddingLeft();
  int scrollY=scroll.getScrollY();
  int baseTop=scroll.getTop()+contentTop(spacer);   // room top at scrollY=0 (host coords)
  int s1=baseTop-pinTop;                            // scroll offset where the room reaches the top
  int top=s1>0?Math.max(pinTop,baseTop-scrollY):pinTop;int height;
  if(scrollY<=s1)height=fullH;else{height=fullH-(scrollY-s1);if(height<compactH)height=compactH;}
  int left=getPaddingLeft(),right=left+W;
  boolean sized=room.getMeasuredWidth()!=W||room.getMeasuredHeight()!=height;
  boolean moved=room.getLeft()!=left||room.getTop()!=top||room.getRight()!=right||room.getBottom()!=top+height;
  if(sized)room.measure(MeasureSpec.makeMeasureSpec(W,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
  if(sized||moved){room.layout(left,top,right,top+height);out[0]=left;out[1]=top;out[2]=right;out[3]=top+height;
   if(!sized)room.invalidate();}
 }
 /** Offset of the spacer inside the scroll content (stable while scrolling: the content
  *  root's own getTop() is the -scrollY translation and is deliberately excluded). */
 private int contentTop(View v){int y=0;View cur=v;while(cur!=null&&cur!=scroll){ViewParent p=cur.getParent();if(p==scroll||!(p instanceof View))break;y+=cur.getTop();cur=(View)p;}return y;}
}
