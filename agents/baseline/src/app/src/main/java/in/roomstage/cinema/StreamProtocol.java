// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import android.os.*;
/** Small, typed-by-transaction private IPC surface; never accepts arbitrary shell commands. */
public final class StreamProtocol {
 public static final String TOKEN="in.roomstage.cinema.StreamHelper.v3";
 public static final int START=1,UPDATE=2,STOP=3,STATUS=4,TEST=5,SAFE_STOP=6,DYNAMICS=7,DIALOGUE=8,AMBIENCE=9,HEAD=10,DESTROY=16777115;
 public static final String YOUTUBE="com.google.android.youtube",MUSIC="com.google.android.apps.youtube.music";
 public static final String SYSTEM_MEDIA=CaptureScope.SYSTEM_MEDIA;
 public static final String[] PACKAGES=CaptureScope.PACKAGES;
 public static boolean allowed(String name){return CaptureScope.allowed(name);}
 public static String label(String name){if(SYSTEM_MEDIA.equals(name))return "System-wide media";if(YOUTUBE.equals(name))return "YouTube";if(MUSIC.equals(name))return "YouTube Music";if(name!=null&&name.startsWith("com.stash.app"))return "Stash";if(name!=null&&name.startsWith("com.mochyy.mochymusic"))return "Mochy Music";return "Unknown";}
 public static Bundle call(IBinder remote,int code,String target,int uid,String scene,IBinder owner,ParcelFileDescriptor bank)throws RemoteException{
  return call(remote,code,target,uid,scene,owner,bank,code==START?MasterDynamics.Settings.defaults().encode():null);
 }
 public static Bundle call(IBinder remote,int code,String target,int uid,String scene,IBinder owner,ParcelFileDescriptor bank,String dynamics)throws RemoteException{
  return call(remote,code,target,uid,scene,owner,bank,dynamics,code==START?DialogueClarity.Settings.defaults().encode():null);
 }
 public static Bundle call(IBinder remote,int code,String target,int uid,String scene,IBinder owner,ParcelFileDescriptor bank,String dynamics,String dialogue)throws RemoteException{
  return call(remote,code,target,uid,scene,owner,bank,dynamics,dialogue,code==START?AmbienceSteerer.Settings.defaults().encode():null);
 }
 public static Bundle call(IBinder remote,int code,String target,int uid,String scene,IBinder owner,ParcelFileDescriptor bank,String dynamics,String dialogue,String ambience)throws RemoteException{
  Parcel p=Parcel.obtain(),r=Parcel.obtain();try{p.writeInterfaceToken(TOKEN);if(code==START){p.writeString(target);p.writeInt(uid);p.writeString(scene);p.writeStrongBinder(owner);p.writeInt(bank==null?0:1);if(bank!=null)bank.writeToParcel(p,0);p.writeString(dynamics);p.writeString(dialogue);p.writeString(ambience);}else if(code==UPDATE||code==DYNAMICS||code==DIALOGUE||code==AMBIENCE||code==HEAD)p.writeString(scene);
   if(!remote.transact(code,p,r,0))throw new RemoteException("Unknown streaming helper transaction");r.readException();Bundle b=r.readBundle(StreamProtocol.class.getClassLoader());return b==null?new Bundle():b;
  }finally{p.recycle();r.recycle();}
 }
 public static String headEncode(boolean enabled,float yawDeg){return "H|"+(enabled?1:0)+"|"+yawDeg;}
 public static float[] headDecode(String value){try{String[] a=value.split("\\|",3);if(a.length!=3||!a[0].equals("H"))return new float[]{0,0};float y=Float.parseFloat(a[2]);if(!Float.isFinite(y)||y<-360||y>360)return new float[]{0,0};return new float[]{a[1].equals("1")?1:0,y};}catch(Exception e){return new float[]{0,0};}}
 public static Bundle head(IBinder remote,boolean enabled,float yawDeg)throws RemoteException{return call(remote,HEAD,null,0,headEncode(enabled,yawDeg),null,null);}
}
