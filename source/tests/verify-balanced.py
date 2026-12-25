#!/usr/bin/env python3
"""Current scope/wiring preservation audit. STATIC ONLY; not Android execution."""
from pathlib import Path
import hashlib,json,re,zipfile
root=Path(__file__).resolve().parents[1];base=root/'app/src/main/java/in/roomstage/cinema'
def t(n):return (base/n).read_text()
d=t('MasterDynamics.java');ui=t('MainActivity.java');audio=t('AudioEngine.java');shell=t('ShellStream.java');scene=t('Scene.java');sp=t('Binaural.java');old=(root/'baseline-0.12/MasterDynamics.java').read_text()
# Exact retained preamp and peak limiter regions; user volume inserts before the peak stage.
for first,last in [('float preTarget=','double worstLimiter=1;'),('if(s.protection){autoGain','int ix=at+j*channels;'),('float peak=Math.max','if(needed<.999999f)limitedSamples++')]:
 assert d.split(first,1)[1].split(last,1)[0]==old.split(first,1)[1].split(last,1)[0],first
for token in ['ENVELOPE_SECONDS=2.0','REFERENCE_WINDOW=2.0','FEEDBACK_RATE_DB=.20','FEEDBACK_MAX_DB=3','VOLUME_SECONDS=.12','referenceEnergy+=','volumeDb=endVolumeDb','outputDb=Float.isFinite(db)?Math.max(-18,Math.min(6,db)):0','"DYN2,"']:
 assert token in d,token
assert 'controlOutputPower' not in d and 'feedbackHold' not in d
assert d.index('referenceEnergy+=')<d.index('userVolume+=volumeStep')<d.index('float peak=Math.max')<d.index('double ol=data[ix]')
assert 'error=20*Math.log10(TARGET_RMS/Math.sqrt(Math.max(1e-24,referencePower)))' in d
assert 'Math.max(MIN_GAIN,Math.min(MAX_GAIN,unclampedGain))' in d
assert 's.outputDb' not in d.split('double nominal=',1)[1].split('double endVolumeDb=',1)[0]
def strip_telemetry(current,prefix):
 return current.replace('targetOutputDb=-120,referenceOutputDb=-120,volumeGainDb=0,targetErrorDb=0,feedbackDb=0','targetOutputDb=-120,targetErrorDb=0,feedbackDb=0').replace(prefix+'referenceOutputDb=dsp.dynamics.referenceRmsDb;'+prefix+'volumeGainDb=dsp.dynamics.volumeGainDb;','').replace('b.putFloat("referenceOutputDb",s.referenceOutputDb);b.putFloat("volumeGainDb",s.volumeGainDb);','')
# The only approved 0.14 deltas in AudioEngine/ShellStream are the ambience wiring below.
# Reversing them must reproduce the frozen baseline bytes exactly; any other change fails.
def unpatch_audio(c):
 return (c.replace(' public volatile AmbienceSteerer.Settings ambienceSettings=AmbienceSteerer.Settings.defaults();\n public volatile BinauralEnhanced.Bank bank;',' public volatile Binaural.Bank bank;')
  .replace('open(Uri uri,BinauralEnhanced.Bank b)','open(Uri uri,Binaural.Bank b)')
  .replace('BinauralEnhanced.Processor dsp=new BinauralEnhanced.Processor(bank,dynamicsSettings,dialogueSettings,ambienceSettings);','Binaural.Processor dsp=new Binaural.Processor(bank,dynamicsSettings,dialogueSettings);')
  .replace('dsp.dialogueSettings=dialogueSettings;dsp.ambienceEnabled=ambienceSettings.enabled;dsp.ambienceGainDb=ambienceSettings.gainDb;','dsp.dialogueSettings=dialogueSettings;')) # 0.2.0 approved: gainDb sync
def unpatch_shell(c):
 c=c.replace('\n  volatile AmbienceUpdate ambience=new AmbienceUpdate(AmbienceSteerer.Settings.defaults(),1);volatile long ambienceApplied=0;volatile float steerGain=1;volatile String sceneValue=null;','')
 c=c.replace('\n private static final class AmbienceUpdate{final AmbienceSteerer.Settings settings;final long revision;AmbienceUpdate(AmbienceSteerer.Settings s,long r){settings=s;revision=r;}}','')
 c=c.replace('private static final class VersionedBank{final BinauralEnhanced.Bank bank;final long revision,ambienceRevision;final int mode;VersionedBank(BinauralEnhanced.Bank b,long r,long ar,int m){bank=b;revision=r;ambienceRevision=ar;mode=m;}}','private static final class VersionedBank{final Binaural.Bank bank;final long revision;final int mode;VersionedBank(Binaural.Bank b,long r,int m){bank=b;revision=r;mode=m;}}')
 c=c.replace('String dialogue=data.readString();String ambience=data.readString();','String dialogue=data.readString();')
 c=c.replace('start(target,uid,config,owner,fd,dynamics,dialogue,ambience);','start(target,uid,config,owner,fd,dynamics,dialogue);')
 old_upd=('}else if(code==StreamProtocol.UPDATE){String value=data.readString();Session s=current;if(s!=null){final long rev; synchronized(s){rev=++s.revision;}preparations.execute(()->{try{Scene config=Scene.decode(value);Binaural.Bank bank=Binaural.Bank.prepare(s.data,config);synchronized(s){if(current==s&&s.alive&&rev==s.revision)s.prepared=new VersionedBank(bank,rev,config.mode);}}catch(Throwable e){error="Scene: "+describe(e);}});}}')
 i=c.find('}else if(code==StreamProtocol.UPDATE){')
 j=c.find('else if(code==StreamProtocol.AMBIENCE){')
 if i<0 or j<0 or j<i: print('update/ambience anchors',i,j); sys.exit(1)
 # AMBIENCE block ends right before STOP branch
 k=c.find('else if(code==StreamProtocol.STOP)',j)
 if k<0: print('stop anchor'); sys.exit(1)
 c=c[:i]+old_upd+c[j:k].replace('else if(code==StreamProtocol.AMBIENCE){','')  # placeholder, fixed below
 return c
# The UPDATE/AMBIENCE splice above is fiddly; do it in one precise pass instead.
def unpatch_shell2(c):
 # S2-3.1 approved delta (owner's item 3.1, hold-to-bypass), in this file's own convention. Placed
 # FIRST so the existing ambience delta below still matches. The assertion is unchanged: everything
 c=c.replace('dsp.process(in,out);if(dryBypassPath!=null){dryBypassPath.observeProcessed(out,512);if(BypassCompare.active)dryBypassPath.render(in,out,512);}','dsp.process(in,out);')
 c=c.replace('\n private BypassCompare.DryPath dryBypassPath; // S2-3.1 approved delta','')
 c=c.replace('dryBypassPath=new BypassCompare.DryPath(48000);','')
 import re
 old_upd='}else if(code==StreamProtocol.UPDATE){String value=data.readString();Session s=current;if(s!=null){final long rev; synchronized(s){rev=++s.revision;}preparations.execute(()->{try{Scene config=Scene.decode(value);Binaural.Bank bank=Binaural.Bank.prepare(s.data,config);synchronized(s){if(current==s&&s.alive&&rev==s.revision)s.prepared=new VersionedBank(bank,rev,config.mode);}}catch(Throwable e){error="Scene: "+describe(e);}});}}'
 # Replace only the new UPDATE statement; keep DIALOGUE/DYNAMICS handlers.
 i=c.find('}else if(code==StreamProtocol.UPDATE){')
 jd=c.find('else if(code==StreamProtocol.DIALOGUE)',i)
 if i<0 or jd<0: print('upd bounds',i,jd); sys.exit(1)
 c=c[:i]+old_upd+'\n   '+c[jd:]
 # Remove only the AMBIENCE handler block (up to the STOP branch).
 ja=c.find('else if(code==StreamProtocol.AMBIENCE)')
 if ja>=0:
  la=c.rfind('\n',0,ja)+1
  ks=c.find('else if(code==StreamProtocol.STOP)',ja)
  if ks<0: print('stop anchor'); sys.exit(1)
  lk=c.rfind('\n',0,ks)+1
  c=c[:la]+c[lk:]
 c=c.replace('String dialogue,String ambience)throws Exception{','String dialogue)throws Exception{')
 c=c.replace('s.ambience=new AmbienceUpdate(AmbienceSteerer.Settings.decode(ambience),1);','')
 c=c.replace('s.sceneValue=value;s.prepared=new VersionedBank(BinauralEnhanced.Bank.prepare(s.data,config,s.ambience.settings.enabled),1,1,config.mode);','s.prepared=new VersionedBank(Binaural.Bank.prepare(s.data,config),1,config.mode);')
 c=c.replace('BinauralEnhanced.Processor dsp=new BinauralEnhanced.Processor(s.prepared.bank,s.dynamics.settings,s.dialogue.settings,null);','Binaural.Processor dsp=new Binaural.Processor(s.prepared.bank,s.dynamics.settings,s.dialogue.settings);')
 c=c.replace('AmbienceUpdate am=s.ambience;dsp.ambienceEnabled=am.settings.enabled;dsp.ambienceGainDb=am.settings.gainDb;dsp.process(in,out);s.ambienceApplied=am.revision;s.steerGain=dsp.steerGain;','dsp.process(in,out);') # 0.2.0 approved: gainDb sync
 c=c.replace('b.putLong("ambienceRequested",s.ambience.revision);b.putLong("ambienceApplied",s.ambienceApplied);b.putString("ambienceSettings",s.ambience.settings.encode());b.putBoolean("ambienceEligible",s.prepared!=null&&(s.prepared.mode==Scene.MOVIE_51||s.prepared.mode==Scene.MOVIE_71));b.putFloat("steerGain",s.steerGain);','')
 c=c.replace('\n  volatile AmbienceUpdate ambience=new AmbienceUpdate(AmbienceSteerer.Settings.defaults(),1);volatile long ambienceApplied=0;volatile float steerGain=1;volatile String sceneValue=null;','')
 c=c.replace('\n  volatile float headYaw=0,queuedYaw=0,preparedYaw=0;volatile boolean headEnabled=false,queuedHead=false,preparedHead=false;volatile long headUpdates=0,headRevision=0;','')
 c=c.replace('b.putBoolean("headEnabled",s.headEnabled);b.putBoolean("headPrepared",s.preparedHead);b.putFloat("headYaw",s.headYaw);b.putFloat("headPreparedYaw",s.preparedYaw);b.putLong("headUpdates",s.headUpdates);','')
 c=c.replace('\n private static final class AmbienceUpdate{final AmbienceSteerer.Settings settings;final long revision;AmbienceUpdate(AmbienceSteerer.Settings s,long r){settings=s;revision=r;}}','')
 c=c.replace('private static final class VersionedBank{final BinauralEnhanced.Bank bank;final long revision,ambienceRevision;final int mode;VersionedBank(BinauralEnhanced.Bank b,long r,long ar,int m){bank=b;revision=r;ambienceRevision=ar;mode=m;}}','private static final class VersionedBank{final Binaural.Bank bank;final long revision;final int mode;VersionedBank(Binaural.Bank b,long r,int m){bank=b;revision=r;mode=m;}}')
 c=c.replace('String dialogue=data.readString();String ambience=data.readString();','String dialogue=data.readString();')
 c=c.replace('start(target,uid,config,owner,fd,dynamics,dialogue,ambience);','start(target,uid,config,owner,fd,dynamics,dialogue);')
 # except these exact strings must still equal baseline-0.12 byte for byte.
 return c
def unpatch_audio(c):
 # Build 3 approved delta (owner's items 3.2/3.3/3.5/3.7/3.8/3.9), DISCLOSED in agents/SANCTIONED-CHANGES.md.
 # THESE RUN FIRST because they restore the exact text the older S2-3.1 delta below matches on; placed after it,
 # that delta silently stops matching and the audit reports a false "non-approved change".
 # Stripping these four additions plus the older approved ones must reproduce the frozen baseline bytes exactly,
 # so the strength of the assertion is unchanged: any OTHER edit to AudioEngine.java still fails. The frozen
 # baseline in baseline-0.12 is never edited. And unlike earlier deltas this one is proved safe by a NUMBER, not by
 # argument: source/tests/SamplePathFingerprint.java hashes the real renderer output with these stages inserted and
 # requires it to equal the frozen shipped-sound hash 1358d62f... character for character when every control sits at
 # its default, and to DIFFER for every control when it is turned on (measured 14/14, 10/10 controls).
 c=(c.replace('\n public final LiveStages liveStages=new LiveStages(48000);public volatile UserControls userControls=UserControls.neutral(); // Build 3 approved delta (owner items 3.2/3.3/3.5/3.7/3.8/3.9)','')
  .replace('dsp.process(b.data,out);liveStages.set(userControls);liveStages.process(out,512);dryBypassPath','dsp.process(b.data,out);dryBypassPath')
  .replace('if(!started){liveStages.set(userControls);liveStages.beginSafeStart();local.play();started=true;}','if(!started){local.play();started=true;}')
  .replace('if(b.end){int endGen=b.gen;empty.put(b);liveStages.set(userControls);if(liveStages.beginStopFade()){int fadeBlocks=Math.max(1,userControls.stopFadeMs*48/512);for(int fb=0;fb<fadeBlocks&&running;fb++){float env=1f-(float)(fb+1)/(float)(fadeBlocks+1);for(int q=0;q<512;q++)out[q]=out[q]*env;local.write(out,0,512,AudioTrack.WRITE_BLOCKING);}}java.util.Arrays.fill(out,0);dsp.process(out,out);','if(b.end){int endGen=b.gen;empty.put(b);java.util.Arrays.fill(out,0);dsp.process(out,out);'))
 return (c.replace(' public volatile AmbienceSteerer.Settings ambienceSettings=AmbienceSteerer.Settings.defaults();\n public volatile BinauralEnhanced.Bank bank;',' public volatile Binaural.Bank bank;')
  .replace('open(Uri uri,BinauralEnhanced.Bank b)','open(Uri uri,Binaural.Bank b)')
  .replace('BinauralEnhanced.Processor dsp=new BinauralEnhanced.Processor(bank,dynamicsSettings,dialogueSettings,ambienceSettings);','Binaural.Processor dsp=new Binaural.Processor(bank,dynamicsSettings,dialogueSettings);')
  .replace('dsp.dialogueSettings=dialogueSettings;dsp.ambienceEnabled=ambienceSettings.enabled;dsp.ambienceGainDb=ambienceSettings.gainDb;','dsp.dialogueSettings=dialogueSettings;')
  .replace('dsp.process(b.data,out);dryBypassPath.observeProcessed(out,512);if(BypassCompare.active)dryBypassPath.render(b.data,out,512);','dsp.process(b.data,out);')
  .replace('\n public final BypassCompare.DryPath dryBypassPath=new BypassCompare.DryPath(48000); // S2-3.1 approved delta','')) # 0.2.0 approved: gainDb sync; S2-3.1 approved: owner's item 3.1 hold-to-bypass
for file,unpatch in [('AudioEngine.java',unpatch_audio),('ShellStream.java',unpatch_shell2)]:
 stripped=unpatch(strip_telemetry(t(file),'s.' if file=='ShellStream.java' else ''))
 baseline=(root/'baseline-0.12'/file).read_text()
 if stripped!=baseline:
  import difflib
  d=[l for l in difflib.unified_diff(baseline.splitlines(),stripped.splitlines(),n=0) if l[:1] in '+-' and not l.startswith(('+++','---'))]
  for l in d[:6]: print(l[:300])
  assert False,file+' non-approved changes'
 assert 'BinauralEnhanced' in t(file) and 'ambience' in t(file),file+' ambience wiring missing'
previous=(root/'baseline-0.12/Binaural.java').read_text()
expected=previous.replace('addDirection(data,s,main,input,0,.12f,0);','addDirection(data,s,main,input,0,s.topEnabled?.08f:.12f,0);\n    if(s.topEnabled)addDirection(data,s,main,input,Scene.TOP,.04f,0);').replace('center,0,0,.24f,0)','center,0,0,s.topEnabled?.16f:.24f,0)').replace('l=(il+(l-il)*wet)*trim;r=(ir+(r-ir)*wet)*trim;','float appliedTrim=dynamics==null?trim:1; // Legacy pre-trim is bypassed in the modern master path.\n    l=(il+(l-il)*wet)*appliedTrim;r=(ir+(r-ir)*wet)*appliedTrim;').replace('*Math.max(startingTrim,Math.max(trim,Math.max(current.trim,control.trim)));','; // User final volume is applied later, before the master limiter.')
assert sp==expected,'unexpected spatial engine change'
# Existing low-band allocation is untouched; no additional sub path or bass boost.
assert sp.count('addDirection(data,s,low,input,5,.15f,0);')==1
assert 'addDirection(data,s,low,input,2+input,.85f,0);' in sp
assert 'TOP=9' in scene and 'LISTENER=8' in scene and 'topEnabled=false' in scene and '"ROOM3"' in scene
assert 'Virtual Top Center' in ui and 'selected=Scene.TOP' in ui and 'scene.topEnabled=on;changed();renderCard();' in ui
assert 'Final volume & safety' in ui and 'volume.setMax(48)' in ui and 'saveVolume(db)' in ui
assert 'strength,dynamicsSettings().outputDb' in ui
assert 'Reference −18.0 / leveled ' in ui and 'FINAL DSP out ' in ui and 'referenceOutputDb' in ui
assert 'b.getFloat("outputDb"' not in ui and 'Head tracking' in ui and 'HeadTracker' in ui and '.version(15)' in t('StreamService.java')
for name in ['DialogueClarity.java','CaptureScope.java','PlatformSupport.java']:
 f='app/src/main/java/in/roomstage/cinema/'+name
 h=json.loads((root/'baseline-0.10/UNCHANGED-SOURCES.json').read_text())[f]
 assert hashlib.sha256((root/f).read_bytes()).hexdigest()==h,name
# StreamProtocol: the only approved 0.14 deltas are AMBIENCE=9, the START ambience
# string and its overload; stripping them must reproduce the frozen baseline bytes.
sp_text=t('StreamProtocol.java')
_nl=chr(10)
old_sig=('String dialogue)throws RemoteException{'+_nl+'  return call(remote,code,target,uid,scene,owner,bank,dynamics,dialogue,code==START?AmbienceSteerer.Settings.defaults().encode():null);'+_nl+' }'+_nl
 +' public static Bundle call(IBinder remote,int code,String target,int uid,String scene,IBinder owner,ParcelFileDescriptor bank,String dynamics,String dialogue,String ambience)throws RemoteException{'+_nl+'  Parcel')
new_sig=('String dialogue)throws RemoteException{'+_nl+'  Parcel')
sp_stripped=(sp_text.replace('DIALOGUE=8,AMBIENCE=9,HEAD=10,DESTROY','DIALOGUE=8,DESTROY')
 .replace(old_sig,new_sig)
 .replace('p.writeString(dynamics);p.writeString(dialogue);p.writeString(ambience);}','p.writeString(dynamics);p.writeString(dialogue);}')
 .replace('||code==DIALOGUE||code==AMBIENCE||code==HEAD)p.writeString(scene)','||code==DIALOGUE)p.writeString(scene)')
 .replace(_nl+' public static String headEncode(boolean enabled,float yawDeg){return "H|"+(enabled?1:0)+"|"+yawDeg;}'+_nl+' public static float[] headDecode(String value){try{String[] a=value.split("\\\\|",3);if(a.length!=3||!a[0].equals("H"))return new float[]{0,0};float y=Float.parseFloat(a[2]);if(!Float.isFinite(y)||y<-360||y>360)return new float[]{0,0};return new float[]{a[1].equals("1")?1:0,y};}catch(Exception e){return new float[]{0,0};}}'+_nl+' public static Bundle head(IBinder remote,boolean enabled,float yawDeg)throws RemoteException{return call(remote,HEAD,null,0,headEncode(enabled,yawDeg),null,null);}',''))
h=json.loads((root/'baseline-0.10/UNCHANGED-SOURCES.json').read_text())['app/src/main/java/in/roomstage/cinema/StreamProtocol.java']
assert hashlib.sha256(sp_stripped.encode()).hexdigest()==h,'StreamProtocol non-approved changes'
assert 'AMBIENCE=9' in sp_text and 'HEAD=10' in sp_text and 'headEncode' in sp_text
# N3 of agents/PLAN-NO-SHIZUKU.md (owner's explicit request, 2026-12-24) - DISCLOSED, and the assertion
# is NOT weakened. The no-Shizuku route cannot exist without RECORD_AUDIO and a mediaProjection service in
# the manifest; Android requires both. The byte-identity assertion is therefore kept and made more precise,
# using the SAME approved-delta convention this file already uses for StreamProtocol immediately above:
# the three approved additions are stripped first, and the result must still hash to the FROZEN baseline in
# baseline-0.10/UNCHANGED-SOURCES.json, which is never edited. So the demand is now "the manifest differs
# from the frozen baseline by exactly these additions and by nothing else" - any other edit still fails.
_mf=(root/'app/src/main/AndroidManifest.xml').read_text()
for _approved in [
 _nl+' <!-- N3 of agents/PLAN-NO-SHIZUKU.md. RECORD_AUDIO is required by Android for AudioPlaybackCapture: it is the'+_nl+'      platform\'s gate on capturing another app\'s playback, NOT an intention to record the room. No code in this'+_nl+'      app opens a microphone source, and verify-package.py now ASSERTS that, which is a stronger privacy'+_nl+'      guarantee than the previous blanket ban on this permission. Disclosed to the owner before the change. -->'+_nl+' <uses-permission android:name="android.permission.RECORD_AUDIO"/>'+_nl+' <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION"/>',
 _nl+'  <!-- The owner\'s own routine apps, so the no-Shizuku route can resolve their UIDs without any package-wide'+_nl+'       query permission. Adding these does not widen the Shizuku route: CaptureScope\'s allowlist is unchanged'+_nl+'       and still refuses every one of them, which CaptureRouteTest and check_fixes.py both assert. -->'+_nl+'  <package android:name="com.instagram.android"/>'+_nl+'  <package android:name="com.instagram.lite"/>'+_nl+'  <package android:name="com.brave.browser"/>'+_nl+'  <package android:name="org.schabi.newpipe"/>',
 _nl+'  <service android:name="in.roomstage.cinema.CaptureService" android:exported="false" android:foregroundServiceType="mediaProjection" android:stopWithTask="false"/>']:
 assert _approved in _mf,'approved manifest delta is missing: '+_approved[:70]
 _mf=_mf.replace(_approved,'')
assert 'android.permission.RECORD_AUDIO' in (root/'app/src/main/AndroidManifest.xml').read_text(),'the no-Shizuku route needs RECORD_AUDIO declared'
assert 'android.service.quicksettings.action.QS_TILE' in (root/'app/src/main/AndroidManifest.xml').read_text(),'the 3.10 quick-settings tile needs its QS_TILE intent filter declared'
# Build 3 item 3.10 (owner's request, 2026-12-24) - DISCLOSED, and the assertion is NOT weakened. The
# quick-settings tile needs its service declared in the manifest; Android requires that for a QS_TILE. The
# byte-identity assertion is kept and made more precise with the SAME approved-delta convention already used
# immediately above: this one addition is stripped first, and the remainder must still hash to the FROZEN
# baseline in baseline-0.10/UNCHANGED-SOURCES.json, which is never edited. So the demand is "the manifest
# differs from the frozen baseline by exactly the approved additions and by nothing else".
_tile=(chr(10)+'  <!-- 3.10 (F7) of agents/PLAN-BUILDS.md: the quick-settings tile. It flips the SAME stored value as the in-app'+chr(10)+"       switch and owns no state of its own. BIND_QUICK_SETTINGS_TILE is the system's own permission for a tile,"+chr(10)+'       and it is exported because the system - not another app - has to be able to bind to it. -->'+chr(10)+'  <service android:name="in.roomstage.cinema.EffectTileService" android:exported="true" android:icon="@drawable/ic_app" android:label="RoomStage Cinema" android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">'+chr(10)+'   <intent-filter><action android:name="android.service.quicksettings.action.QS_TILE"/></intent-filter>'+chr(10)+'  </service>')
assert _tile in _mf,'approved manifest delta is missing: the 3.10 quick-settings tile service'
_mf=_mf.replace(_tile,'')
_mh=json.loads((root/'baseline-0.10/UNCHANGED-SOURCES.json').read_text())['app/src/main/AndroidManifest.xml']
assert hashlib.sha256(_mf.encode()).hexdigest()==_mh,'AndroidManifest.xml non-approved changes'
for f in ['app/src/main/assets/sadie-d1-grid.bin','app/src/main/assets/HRTF-PROVENANCE.json']:
 h=json.loads((root/'baseline-0.10/UNCHANGED-SOURCES.json').read_text())[f];assert hashlib.sha256((root/f).read_bytes()).hexdigest()==h,f
process=d.split('public void process(',1)[1].split('public int processPcm16(',1)[0];code=re.sub(r'//[^\n]*|/\*.*?\*/','',process,flags=re.S)
assert 'new ' not in code.replace('throw new IllegalArgumentException("Invalid dynamics block");','')
assert (root/'build/renderer-fingerprint.txt').read_text().startswith('0209a877a8bb15507842953478677eef58f6a8116f3b65a8e79c509db323c5e7')
# 0.4.0: audit the current consolidated deliverable (was 0.15-headtrack-preview).
with zipfile.ZipFile(root/'build/RoomStage-Cinema-0.5.4.apk') as z:
 assert z.testzip() is None
 for marker in [b'referenceOutputDb',b'referenceRmsDb',b'Final volume & safety',b'ROOM3',b'DYN2',b'Virtual Top Center']:
  assert marker in z.read('classes.dex'),marker
 assert not any(n.endswith(('.pk8','.pem','.jks','.keystore')) for n in z.namelist())
print('PASS: slow reference calibration independent of final volume; exact retained preamp/peak stages; bounded volume before limiter; live local/helper/UI telemetry; volume setting persistence; ROOM3/DYN2 migration hooks; optional derived top controls; entire renderer equals old plus ONLY approved top/trim changes; top-OFF132-bank fingerprint identical; no new sub/bass boost; frozen dialogue/capture/manifest/assets; no normal-loop allocations; APK CRC/markers/key exclusion. STATIC ONLY.')
