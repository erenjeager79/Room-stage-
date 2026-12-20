// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
/** Yaw-only head tracking (0.15): device rotation updates the listener facing used by
 * Bank.prepare, so sources stay fixed in the room while the head turns. Game rotation
 * vector is preferred (no magnetometer — USB DACs and desk metal corrupt magnetic yaw);
 * plain rotation vector is the fallback. Circular smoothing, recenter, throttled emit.
 * v1 orientation: hold the device upright (portrait) or strap it screen-forward; the
 * azimuth tracks head yaw1:1 either way and Recenter absorbs the offset. Pure helpers
 * (wrap180 / needPrepare) are host-tested in HeadTrackingTest. No mic, no network. */
public final class HeadTracker implements SensorEventListener {
 public interface Sink{void onHead(boolean enabled,float yawDeg);}
 private static final float SEND_DEG=1.5f,SEND_MIN_MS=40,HEARTBEAT_MS=250,TAU_MS=40,PREPARE_DEG=3f;
 private final SensorManager manager;private final Sensor sensor;private final Sink sink;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final float[] rotation=new float[9],orientation=new float[3];
 private boolean enabled=false;private float ref=Float.NaN,smoothed=0,sent=Float.NaN;
 private long lastSendMs=0,lastSensorMs=0;private static volatile String sensorName="not started";
 public HeadTracker(Context context,Sink out){
  sink=out;manager=(SensorManager)context.getSystemService(Context.SENSOR_SERVICE);
  Sensor game=manager==null?null:manager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
  Sensor rot=manager==null?null:manager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
  sensor=game!=null?game:rot;
  sensorName=sensor==null?"no rotation sensor on this device":(sensor.getType()==Sensor.TYPE_GAME_ROTATION_VECTOR?"game rotation · ":"rotation vector · ")+sensor.getName();
 }
 public static String sensorName(){return sensorName;}
 public boolean available(){return sensor!=null;}
 public boolean isEnabled(){return enabled;}
 public void setEnabled(boolean on){
  if(on==enabled)return;enabled=on;
  if(on){
   ref=Float.NaN;smoothed=0;sent=Float.NaN;lastSensorMs=0;
   if(sensor!=null)manager.registerListener(this,sensor,SensorManager.SENSOR_DELAY_GAME,handler);
   sink.onHead(true,0);
  }else{
   if(sensor!=null)manager.unregisterListener(this);
   ref=Float.NaN;smoothed=0;sent=Float.NaN;lastSensorMs=0;
   sink.onHead(false,0);
  }
 }
 /** Re-center the world zero on the current heading; forces a fresh emit at yaw 0. */
 public void recenter(){
  if(!enabled)return;
  ref=Float.NaN;smoothed=0;sent=Float.NaN;lastSensorMs=0;
  sink.onHead(true,0);
 }
 public void close(){setEnabled(false);}
 @Override public void onAccuracyChanged(Sensor s,int accuracy){}
 @Override public void onSensorChanged(SensorEvent e){
  if(!enabled||sensor==null)return;
  try{
   SensorManager.getRotationMatrixFromVector(rotation,e.values);
   SensorManager.getOrientation(rotation,orientation);
  }catch(Exception ex){return;}
  float yaw=(float)Math.toDegrees(orientation[0]);
  if(!Float.isFinite(yaw))return;
  long now=SystemClock.elapsedRealtime();
  if(!Float.isFinite(ref))ref=yaw;
  float rel=HeadTracker.wrap180(yaw-ref);
  if(lastSensorMs==0)smoothed=rel;
  else{
   float dt=Math.min(200,now-lastSensorMs);
   float d=HeadTracker.wrap180(rel-smoothed);
   smoothed=HeadTracker.wrap180(smoothed+d*(float)(1-Math.exp(-dt/TAU_MS)));
  }
  lastSensorMs=now;
  boolean moved=Float.isNaN(sent)||Math.abs(HeadTracker.wrap180(smoothed-sent))>=SEND_DEG;
  boolean heartbeat=now-lastSendMs>=HEARTBEAT_MS;
  if((moved&&now-lastSendMs>=SEND_MIN_MS)||heartbeat){
   sent=smoothed;lastSendMs=now;sink.onHead(true,smoothed);
  }
 }
 /** Wrap degrees to (-180,180]; matches the renderer's az=(az%360+360)%360 normalization. */
 public static float wrap180(float d){
  while(d>180)d-=360;while(d<=-180)d+=360;return d;
 }
 /** True when a new helper/local bank prepare is warranted (state change or >=3 deg). */
 public static boolean needPrepare(boolean enabled,boolean queuedEnabled,float yaw,float queuedYaw){
  if(enabled!=queuedEnabled)return true;
  if(!enabled)return false;
  return Math.abs(wrap180(yaw-queuedYaw))>=PREPARE_DEG;
 }
}
