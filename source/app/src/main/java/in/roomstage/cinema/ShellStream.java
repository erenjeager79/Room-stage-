// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import android.app.*;import android.content.*;import android.content.pm.*;import android.media.*;import android.media.session.*;import android.os.*;import java.io.*;import java.lang.reflect.*;import java.util.*;import java.util.concurrent.*;

/** Shizuku app_process helper (UID 2000). Captures system media with explicit output-UID exclusions, or one approved app UID.
 * Android 14/16 hidden AudioPolicy loopback-only redirection, NOT playback-copy capture.
 * API shapes/tags checked against AOSP android-14.0.0_r75 and android-16.0.0_r1. No mic, capture-policy override,
 * general command execution, permanent settings changes, or app patching. */
public final class ShellStream extends Binder {
 private final Object lifecycle=new Object();private final Context supplied;private Context shell;private int client=-1;
 private volatile Session current;private volatile String error="",phase="Stopped";private volatile long heartbeat;private volatile String apiCheck="not run";
 private final ExecutorService preparations=Executors.newSingleThreadExecutor();
 private static final class Session {
  AudioRecord record;AudioTrack track;Object policy;Class<?> policyClass;Context context;String target;int uid;CaptureScope scope;IBinder owner;IBinder.DeathRecipient death;
  volatile float targetOutputDb=-120,referenceOutputDb=-120,volumeGainDb=0,targetErrorDb=0,feedbackDb=0;volatile int targetState=MasterDynamics.SILENT;
  volatile DialogueUpdate dialogue=new DialogueUpdate(DialogueClarity.Settings.defaults(),1);volatile long dialogueApplied=0;volatile float dialogueMix=0;
  volatile DynamicsUpdate dynamics=new DynamicsUpdate(MasterDynamics.Settings.defaults(),1);volatile long dynamicsApplied=0;volatile float autoPreampDb=0,levelerGain=1,detectorDb=-120;
  volatile AmbienceUpdate ambience=new AmbienceUpdate(AmbienceSteerer.Settings.defaults(),1);volatile long ambienceApplied=0;volatile float steerGain=1;volatile String sceneValue=null;
  volatile float headYaw=0,queuedYaw=0,preparedYaw=0;volatile boolean headEnabled=false,queuedHead=false,preparedHead=false;volatile long headUpdates=0,headRevision=0;
  Binaural.Dataset data;volatile VersionedBank prepared;Thread thread;volatile boolean alive=true;volatile long frames=0,testUntil=0;volatile float inputDb=-120,outputDb=-120,reduction=0;volatile int underruns=0;volatile long revision=1,dspRevision=0,lastSignal=0,nonZeroSamples=0;volatile int settledMode=-1;long diagnosticAt=0;String playback="not queried",sessions="not queried",inputDevice="unknown",outputDevice="unknown",playingApps="none detected";boolean clientSilenced=false;int visibleSources=0;
 }
 private static final class DialogueUpdate{final DialogueClarity.Settings settings;final long revision;DialogueUpdate(DialogueClarity.Settings s,long r){settings=s;revision=r;}}
 /** S2 (build 3, item 3.1): the dry path for the system-wide route. Null until the first block, so a
  *  stream that never bypasses allocates nothing extra beyond this one field. */
 private BypassCompare.DryPath dryBypass;
 private static final class DynamicsUpdate{final MasterDynamics.Settings settings;final long revision;DynamicsUpdate(MasterDynamics.Settings s,long r){settings=s;revision=r;}}
 private static final class AmbienceUpdate{final AmbienceSteerer.Settings settings;final long revision;AmbienceUpdate(AmbienceSteerer.Settings s,long r){settings=s;revision=r;}}
 private static final class VersionedBank{final BinauralEnhanced.Bank bank;final long revision,ambienceRevision;final int mode;VersionedBank(BinauralEnhanced.Bank b,long r,long ar,int m){bank=b;revision=r;ambienceRevision=ar;mode=m;}}
 public ShellStream(){this(null);}public ShellStream(Context context){supplied=context;attachInterface(null,StreamProtocol.TOKEN);}
 @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException{
  if(code==INTERFACE_TRANSACTION){reply.writeString(StreamProtocol.TOKEN);return true;}
  if(code==StreamProtocol.DESTROY){int uid=Binder.getCallingUid();if(uid!=2000&&uid!=0&&uid!=client)throw new SecurityException("Not helper owner");long identity=Binder.clearCallingIdentity();try{stop(true);}finally{Binder.restoreCallingIdentity(identity);}preparations.shutdownNow();reply.writeNoException();new Thread(()->{try{Thread.sleep(100);}catch(Exception ignored){}System.exit(0);}).start();return true;}
  data.enforceInterface(StreamProtocol.TOKEN);int caller=Binder.getCallingUid();if(client!=-1&&caller!=client)throw new SecurityException("Not helper client");
  if(caller<10000&&caller!=client)throw new SecurityException("Expected app UID");
  long identity=Binder.clearCallingIdentity();try{
   if(code==StreamProtocol.START){String target=data.readString();int uid=data.readInt();String config=data.readString();IBinder owner=data.readStrongBinder();ParcelFileDescriptor fd=data.readInt()!=0?ParcelFileDescriptor.CREATOR.createFromParcel(data):null;String dynamics=data.readString();String dialogue=data.readString();String ambience=data.readString();
    if(client==-1)client=caller;try{start(target,uid,config,owner,fd,dynamics,dialogue,ambience);}catch(Throwable e){error=describe(e);phase="Error";stop(false);phase="Error";}finally{if(fd!=null)try{fd.close();}catch(Exception ignored){}}
   }else if(code==StreamProtocol.UPDATE){String value=data.readString();Session s=current;if(s!=null){final long rev,arev; synchronized(s){rev=++s.revision;s.sceneValue=value;arev=s.ambience.revision;}final boolean amb=s.ambience.settings.enabled;preparations.execute(()->{try{Scene config=Scene.decode(value);BinauralEnhanced.Bank bank=BinauralEnhanced.Bank.prepare(s.data,config,amb);synchronized(s){if(current==s&&s.alive&&rev==s.revision&&arev==s.ambience.revision)s.prepared=new VersionedBank(bank,rev,arev,config.mode);}}catch(Throwable e){error="Scene: "+describe(e);}});}}
   else if(code==StreamProtocol.DIALOGUE){DialogueClarity.Settings settings=DialogueClarity.Settings.decode(data.readString());Session s=current;if(s!=null)synchronized(s){s.dialogue=new DialogueUpdate(settings,s.dialogue.revision+1);}}
   else if(code==StreamProtocol.DYNAMICS){MasterDynamics.Settings settings=MasterDynamics.Settings.decode(data.readString());Session s=current;if(s!=null)synchronized(s){s.dynamics=new DynamicsUpdate(settings,s.dynamics.revision+1);}}
   else if(code==StreamProtocol.AMBIENCE){AmbienceSteerer.Settings settings=AmbienceSteerer.Settings.decode(data.readString());Session s=current;if(s!=null){final long rev,arev;String sceneValue;synchronized(s){s.ambience=new AmbienceUpdate(settings,s.ambience.revision+1);rev=s.revision;arev=s.ambience.revision;sceneValue=s.sceneValue;}if(sceneValue!=null)preparations.execute(()->{try{Scene config=Scene.decode(sceneValue);BinauralEnhanced.Bank bank=BinauralEnhanced.Bank.prepare(s.data,config,settings.enabled);synchronized(s){if(current==s&&s.alive&&rev==s.revision&&arev==s.ambience.revision)s.prepared=new VersionedBank(bank,rev,arev,config.mode);}}catch(Throwable e){error="Ambience: "+describe(e);}});}}
   else if(code==StreamProtocol.HEAD){String value=data.readString();Session s=current;if(s!=null){float[] hd=StreamProtocol.headDecode(value);final boolean en=hd[0]!=0;final float yaw=hd[1];final long rev,arev,hrev;boolean need;synchronized(s){rev=s.revision;arev=s.ambience.revision;need=HeadTracker.needPrepare(en,s.queuedHead,yaw,s.queuedYaw);if(need){s.queuedHead=en;s.queuedYaw=yaw;hrev=++s.headRevision;}else hrev=-1;s.headEnabled=en;s.headYaw=yaw;s.headUpdates++;}if(need)preparations.execute(()->{try{Scene base=Scene.decode(s.sceneValue);if(base==null)return;Scene config=base.copy();if(en)config.facing=HeadTracker.wrap180(config.facing+yaw);BinauralEnhanced.Bank bank=BinauralEnhanced.Bank.prepare(s.data,config,s.ambience.settings.enabled);synchronized(s){if(current==s&&s.alive&&rev==s.revision&&arev==s.ambience.revision&&hrev==s.headRevision){s.prepared=new VersionedBank(bank,rev,arev,config.mode);s.preparedYaw=yaw;s.preparedHead=en;}}}catch(Throwable e){error="Head: "+describe(e);}});}}
   else if(code==StreamProtocol.STOP){Session s=current;if(s!=null)stop(!s.scope.systemWide);}
   else if(code==StreamProtocol.SAFE_STOP)stop(true);
   else if(code==StreamProtocol.STATUS)heartbeat=SystemClock.elapsedRealtime();
   else if(code==StreamProtocol.TEST){Session s=current;if(s!=null)s.testUntil=SystemClock.elapsedRealtime()+2200;}
   else return super.onTransact(code,data,reply,flags);
   reply.writeNoException();reply.writeBundle(status());return true;
  }finally{Binder.restoreCallingIdentity(identity);}
 }
 private Context shellContext()throws Exception{
  if(shell!=null)return shell;
  Looper main=Looper.getMainLooper();if(main==null)throw new IllegalStateException("Shizuku helper has no main Looper");
  if(Looper.myLooper()!=main){FutureTask<Context> task=new FutureTask<>(()->initializeShellContext());new Handler(main).post(task);return task.get(5,TimeUnit.SECONDS);}
  return initializeShellContext();
 }
 private Context initializeShellContext()throws Exception{
  if(shell!=null)return shell;
  if(android.os.Process.myUid()!=2000)throw new SecurityException("Start Shizuku using wireless debugging/ADB (shell UID 2000), not root mode");
  // app_process normally permits hidden APIs. No ordinary app-process exemption is assumed.
  try{Class<?> vm=Class.forName("dalvik.system.VMRuntime");Object runtime=vm.getDeclaredMethod("getRuntime").invoke(null);vm.getDeclaredMethod("setHiddenApiExemptions",String[].class).invoke(runtime,(Object)new String[]{"Landroid/media/","Landroid/app/","Landroid/content/"});}catch(Throwable ignored){}
  Class<?> at=Class.forName("android.app.ActivityThread");Object thread=at.getMethod("currentActivityThread").invoke(null);if(thread==null)thread=at.getMethod("systemMain").invoke(null);
  Context base=supplied;if(base==null)base=(Context)at.getMethod("getSystemContext").invoke(thread);final Context actual=base;
  shell=new ContextWrapper(actual){
   @Override public String getPackageName(){return "com.android.shell";}@Override public String getOpPackageName(){return "com.android.shell";}@Override public Context getApplicationContext(){return this;}
   @Override public AttributionSource getAttributionSource(){return new AttributionSource.Builder(2000).setPackageName("com.android.shell").build();}
   @Override public ApplicationInfo getApplicationInfo(){try{return getPackageManager().getApplicationInfo("com.android.shell",0);}catch(Exception e){return super.getApplicationInfo();}}
  };
  // Supply a real shell-attributed initial Application for framework/vendor constructors.
  Constructor<?> bindConstructor=Class.forName("android.app.ActivityThread$AppBindData").getDeclaredConstructor();bindConstructor.setAccessible(true);Object bind=bindConstructor.newInstance();Field info=bind.getClass().getDeclaredField("appInfo");info.setAccessible(true);info.set(bind,shell.getApplicationInfo());Field bound=at.getDeclaredField("mBoundApplication");bound.setAccessible(true);bound.set(thread,bind);
  Application app=Instrumentation.newApplication(Application.class,shell);Field initial=at.getDeclaredField("mInitialApplication");initial.setAccessible(true);initial.set(thread,app);
  return shell;
 }
 /** Shape-only preflight; does not establish vendor routing or capture permission.
  * Resolve required exclusion/cleanup methods before creating any recorder, track or policy. */
 private void verifyAudioApi()throws Exception{
  apiCheck="checking required audio API shapes";
  try{
   Class<?> rule=Class.forName("android.media.audiopolicy.AudioMixingRule"),rb=Class.forName("android.media.audiopolicy.AudioMixingRule$Builder");
   rb.getConstructor();rb.getMethod("setTargetMixRole",int.class);rb.getMethod("addMixRule",int.class,Object.class);rb.getMethod("excludeMixRule",int.class,Object.class);rb.getMethod("build");
   if(rule.getField("RULE_MATCH_UID").getInt(null)!=4||rule.getField("RULE_MATCH_ATTRIBUTE_USAGE").getInt(null)!=1||rule.getField("MIX_ROLE_PLAYERS").getInt(null)!=0)throw new IllegalStateException("Unexpected AudioMixingRule constants");
   Class<?> mix=Class.forName("android.media.audiopolicy.AudioMix"),mb=Class.forName("android.media.audiopolicy.AudioMix$Builder");mb.getConstructor(rule);mb.getMethod("setFormat",AudioFormat.class);mb.getMethod("setRouteFlags",int.class);mb.getMethod("build");mix.getMethod("getRegistration");if(mix.getField("ROUTE_FLAG_LOOP_BACK").getInt(null)!=2)throw new IllegalStateException("Exclusive loopback constant differs");
   Class<?> policy=Class.forName("android.media.audiopolicy.AudioPolicy"),pb=Class.forName("android.media.audiopolicy.AudioPolicy$Builder");pb.getConstructor(Context.class);pb.getMethod("addMix",mix);pb.getMethod("build");
   Method register=AudioManager.class.getDeclaredMethod("registerAudioPolicyStatic",policy),unregister=AudioManager.class.getDeclaredMethod("unregisterAudioPolicyAsyncStatic",policy);register.setAccessible(true);unregister.setAccessible(true);
   AudioTrack.Builder.class.getMethod("setContext",Context.class);AudioRecord.Builder.class.getMethod("setContext",Context.class);AudioRecord.Builder.class.getMethod("setAudioAttributes",AudioAttributes.class);AudioAttributes.Builder.class.getMethod("setInternalCapturePreset",int.class);AudioAttributes.Builder.class.getMethod("addTag",String.class);
   if(!"fixedVolume".equals(AudioRecord.class.getField("SUBMIX_FIXED_VOLUME").get(null)))throw new IllegalStateException("Remote-submix volume tag differs");
   apiCheck="required API shapes resolved; vendor routing NOT verified";
  }catch(Exception e){apiCheck="FAILED: "+describe(e);throw e;}
 }
 private static Object invoke(Object o,String name,Class<?>[] types,Object... args)throws Exception{return o.getClass().getMethod(name,types).invoke(o,args);}
 private synchronized void start(String target,int uid,String value,IBinder owner,ParcelFileDescriptor fd,String dynamics,String dialogue,String ambience)throws Exception{
  stop(false);error="";phase="Preparing exclusive route";
  if(!PlatformSupport.backgroundEnabled(Build.VERSION.SDK_INT))throw new UnsupportedOperationException(PlatformSupport.requirement()+"; current API "+Build.VERSION.SDK_INT);
  CaptureScope scope=CaptureScope.create(target,uid,client);
  if(fd==null||owner==null)throw new IllegalArgumentException("Missing HRTF bank or owner");Context ctx=shellContext();verifyAudioApi();
  if(!scope.systemWide){String[] names=ctx.getPackageManager().getPackagesForUid(uid);if(names==null||names.length!=1||!target.equals(names[0]))throw new SecurityException("Package UID mismatch/shared UID refused");}
  if(ctx.checkPermission("android.permission.MODIFY_AUDIO_ROUTING",android.os.Process.myPid(),2000)!=PackageManager.PERMISSION_GRANTED)throw new SecurityException("Shizuku shell lacks MODIFY_AUDIO_ROUTING");
  Session s=new Session();s.dialogue=new DialogueUpdate(DialogueClarity.Settings.decode(dialogue),1);s.dynamics=new DynamicsUpdate(MasterDynamics.Settings.decode(dynamics),1);s.ambience=new AmbienceUpdate(AmbienceSteerer.Settings.decode(ambience),1);s.context=ctx;s.target=target;s.uid=uid;s.owner=owner;s.scope=scope;
  synchronized(lifecycle){current=s;}try{
   try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(fd)){s.data=new Binaural.Dataset(in);}Scene config=Scene.decode(value);s.sceneValue=value;s.prepared=new VersionedBank(BinauralEnhanced.Bank.prepare(s.data,config,s.ambience.settings.enabled),1,1,config.mode);
   AudioTrack.Builder tb=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAudioFormat(new AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build()).setTransferMode(AudioTrack.MODE_STREAM);
   AudioTrack.Builder.class.getMethod("setContext",Context.class).invoke(tb,ctx);int min=AudioTrack.getMinBufferSize(48000,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_FLOAT);if(min<0)throw new IllegalStateException("Float stereo output unavailable");s.track=tb.setBufferSizeInBytes(Math.max(8192,min*2)).build();if(s.track.getState()!=AudioTrack.STATE_INITIALIZED)throw new IllegalStateException("AudioTrack not initialized");if(s.track.getChannelCount()!=2||s.track.getSampleRate()!=48000||s.track.getAudioFormat()!=AudioFormat.ENCODING_PCM_FLOAT)throw new IllegalStateException("Unexpected output PCM format; stopped rather than reinterpret samples");
   Class<?> rc=Class.forName("android.media.audiopolicy.AudioMixingRule"),rb=Class.forName("android.media.audiopolicy.AudioMixingRule$Builder");Object ruleBuilder=rb.getConstructor().newInstance();
   invoke(ruleBuilder,"setTargetMixRole",new Class[]{int.class},rc.getField("MIX_ROLE_PLAYERS").getInt(null));
   if(scope.systemWide){
    // Usage inclusion AND UID exclusions: never recapture this app or shell output.
    // No broad render/copy fallback is allowed if exclusion construction fails.
    for(int excluded:scope.excludedUids())invoke(ruleBuilder,"excludeMixRule",new Class[]{int.class,Object.class},rc.getField("RULE_MATCH_UID").getInt(null),Integer.valueOf(excluded));
   }else invoke(ruleBuilder,"addMixRule",new Class[]{int.class,Object.class},rc.getField("RULE_MATCH_UID").getInt(null),Integer.valueOf(uid));
   invoke(ruleBuilder,"addMixRule",new Class[]{int.class,Object.class},rc.getField("RULE_MATCH_ATTRIBUTE_USAGE").getInt(null),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());
   Object rule=invoke(ruleBuilder,"build",new Class[]{});Class<?> mc=Class.forName("android.media.audiopolicy.AudioMix"),mb=Class.forName("android.media.audiopolicy.AudioMix$Builder");Object mixBuilder=mb.getConstructor(rc).newInstance(rule);
   AudioFormat outputFormat=new AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build();invoke(mixBuilder,"setFormat",new Class[]{AudioFormat.class},outputFormat);
   int loopbackOnly=mc.getField("ROUTE_FLAG_LOOP_BACK").getInt(null);if(loopbackOnly!=2)throw new IllegalStateException("Unexpected routing API");invoke(mixBuilder,"setRouteFlags",new Class[]{int.class},loopbackOnly);Object mix=invoke(mixBuilder,"build",new Class[]{});
   s.policyClass=Class.forName("android.media.audiopolicy.AudioPolicy");Class<?> pb=Class.forName("android.media.audiopolicy.AudioPolicy$Builder");Object policyBuilder=pb.getConstructor(Context.class).newInstance(ctx);invoke(policyBuilder,"addMix",new Class[]{mc},mix);s.policy=invoke(policyBuilder,"build",new Class[]{});
   Method register=AudioManager.class.getDeclaredMethod("registerAudioPolicyStatic",s.policyClass);register.setAccessible(true);int result=(Integer)register.invoke(null,s.policy);if(result!=0)throw new IllegalStateException("Exclusive AudioPolicy registration refused: "+result);
   String address=(String)invoke(mix,"getRegistration",new Class[]{});if(address==null||address.length()==0)throw new IllegalStateException("No registered mix address");
   // Equivalent to AudioPolicy.createAudioRecordSink(), with an explicit shell Context.
   // The Android 14/16 factory overload lacks Context; this builder path avoids vendor
   // attribution failures without changing the audio source or falling back to the mic.
   AudioAttributes.Builder ab=new AudioAttributes.Builder();AudioAttributes.Builder.class.getMethod("setInternalCapturePreset",int.class).invoke(ab,8);Method tag=AudioAttributes.Builder.class.getMethod("addTag",String.class);tag.invoke(ab,"addr="+address);tag.invoke(ab,"fixedVolume");
   AudioRecord.Builder recordBuilder=new AudioRecord.Builder();AudioRecord.Builder.class.getMethod("setContext",Context.class).invoke(recordBuilder,ctx);AudioRecord.Builder.class.getMethod("setAudioAttributes",AudioAttributes.class).invoke(recordBuilder,ab.build());
   int recMin=AudioRecord.getMinBufferSize(48000,AudioFormat.CHANNEL_IN_STEREO,AudioFormat.ENCODING_PCM_16BIT);s.record=recordBuilder.setAudioFormat(new AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build()).setBufferSizeInBytes(Math.max(8192,recMin*4)).build();
   if(s.record.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException("Capture AudioRecord not initialized");if(s.record.getChannelCount()!=2||s.record.getSampleRate()!=48000||s.record.getAudioFormat()!=AudioFormat.ENCODING_PCM_16BIT)throw new IllegalStateException("Unexpected capture PCM format; stopped rather than reinterpret samples");
   s.death=()->new Thread(()->stopSession(s,true),"RoomStage owner cleanup").start();owner.linkToDeath(s.death,0);heartbeat=SystemClock.elapsedRealtime();
   s.record.startRecording();if(s.record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("Capture refused to start");s.track.play();phase="Route registered; waiting for PCM";
   s.thread=new Thread(()->pump(s),"RoomStage streaming DSP");s.thread.start();
   Thread watch=new Thread(()->{while(s.alive){try{Thread.sleep(1000);}catch(InterruptedException e){return;}if(current==s&&SystemClock.elapsedRealtime()-heartbeat>10000){error="Client heartbeat lost; route released";stopSession(s,true);return;}}},"RoomStage route watchdog");watch.setDaemon(true);watch.start();
  }catch(Throwable t){stop(false);throw t;}
 }
 private void pump(Session s){try{android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);short[] pcm=new short[512];float[] in=new float[512],out=new float[512];BinauralEnhanced.Processor dsp=new BinauralEnhanced.Processor(s.prepared.bank,s.dynamics.settings,s.dialogue.settings,null);dryBypass=new BypassCompare.DryPath(48000);float testGain=1;long meterAt=0;double inEnergy=0,outEnergy=0;int meterSamples=0;
   while(s.alive){int count=0;while(count<512&&s.alive){int n=s.record.read(pcm,count,512-count,AudioRecord.READ_BLOCKING);if(n<0)throw new IOException("Capture read error "+n);if(n>0)count+=n;}if(!s.alive)break;
    for(int i=0;i<512;i++){in[i]=pcm[i]/32768f;if(pcm[i]!=0)s.nonZeroSamples++;}VersionedBank config=s.prepared;dsp.pending=config.bank;DynamicsUpdate dc=s.dynamics;dsp.dynamicsSettings=dc.settings;DialogueUpdate cc=s.dialogue;dsp.dialogueSettings=cc.settings;AmbienceUpdate am=s.ambience;dsp.ambienceEnabled=am.settings.enabled;dsp.ambienceGainDb=am.settings.gainDb;dsp.process(in,out);if(dryBypass!=null){dryBypass.observeProcessed(out,512);if(BypassCompare.active)dryBypass.render(in,out,512);}s.ambienceApplied=am.revision;s.steerGain=dsp.steerGain;s.dialogueApplied=cc.revision;s.dialogueMix=dsp.dialogue.currentMix;s.dynamicsApplied=dc.revision;s.autoPreampDb=dsp.dynamics.autoPreampDb;s.levelerGain=dsp.dynamics.levelerGain;s.detectorDb=dsp.dynamics.detectorDb;s.targetOutputDb=dsp.dynamics.outputRmsDb;s.referenceOutputDb=dsp.dynamics.referenceRmsDb;s.volumeGainDb=dsp.dynamics.volumeGainDb;s.targetErrorDb=dsp.dynamics.targetErrorDb;s.feedbackDb=dsp.dynamics.feedbackTrimDb;s.targetState=dsp.dynamics.targetState;if(dsp.settled(config.bank)){s.dspRevision=config.revision;s.settledMode=config.mode;}boolean test=SystemClock.elapsedRealtime()<s.testUntil;
    for(int n=0;n<256;n++){testGain+=((test?0:1)-testGain)*.008f;for(int ch=0;ch<2;ch++){int i=2*n+ch;out[i]*=testGain;inEnergy+=in[i]*in[i];outEnergy+=out[i]*out[i];meterSamples++;}}
    int offset=0;while(offset<512&&s.alive){int n=s.track.write(out,offset,512-offset,AudioTrack.WRITE_BLOCKING);if(n<0)throw new IOException("Output write error "+n);offset+=n;}s.frames+=256;s.reduction=dsp.reductionDb;
    long now=SystemClock.elapsedRealtime();if(now-meterAt>=250){s.inputDb=db(inEnergy/Math.max(1,meterSamples));s.outputDb=s.targetOutputDb;if(s.inputDb>-90)s.lastSignal=now;s.underruns=s.track.getUnderrunCount();inEnergy=outEnergy=0;meterSamples=0;meterAt=now;phase=test?"Routing test: processed output silenced":s.inputDb>-90?"Audio received; DSP running (verify silence test)":"NO AUDIO RECEIVED · DSP cannot affect music";}
   }
  }catch(Throwable t){if(s.alive){error=describe(t);stopSession(s,true);phase="Error";}}
 }
 private static float db(double power){return (float)Math.max(-120,10*Math.log10(Math.max(1e-12,power)));}
 private void pauseTarget(Session s){try{MediaSessionManager sessions=(MediaSessionManager)s.context.getSystemService(Context.MEDIA_SESSION_SERVICE);for(MediaController c:sessions.getActiveSessions(null)){
   if(s.scope.systemWide){android.media.session.PlaybackState state=c.getPlaybackState();if(state==null||state.getState()!=android.media.session.PlaybackState.STATE_PLAYING)continue;int uid=s.context.getPackageManager().getApplicationInfo(c.getPackageName(),0).uid;if(uid==s.scope.clientUid||uid==CaptureScope.SHELL_UID)continue;c.getTransportControls().pause();}
   else if(s.target.equals(c.getPackageName()))c.getTransportControls().pause();
  }}catch(Throwable ignored){}}
 private void stop(boolean pause){Session s=current;if(s!=null)stopSession(s,pause);}
 private synchronized void stopSession(Session s,boolean pause){synchronized(lifecycle){if(current!=s)return;current=null;s.alive=false;phase="Stopped";}
  if(pause)pauseTarget(s);if(s.owner!=null&&s.death!=null)try{s.owner.unlinkToDeath(s.death,0);}catch(Throwable ignored){}
  try{if(s.record!=null)s.record.stop();}catch(Throwable ignored){}try{if(s.track!=null){s.track.pause();s.track.flush();}}catch(Throwable ignored){}
  if(s.thread!=null&&s.thread!=Thread.currentThread())try{s.thread.join(500);}catch(InterruptedException ignored){}
  try{if(s.record!=null)s.record.release();}catch(Throwable ignored){}try{if(s.track!=null)s.track.release();}catch(Throwable ignored){}
  if(s.policy!=null){try{Method unreg=AudioManager.class.getDeclaredMethod("unregisterAudioPolicyAsyncStatic",s.policyClass);unreg.setAccessible(true);unreg.invoke(null,s.policy);}catch(Throwable e){error="Route cleanup failed; helper exiting: "+describe(e);android.os.Process.killProcess(android.os.Process.myPid());}}
 }
 private String device(AudioDeviceInfo d){return d==null?"not routed":d.getProductName()+" · type "+d.getType()+" · id "+d.getId();}
 private void updateDiagnostics(Session s){long now=SystemClock.elapsedRealtime();if(now-s.diagnosticAt<2000)return;s.diagnosticAt=now;
  try{s.inputDevice=device(s.record.getRoutedDevice());s.outputDevice=device(s.track.getRoutedDevice());AudioRecordingConfiguration c=s.record.getActiveRecordingConfiguration();s.clientSilenced=c!=null&&c.isClientSilenced();}catch(Throwable t){s.inputDevice="route/silencing query: "+describe(t);}
  try{StringBuilder info=new StringBuilder();int matches=0;AudioManager am=(AudioManager)s.context.getSystemService(Context.AUDIO_SERVICE);for(AudioPlaybackConfiguration c:am.getActivePlaybackConfigurations()){
    if(!(Boolean)c.getClass().getMethod("isActive").invoke(c))continue;int uid=(Integer)c.getClass().getMethod("getClientUid").invoke(c);if(uid==s.scope.clientUid||uid==2000)continue;AudioAttributes a=c.getAudioAttributes();String[] packages=s.context.getPackageManager().getPackagesForUid(uid);String name=packages==null?"unavailable":java.util.Arrays.toString(packages);if(s.scope.selects(uid,a.getUsage()))matches++;
    if(info.length()<1800)info.append(name).append(" uid=").append(uid).append(" usage=").append(a.getUsage()).append(" capturePolicy=").append(a.getAllowedCapturePolicy()).append("; ");
   }s.visibleSources=matches;s.playback=info.length()==0?"No visible active external Android media track (direct/offload or visibility limits possible)":info.toString();
  }catch(Throwable t){s.playback="Playback visibility unavailable: "+describe(t);s.visibleSources=-1;}
  try{StringBuilder info=new StringBuilder(),labels=new StringBuilder();MediaSessionManager manager=(MediaSessionManager)s.context.getSystemService(Context.MEDIA_SESSION_SERVICE);for(MediaController c:manager.getActiveSessions(null)){android.media.session.PlaybackState state=c.getPlaybackState();if(state!=null&&state.getState()==android.media.session.PlaybackState.STATE_PLAYING&&info.length()<1000){info.append(c.getPackageName()).append(" playing; ");String label=StreamProtocol.label(c.getPackageName());labels.append(label.equals("Unknown")?c.getPackageName():label).append("; ");}}s.playingApps=labels.length()==0?"none detected":labels.toString();s.sessions=info.length()==0?"No playing media session exposed":info.toString();}catch(Throwable t){s.sessions="Media-session visibility unavailable: "+describe(t);}
 }
 private Bundle status(){Bundle b=new Bundle();Session s=current;b.putString("phase",phase);b.putInt("androidApi",Build.VERSION.SDK_INT);b.putString("apiReference",PlatformSupport.reference(Build.VERSION.SDK_INT));b.putString("apiCheck",apiCheck);b.putString("error",error);b.putBoolean("active",s!=null&&s.alive);b.putInt("helperUid",android.os.Process.myUid());b.putInt("routeFlags",s==null?0:2);if(s!=null){b.putFloat("targetOutputDb",s.targetOutputDb);b.putFloat("referenceOutputDb",s.referenceOutputDb);b.putFloat("volumeGainDb",s.volumeGainDb);b.putFloat("targetErrorDb",s.targetErrorDb);b.putFloat("feedbackDb",s.feedbackDb);b.putInt("targetState",s.targetState);b.putLong("dialogueRequested",s.dialogue.revision);b.putLong("dialogueApplied",s.dialogueApplied);b.putFloat("dialogueMix",s.dialogueMix);b.putString("dialogueSettings",s.dialogue.settings.encode());b.putBoolean("dialogueEligible",s.prepared!=null&&(s.prepared.mode==Scene.MOVIE_51||s.prepared.mode==Scene.MOVIE_71));b.putLong("dynamicsRequested",s.dynamics.revision);b.putLong("dynamicsApplied",s.dynamicsApplied);b.putString("dynamicsSettings",s.dynamics.settings.encode());b.putLong("ambienceRequested",s.ambience.revision);b.putLong("ambienceApplied",s.ambienceApplied);b.putString("ambienceSettings",s.ambience.settings.encode());b.putBoolean("ambienceEligible",s.prepared!=null&&(s.prepared.mode==Scene.MOVIE_51||s.prepared.mode==Scene.MOVIE_71));b.putFloat("steerGain",s.steerGain);b.putBoolean("headEnabled",s.headEnabled);b.putBoolean("headPrepared",s.preparedHead);b.putFloat("headYaw",s.headYaw);b.putFloat("headPreparedYaw",s.preparedYaw);b.putLong("headUpdates",s.headUpdates);b.putFloat("autoPreampDb",s.autoPreampDb);b.putFloat("levelerGain",s.levelerGain);b.putFloat("detectorDb",s.detectorDb);b.putInt("captureChannels",s.record==null?0:s.record.getChannelCount());b.putInt("captureRate",s.record==null?0:s.record.getSampleRate());b.putInt("preparedMode",s.prepared==null?-1:s.prepared.mode);b.putInt("settledMode",s.settledMode);updateDiagnostics(s);b.putString("playback",s.playback);b.putString("sessions",s.sessions);b.putString("playingApps",s.playingApps);b.putInt("visibleSources",s.visibleSources);b.putString("inputDevice",s.inputDevice);b.putString("outputDevice",s.outputDevice);b.putBoolean("clientSilenced",s.clientSilenced);b.putBoolean("hasSignal",s.lastSignal>0&&SystemClock.elapsedRealtime()-s.lastSignal<1500);b.putLong("nonZeroSamples",s.nonZeroSamples);b.putLong("sceneRequested",s.revision);b.putLong("scenePrepared",s.prepared==null?0:s.prepared.revision);b.putLong("sceneDsp",s.dspRevision);b.putBoolean("routeOpen",true);b.putString("target",s.target);b.putBoolean("systemWide",s.scope.systemWide);b.putInt("excludedClientUid",s.scope.clientUid);b.putInt("excludedHelperUid",CaptureScope.SHELL_UID);b.putInt("targetUid",s.uid);b.putLong("frames",s.frames);b.putFloat("inputDb",s.inputDb);b.putFloat("outputDb",b.getFloat("targetOutputDb",-120));b.putFloat("limiterDb",s.reduction);b.putInt("underruns",s.underruns);b.putBoolean("silenceTest",SystemClock.elapsedRealtime()<s.testUntil);}return b;}
 private static String describe(Throwable t){while(t.getCause()!=null)t=t.getCause();return t.getClass().getSimpleName()+": "+t.getMessage();}
}
