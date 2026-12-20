// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import android.content.*;import android.graphics.*;import android.view.*;import java.util.*;
/** Holographic-style visualization of real scene coordinates. No acoustic room/reflection claim.
 * Camera changes only the drawing; listener facing belongs to Scene. */
public final class RoomView extends View {
 public interface Change{void select(int i);void moved();}
 public static final int[] COLORS={0xffffd76e,0xffffa260,0xff6fc7ff,0xffff86b2,0xff68d8bf,0xffb387f7,0xff7be0db,0xffffb77b,0xffeeeeef};
 public Scene scene;public int selected=2;public float camera=-18;private final Paint p=new Paint(3);private final Change change;
 private float scale,cx,cy,lastX,lastY;private int hit=-1;private final float[][] projected=new float[Scene.COUNT][2];private boolean two,moving;
 public RoomView(Context c,Scene s,Change l){super(c);scene=s;change=l;setLayerType(View.LAYER_TYPE_SOFTWARE,null);setContentDescription("Editable stereo-derived virtual speaker scene. Selected movie mode defines the active sources. Camera rotation is visual only; sliders edit actual positions.");}
 @Override protected void onMeasure(int w,int h){int height=MeasureSpec.getMode(h)==MeasureSpec.UNSPECIFIED?(int)dp(240):MeasureSpec.getSize(h);setMeasuredDimension(MeasureSpec.getSize(w),Math.max((int)dp(210),height));}
 private float dp(float v){return v*getResources().getDisplayMetrics().density;}
 private float[] project(float x,float y,float z){double a=Math.toRadians(camera);float rx=(float)(x*Math.cos(a)-z*Math.sin(a)),rz=(float)(x*Math.sin(a)+z*Math.cos(a));return new float[]{cx+rx*scale,cy+rz*scale*.30f-y*scale*.72f};}
 private void line(Canvas c,float x,float y,float z,float xx,float yy,float zz,int col,float width){float[] a=project(x,y,z),b=project(xx,yy,zz);p.setColor(col);p.setStrokeWidth(width);p.setStyle(Paint.Style.STROKE);c.drawLine(a[0],a[1],b[0],b[1],p);p.setStyle(Paint.Style.FILL);}
 private void ring(Canvas c,float y,float radius,int color){Path path=new Path();for(int i=0;i<=64;i++){double a=i*2*Math.PI/64;float[] at=project((float)Math.cos(a)*radius,y,(float)Math.sin(a)*radius);if(i==0)path.moveTo(at[0],at[1]);else path.lineTo(at[0],at[1]);}p.setColor(color);p.setStrokeWidth(dp(1));p.setStyle(Paint.Style.STROKE);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);}
 private String label(int i){return scene.name(i);}
 @Override protected void onDraw(Canvas c){super.onDraw(c);scale=Math.min((getWidth()-dp(28))/8.5f,(getHeight()-dp(50))/5.5f);cx=getWidth()*.5f;cy=getHeight()*.68f;
  p.setTypeface(Typeface.create("sans-serif-medium",0));p.setTextAlign(Paint.Align.LEFT);p.setTextSize(dp(9));p.setColor(0xff8ebfc7);c.drawText("HOLOGRAPHIC VIEW · CAMERA ≠ LISTENER",dp(12),dp(17),p);
  for(int n=-3;n<=3;n++){line(c,n,0,-3,n,0,3,0xff1c333d,dp(.7f));line(c,-3,0,n,3,0,n,0xff1c333d,dp(.7f));}
  ring(c,.05f,2.8f,0xff3c6b7a);ring(c,1.3f,2.8f,0xff253b48);ring(c,3.2f,2.8f,0xff35464c);
  for(int x:new int[]{-3,3})for(int z:new int[]{-3,3})line(c,x,0,z,x,3.5f,z,0xff344c55,dp(.7f));
  p.setTextAlign(Paint.Align.CENTER);p.setColor(0xff64919c);p.setTextSize(dp(8));float[] f=project(0,0,3.25f),r=project(0,0,-3.25f);c.drawText("FRONT",f[0],Math.min(getHeight()-dp(23),f[1]+dp(8)),p);c.drawText("REAR",r[0],r[1]-dp(5),p);
  Integer[] order={0,1,2,3,4,5,6,7,8};double yaw=Math.toRadians(camera);Arrays.sort(order,(a,b)->Double.compare(scene.x[a]*Math.sin(yaw)+scene.z[a]*Math.cos(yaw),scene.x[b]*Math.sin(yaw)+scene.z[b]*Math.cos(yaw)));
  for(int i:order){float[] at=project(scene.x[i],scene.y[i],scene.z[i]),floor=project(scene.x[i],0,scene.z[i]);projected[i][0]=at[0];projected[i][1]=at[1];boolean active=i==Scene.LISTENER||(scene.active(i)&&scene.gain(i)>0);int col=COLORS[i];
   p.setColor(col);p.setAlpha(active?100:32);p.setStrokeWidth(dp(.8f));p.setPathEffect(new DashPathEffect(new float[]{dp(3),dp(4)},0));c.drawLine(at[0],at[1],floor[0],floor[1],p);p.setPathEffect(null);c.drawOval(floor[0]-dp(8),floor[1]-dp(2),floor[0]+dp(8),floor[1]+dp(2),p);p.setAlpha(255);
   float radius=dp(i==Scene.LISTENER?8:6);p.setColor(col);p.setAlpha(active?255:75);if(active)p.setShadowLayer(dp(9),0,0,col);if(i==5)c.drawRoundRect(at[0]-radius,at[1]-radius,at[0]+radius,at[1]+radius,dp(2),dp(2),p);else c.drawCircle(at[0],at[1],radius,p);p.clearShadowLayer();p.setAlpha(255);
   if(i==selected){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.5f));p.setColor(0xffedfaff);c.drawCircle(at[0],at[1],radius+dp(4),p);p.setStyle(Paint.Style.FILL);}
   if(i==Scene.LISTENER){double facing=Math.toRadians(scene.facing);float[] nose=project(scene.x[i]+(float)Math.sin(facing)*.5f,scene.y[i],scene.z[i]+(float)Math.cos(facing)*.5f);p.setColor(col);p.setStrokeWidth(dp(2));c.drawLine(at[0],at[1],nose[0],nose[1],p);}
  }
  // Place labels separately, selected first. Collisions with dots and other labels are penalized.
  ArrayList<RectF> labels=new ArrayList<>();Integer[] priority=order.clone();Arrays.sort(priority,(a,b)->Integer.compare(a==selected?0:a==Scene.LISTENER?1:scene.active(a)?2:3,b==selected?0:b==Scene.LISTENER?1:scene.active(b)?2:3));
  p.setTextSize(dp(9));for(int i:priority){String text=label(i);float tw=p.measureText(text),th=dp(12),x=projected[i][0],y=projected[i][1];float[][] offsets={{0,15},{0,-17},{tw/(2*dp(1))+13,0},{-tw/(2*dp(1))-13,0},{tw/(2*dp(1))+8,17},{-tw/(2*dp(1))-8,17},{0,30},{0,-30}};RectF best=null;float cost=Float.MAX_VALUE;
   for(float[] offset:offsets){float xx=x+dp(offset[0]),yy=y+dp(offset[1]);xx=Math.max(dp(8)+tw/2,Math.min(getWidth()-dp(8)-tw/2,xx));yy=Math.max(dp(29),Math.min(getHeight()-dp(31),yy));RectF box=new RectF(xx-tw/2-dp(3),yy-th/2,xx+tw/2+dp(3),yy+th/2);float score=Math.abs(offset[0])*.1f+Math.abs(offset[1]);for(RectF used:labels)if(RectF.intersects(box,used))score+=1000;for(int j=0;j<Scene.COUNT;j++)if(box.intersects(projected[j][0]-dp(7),projected[j][1]-dp(7),projected[j][0]+dp(7),projected[j][1]+dp(7)))score+=400;if(score<cost){cost=score;best=box;}}
   if(best!=null){labels.add(best);p.setColor(COLORS[i]);p.setAlpha(i==Scene.LISTENER||scene.active(i)?190:65);p.setStrokeWidth(dp(.7f));c.drawLine(x,y,best.centerX(),best.centerY(),p);p.setColor(0xffeff8fa);p.setAlpha(i==Scene.LISTENER||scene.active(i)?255:95);p.setTextAlign(Paint.Align.CENTER);c.drawText(text,best.centerX(),best.centerY()+dp(3),p);p.setAlpha(255);}
  }
  p.setTextAlign(Paint.Align.CENTER);p.setColor(0xff7c9ba2);p.setTextSize(dp(8));c.drawText("Drag: position · two fingers: height · empty space: camera",getWidth()/2f,getHeight()-dp(11),p);
 }
 @Override public boolean onTouchEvent(MotionEvent e){float x=e.getX(),y=e.getY();switch(e.getActionMasked()){
  case MotionEvent.ACTION_DOWN:lastX=x;lastY=y;hit=-1;moving=false;float nearest=dp(23);for(int i=0;i<Scene.COUNT;i++){float distance=(float)Math.hypot(x-projected[i][0],y-projected[i][1]);if(distance<nearest){nearest=distance;hit=i;}}if(hit>=0){selected=hit;change.select(hit);}getParent().requestDisallowInterceptTouchEvent(true);return true;
  case MotionEvent.ACTION_POINTER_DOWN:two=true;lastY=(e.getY(0)+e.getY(1))/2;return true;
  case MotionEvent.ACTION_MOVE:if(two&&e.getPointerCount()>1){float yy=(e.getY(0)+e.getY(1))/2;if(hit>=0){scene.y[hit]=Scene.clamp(scene.y[hit]-(yy-lastY)/(scale*.72f),0,3.5f);change.moved();}lastY=yy;}else if(!two){float dx=x-lastX,dy=y-lastY;if(hit>=0){double a=Math.toRadians(camera);float rx=dx/Math.max(1,scale),rz=dy/Math.max(1,scale*.30f);scene.x[hit]=Scene.clamp(scene.x[hit]+(float)(rx*Math.cos(a)+rz*Math.sin(a)),-3,3);scene.z[hit]=Scene.clamp(scene.z[hit]+(float)(-rx*Math.sin(a)+rz*Math.cos(a)),-3,3);change.moved();}else camera+=dx*.28f;lastX=x;lastY=y;}moving=true;invalidate();return true;
  case MotionEvent.ACTION_POINTER_UP:two=false;int remaining=e.getActionIndex()==0?1:0;lastX=e.getX(remaining);lastY=e.getY(remaining);return true;
  case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:two=false;getParent().requestDisallowInterceptTouchEvent(false);if(!moving)performClick();return true;
 }return true;}
 @Override public boolean performClick(){super.performClick();return true;}
}
