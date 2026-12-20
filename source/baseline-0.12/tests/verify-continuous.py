#!/usr/bin/env python3
"""Static code/wiring/preservation checks, not Android execution."""
from pathlib import Path
import hashlib,json,re,zipfile
root=Path(__file__).resolve().parents[1];base=root/'app/src/main/java/in/roomstage/cinema'
def text(n):return (base/n).read_text()
dyn=text('MasterDynamics.java');ui=text('MainActivity.java');helper=text('ShellStream.java');audio=text('AudioEngine.java');service=text('StreamService.java')
old=(root/'baseline-0.11/MasterDynamics.java').read_text()
for first,last in [('float preTarget=','double worstLimiter=1;'),('double autoEnd=','for(int j=0;j<n;j++){'),('if(s.protection){autoGain','int ix=at+j*channels;'),('int ix=at+j*channels;','if(needed<.999999f)limitedSamples++')]:
 assert dyn.split(first,1)[1].split(last,1)[0]==old.split(first,1)[1].split(last,1)[0],first
for token in ['OUTPUT_WINDOW=.20,CONTROL_WINDOW=.010','FEEDBACK_SECONDS=.025','FEEDBACK_RATE_DB=240.0','GAIN_RECOVERY=.010','outputEnergy+=','measuredOutputPower=outputEnergy/n','controlOutputPower+=(measuredOutputPower-controlOutputPower)','controlError=20*Math.log10(TARGET_RMS/Math.sqrt(Math.max(1e-24,controlOutputPower)))','feedbackDb+delta','unclampedGain=Math.pow(10,feedbackDb/20)','if(guardDb<feedbackDb-3)','fullTarget&&audible&&rmsReady&&outputReady','peakBlocked','controlReady=false','20*Math.log10(MIN_GAIN),Math.min(20*Math.log10(MAX_GAIN)']:
 assert token in dyn,token
for forbidden in ['feedbackHold','FEEDBACK_MAX_DB','SETTLING=','lastNominalDb','RECOVERY_HOLD']:
 assert forbidden not in dyn,forbidden
assert dyn.index('data[ix]=Math.max')<dyn.index('double ol=data[ix]')<dyn.index('measuredOutputPower=outputEnergy/n')
assert 'fullTarget=leveling&&s.strength>=.999f' in dyn
assert 'targetDialogInfo.setText(dynamicsStatus())' in ui
assert 'BOOST LIMIT' in ui and 'PARTIAL STRENGTH' in ui and ' / DSP out ' in ui
assert 'fast 10 ms envelope' in ui and 'continuousOutputNotice' in ui and '.version(12)' in service
assert 'SETTLING after input change' not in ui
assert 'Control ' in ui and '"feedbackDb"' in ui
# Exactly one shared live output source for main, Dynamics and diagnostics.
assert 'b.getFloat("outputDb"' not in ui
assert ui.count('b.getFloat("targetOutputDb",-120)')>=2
assert 's.outputDb=s.targetOutputDb' in helper
assert 'b.putFloat("outputDb",b.getFloat("targetOutputDb",-120));' in helper
assert audio==(root/'baseline-0.11/AudioEngine.java').read_text()
previous=(root/'baseline-0.11/ShellStream.java').read_text()
assert helper==previous.replace('s.outputDb=db(outEnergy/Math.max(1,meterSamples));','s.outputDb=s.targetOutputDb;').replace('b.putFloat("outputDb",s.outputDb);','b.putFloat("outputDb",b.getFloat("targetOutputDb",-120));')
process=dyn.split('public void process(',1)[1].split('public int processPcm16(',1)[0]
code=re.sub(r'//[^\n]*|/\*.*?\*/','',process,flags=re.S)
assert 'new ' not in code.replace('throw new IllegalArgumentException("Invalid dynamics block");','')
for f,h in json.loads((root/'baseline-0.10/UNCHANGED-SOURCES.json').read_text()).items():
 assert hashlib.sha256((root/f).read_bytes()).hexdigest()==h,f
assert 'new Binaural.Processor(bank,dynamicsSettings,dialogueSettings)' in audio
assert 'new Binaural.Processor(s.prepared.bank,s.dynamics.settings,s.dialogue.settings)' in helper
with zipfile.ZipFile(root/'build/RoomStage-Cinema-0.12-ContinuousOutput-preview.apk') as z:
 assert z.testzip() is None
 dex=z.read('classes.dex')
 for token in [b'MasterDynamics;',b'targetOutputDb',b'controlOutputPower',b'continuous output leveler']:
  assert token in dex,token
 assert not any(n.endswith(('.pk8','.pem','.jks','.keystore')) for n in z.namelist())
print('PASS: full-authority actual-output control without settling/recovery hold; bounded correction, downward-only onset guard and peak/silence anti-windup; shared honest output meter; live dialog/main/helper wiring; exact peak-protection code preservation; frozen renderer/dialogue/scope/manifest; local path unchanged; helper path only meter aliases changed; helper version12; no normal-loop allocation; APK markers/CRC/key exclusion. STATIC ONLY.')
