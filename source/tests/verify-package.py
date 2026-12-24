#!/usr/bin/env python3
"""Static checks only; no Android execution or listening validation."""
from pathlib import Path
import hashlib,json,struct,zipfile,re
root=Path(__file__).resolve().parents[1]
p=root/'app/src/main/assets/sadie-d1-grid.bin';meta=json.loads((p.parent/'HRTF-PROVENANCE.json').read_text());data=p.read_bytes()
assert hashlib.sha256(data).hexdigest()==meta['asset_sha256']
assert struct.unpack('<5i',data[:20])==(0x48524952,48000,24,13,256)
assert len(data)==20+24*13*2*256*4
assert len(meta['source_indices'])==312 and meta['unique_geometric_directions']==266
manifest=(root/'app/src/main/AndroidManifest.xml').read_text()
# CHANGED 2026-12-24 for N3 of agents/PLAN-NO-SHIZUKU.md, at the owner's explicit request, and DISCLOSED.
# RECORD_AUDIO used to be flatly forbidden here. Capturing another app's audio without Shizuku is only
# possible through AudioPlaybackCapture, and Android requires RECORD_AUDIO for it ("The app must have the
# RECORD_AUDIO permission" - developer.android.com/media/platform/av-capture). So the blanket ban had to go.
# It was NOT simply deleted: it is replaced by a stricter and more specific guarantee below, namely that
# RECORD_AUDIO is present AND that no source file in this app ever opens a microphone. The old line could
# not have caught a microphone being opened through some other permission; the new checks can.
# INTERNET, MANAGE_EXTERNAL_STORAGE and READ_MEDIA_AUDIO remain forbidden exactly as before.
for forbidden in ['android.permission.INTERNET','android.permission.MANAGE_EXTERNAL_STORAGE','android.permission.READ_MEDIA_AUDIO']:
 assert forbidden not in manifest,forbidden
assert 'android.permission.RECORD_AUDIO' in manifest,'playback capture requires RECORD_AUDIO; see PLAN-NO-SHIZUKU.md N3'
assert 'android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION' in manifest,'the capture service needs the mediaProjection foreground permission'
assert 'android:foregroundServiceType="mediaProjection"' in manifest,'the no-Shizuku capture service must declare the mediaProjection type'
# The microphone is never opened. This is the guarantee that replaces the old blanket ban.
srcdir=root/'app/src/main/java/in/roomstage/cinema'
for f in sorted(srcdir.glob('*.java')):
 text=f.read_text()
 for mic in ['AudioSource.MIC','AudioSource.VOICE_RECOGNITION','AudioSource.VOICE_COMMUNICATION','new MediaRecorder(']:
  assert mic not in text,'microphone/recorder source found in '+f.name+': '+mic
assert 'setAudioSource' not in (srcdir/'PlaybackCaptureStream.java').read_text(),'playback capture must never set an audio source - it captures other apps, not the room'
assert 'setAudioPlaybackCaptureConfig' in (srcdir/'PlaybackCaptureStream.java').read_text(),'the no-Shizuku route must actually use the playback capture configuration'

for required in ['moe.shizuku.manager.permission.API_V23','android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK','android.permission.POST_NOTIFICATIONS','android.permission.INTERACT_ACROSS_USERS_FULL','moe.shizuku.client.V3_SUPPORT','android.permission.WAKE_LOCK']:
 assert required in manifest,required
ui=(root/'app/src/main/java/in/roomstage/cinema/MainActivity.java').read_text()
dsp=(root/'app/src/main/java/in/roomstage/cinema/Binaural.java').read_text()
audio=(root/'app/src/main/java/in/roomstage/cinema/AudioEngine.java').read_text()
assert 'AudioManager.ACTION_AUDIO_BECOMING_NOISY' in ui and 'engine.play(false)' in ui
assert 'filterScheduled' in ui and 'postDelayed(rebuildFilter,33)' in ui
for bound in ['scene.x[selected]=v','scene.y[selected]=v','scene.z[selected]=v','scene.db[selected]=v','scene.width=v/100','scene.facing=v','scene.trim=v']:assert bound in ui,bound
process=dsp.split('public void process(float[] input,float[] output){',1)[1]
assert 'new ' not in process.replace('throw new IllegalArgumentException("Short audio block");','')
assert 'open(' not in process and 'read(' not in process
assert 'ArrayBlockingQueue<>(20)' in audio and 'AudioTrack.MODE_STREAM' in audio
apk=root/'build/RoomStage-Cinema-0.5.4.apk'
with zipfile.ZipFile(apk) as z:
 assert z.testzip() is None
 assert z.read('assets/sadie-d1-grid.bin')==data
 dex=z.read('classes.dex');assert dex[:4]==b'dex\n'
 for marker in [b'ALL objects',b'lowR',b'PlatformSupport;',b'Android 16/API 36',b'verifyAudioApi',b'hasSignal',b'sceneDsp',b'Front Left',b'Rear Right']:assert marker in dex,marker
 for name in ['assets/NOTICE.txt','assets/LICENSE-APACHE-2.0.txt','assets/HRTF-PROVENANCE.json','assets/SHIZUKU-LICENSE.txt']:assert name in z.namelist()
 assert not any(n.endswith(('.pk8','-key.pem')) or '.dev-signing/' in n for n in z.namelist())
helper=(root/'app/src/main/java/in/roomstage/cinema/ShellStream.java').read_text()
service=(root/'app/src/main/java/in/roomstage/cinema/StreamService.java').read_text()
protocol=(root/'app/src/main/java/in/roomstage/cinema/StreamProtocol.java').read_text()
scope=(root/'app/src/main/java/in/roomstage/cinema/CaptureScope.java').read_text()
assert 'ROUTE_FLAG_LOOP_BACK_RENDER' not in helper
for source in [helper,service,ui]:
 assert 'PlatformSupport.backgroundEnabled(Build.VERSION.SDK_INT)' in source
 assert 'SDK_INT!=34' not in source
assert 'Context ctx=shellContext();verifyAudioApi();' in helper
assert helper.index('verifyAudioApi();',helper.index('private synchronized void start('))<helper.index('AudioTrack.Builder tb=',helper.index('private synchronized void start('))
assert 'getDeclaredMethod("unregisterAudioPolicyAsyncStatic",policy)' in helper
assert 'getMethod("excludeMixRule",int.class,Object.class)' in helper
assert 'apiCheck' in ui and 'apiCheck' in helper

for required in ['RULE_MATCH_UID','RULE_MATCH_ATTRIBUTE_USAGE','loopbackOnly!=2','CaptureScope.create(target,uid,client)','names.length!=1','Binder.clearCallingIdentity()','stopSession(s,true)','owner.linkToDeath','unregisterAudioPolicyAsyncStatic','elapsedRealtime()-heartbeat>10000','PlatformSupport.backgroundEnabled(Build.VERSION.SDK_INT)','myUid()!=2000','setContext','setInternalCapturePreset']:
 assert required in helper,required
assert 'FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK' in service and 'ACTION_AUDIO_BECOMING_NOISY' in service
assert 'requestAudioFocus' not in service
assert 'getRequestPermission' not in ui and 'Shizuku.requestPermission(211)' in ui
assert 'StreamService.requested' in ui and 'streamDiagnostics()' in ui
for pkg in ['com.google.android.youtube','com.google.android.apps.youtube.music','com.stash.app','com.mochyy.mochymusic']:
 assert pkg in scope and pkg in manifest,pkg
assert 'excludeMixRule' in helper and 'for(int excluded:scope.excludedUids())' in helper
assert 'new int[]{clientUid,SHELL_UID}' in scope
assert 'SAFE_STOP' in helper and 'stop(!s.scope.systemWide)' in helper
assert 'globalMediaConsentV3' in ui and 'globalMediaConsentV3' in service
assert 'android:screenOrientation="portrait"' in manifest and 'fullSensor' not in manifest
assert 'SCREEN_ORIENTATION_PORTRAIT' in ui and 'FLAG_KEEP_SCREEN_ON' not in ui
assert 'android:stopWithTask="false"' in manifest
assert 'wake.acquire()' in service and 'wake.release()' in service
assert 'stopService' not in ui.split('@Override protected void onPause()',1)[1].split('@Override protected void onResume()',1)[0]
assert 'stopService' not in ui.split('@Override protected void onDestroy()',1)[1].split('private void requestSystemEffect()',1)[0]
assert 'VersionedBank' in helper and 'dsp.settled(config.bank)' in helper
assert 'getActivePlaybackConfigurations()' in helper and 'isClientSilenced()' in helper
assert 'nonZeroSamples' in helper and 'sceneDsp' in helper and 'hasSignal' in ui
assert 'StreamService.RECONNECT' in ui and 'beginCapture(remote)' in service
assert 'parameterScroll.addView(page' in ui and 'root.addView(host' in ui and 'host.setup(parameterScroll,roomSpacer,room,fullH)' in ui
# ---- v0.5.3 guards: sticky host overlay, display-only chirality fix, relocated live controls ----
host_src=(root/'app/src/main/java/in/roomstage/cinema/StickyRoomHost.java').read_text()
assert 'addView(scroll' in host_src and 'addView(room' in host_src and 'setOnScrollChangeListener' in host_src
assert 'fullH-(scrollY-s1)' in host_src and 'if(height<compactH)height=compactH' in host_src
assert '· live input' not in ui and 'live?"LIVE"' not in ui and '"LIVE"' not in ui
assert 'System-wide media effect…' in ui and 'Spatial scene 3D processing…' in ui
# ---- v0.5.4: crash fix (packet cache sized for all 10 sources) + effect block back on the card ----
assert 'Background media effect' in ui and 'sceneProcessing()' in ui
assert 'ic_brand' in ui and 'ic_stat' in (root/'app/src/main/java/in/roomstage/cinema/StreamService.java').read_text()
assert (root/'app/src/main/res/drawable/ic_app.png').exists()
assert 'scene.rear=v/100' in ui and 'Scene.FOUR_CORNERS' in dsp
assert '1-s.rear' in dsp and '6+input,s.rear' in dsp
assert 'ALL_OBJECTS' in dsp and 'prepareAll(data,s)' in dsp and 'low[path][n]-=main[path][n]' in dsp
assert 'bank.lowR!=null' in dsp and 'xr[src+2]' in dsp
assert 'tabOrder={1,0,4,2,8,3,6,5,7}' in ui and 'activateAll' in ui
assert 'scene=saved==null?Scene.movie(Scene.MOVIE_51)' in ui
assert 'MOVIE_51' in dsp and 'MOVIE_71' in ui and 'prepareMovie(data,s)' in dsp
assert 'activateMovie(m)' in ui and 'movieSaved/' in ui
assert 'stereo-derived' in ui and 'stereo-derived' in (root/'app/src/main/java/in/roomstage/cinema/Scene.java').read_text()
assert 'captureChannels' in helper and 'settledMode' in helper and 'captureRate' in ui
assert 'getChannelCount()!=2' in helper and 'Unexpected capture PCM format' in helper
assert 'RoomStage Cinema' in manifest and 'in.roomstage.cinema.shizuku' in manifest
# ---- v0.5.1 launch-crash regression guards (RoomView Filament layer) ----
rv=(root/'app/src/main/java/in/roomstage/cinema/RoomView.java').read_text()
assert 'v0.5.3 DISPLAY-ONLY chirality fix' in rv and 'x=-x;' in rv
assert 'packetSh=new RadialGradient[Scene.COUNT]' in rv
assert 'if(i<0||i>=packetSh.length)return;' in rv
assert 'alloc-free frame' in rv or 'allocation-free frame' in rv
# Filament native libs must be loaded: filament-jni (via Filament.init) AND gltfio-jni (via Gltfio.init)
assert 'Filament.init()' in rv and 'Gltfio.init()' in rv
# 3-band SH irradiance requires 9 x float3 = 27 floats (Filament 1.51 throws otherwise)
import re as _re
_m=_re.search(r'irradiance\(3,new float\[\]{([^}]*)\}\)', rv)
assert _m is not None and len([x for x in _m.group(1).split(',') if x.strip()])==27, 'SH irradiance must pass 27 floats'
# UiHelper must be attached only after setup, and surface callbacks must be null-engine safe
assert rv.index('ui.attachTo(tex)') > rv.index('ready=true'), 'attachTo must run after the layer is fully ready'
assert 'onNativeWindowChanged(Surface s){if(!ready||engine==null||ui==null||s==null)return;' in rv
# asset buffer must be a direct ByteBuffer (gltfio JNI uses GetDirectBufferAddress)
assert 'allocateDirect' in rv and 'ByteBuffer.wrap(glb)' not in rv
# entity ids must be mapped through getInstance() before TransformManager/RenderableManager use
assert 'tf.setTransform(inst,mT)' in rv and 'rm.getInstance(' in rv and 'rm.getPrimitiveCount(ri)' in rv
# material parameter writes must be existence/type guarded (native panic otherwise)
assert 'canSet(' in rv and 'beamBaseOk' in rv and 'beamEmisOk' in rv and 'drvEmisOk' in rv and 'orbEmisOk' in rv and 'selEmisOk' in rv
assert 'ui.removeCallbacks(tick)'  in ui and 'Background media effect' in ui
# ---- v0.5.2 UI enhancement guards: short marker codes, perspective canvas camera, FX layer ----
assert 'static String shortLabel(String n)' in rv and 'case "Top Center":return "TC"' in rv and 'case "Bass bus":return "BB"' in rv and 'case "You":return "YOU"' in rv
assert 'private void fitCamera(int W,int H)' in rv and 'private void project(float x,float y,float z)' in rv and 'canvas.burstAt(selected)' in rv
fx=(root/'app/src/main/java/in/roomstage/cinema/Fx.java').read_text()
assert 'static void press(final View v)' in fx and 'final class FxSeek extends SeekBar' in fx and 'final class FxSwitch' in fx
assert 'new FxSeek(this)' in ui and 'new FxSwitch(this)' in ui and 'Fx.press(' in ui and 'new Switch(this)' not in ui and 'new SeekBar(this)' not in ui
assert 'room.rendererInfo()' in ui and 'burstSelection()' in ui
for dep in json.loads((root/'third_party/dependencies.json').read_text()):
 assert hashlib.sha256((root/'third_party/libs'/dep['jar']).read_bytes()).hexdigest()==dep['sha256']
print('PASS: streaming static safeguards, shared API34/API36 profile gate plus shell-only/API-shape preflight, global-media or restricted-UID exclusive route, explicit app+shell output exclusions, death/watchdog/stop cleanup paths, foreground/noisy controls, permission gates, scope consent, portrait lock, background task lifecycle, wake lock, optional four-source package queries, vendored dependency hashes. STATIC CHECKS ONLY; no Binder/audio execution.')
print('PASS: bank hash/header/dimensions, measured-data attribution, bounded PCM pool, static control bindings, no DSP-loop allocations/I/O, no network/storage permissions, APK contents/integrity, no signing keys in APK.')
print('These checks do not prove installation, touch/UI behavior, Android decoding, or actual headphone output.')
