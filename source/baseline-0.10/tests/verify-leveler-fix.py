#!/usr/bin/env python3
"""Focused 0.10 static integration checks; no Android execution."""
from pathlib import Path
import hashlib,zipfile
root=Path(__file__).resolve().parents[1];base=root/'app/src/main/java/in/roomstage/cinema'
def text(n):return (base/n).read_text()
dyn=text('MasterDynamics.java');renderer=text('Binaural.java');ui=text('MainActivity.java');service=text('StreamService.java');helper=text('ShellStream.java')
old=(root/'baseline-0.9/MasterDynamics.java').read_text()
# All final peak protection and preamp code is identical: only the level controller is changed.
for first,last in [('float preTarget=','double worstLimiter=1;'),('double autoEnd=','for(int j=0;j<n;j++){'),('if(s.protection){autoGain','int ix=at+j*channels;'),('int ix=at+j*channels;','levelerGain=(float)gain;')]:
 assert dyn.split(first,1)[1].split(last,1)[0]==old.split(first,1)[1].split(last,1)[0],first
for token in ['MEASURE_SECONDS=.010','DETECTOR_ATTACK=.008','DETECTOR_RELEASE=.35','GAIN_ATTACK=.012','GAIN_RECOVERY=1.5','RECOVERY_HOLD=.20','SILENCE_REARM=.60','SILENCE_RETURN=.15','GAIN_DEADBAND_DB=.35','MIN_GAIN=.178f','MAX_GAIN=2f','CEILING=.944f','RELEASE_SECONDS=.08','STEP=32']:
 assert token in dyn,token
assert 'Math.sqrt(controlPower)*autoGain' in dyn
assert 'rmsPower+=(power-rmsPower)' in dyn # slow meter not driving gain now
assert 'silentFrames>=' in dyn and 'else if(leveling&&!rmsReady&&gain>1)' in dyn
process=dyn.split('public void process(',1)[1].split('public int processPcm16(',1)[0]
code=__import__('re').sub(r'//[^\n]*|/\*.*?\*/','',process,flags=__import__('re').S)
assert 'new ' not in code.replace('throw new IllegalArgumentException("Invalid dynamics block");','')
for bad in ['Thread.sleep','synchronized','getSharedPreferences','FileInputStream','System.gc']:
 assert bad not in process,bad
for f,expected in __import__('json').loads((root/'baseline-0.9/UNCHANGED-SOURCES.json').read_text()).items():
 assert hashlib.sha256((root/f).read_bytes()).hexdigest()==expected,f
assert 'new Binaural.Processor(bank,dynamicsSettings,dialogueSettings)' in text('AudioEngine.java')
assert 'new Binaural.Processor(s.prepared.bank,s.dynamics.settings,s.dialogue.settings)' in helper
assert '.version(10)' in service and 'StreamHelper.v3' in text('StreamProtocol.java')
assert 'levelerFixNotice' in ui and 'Fast loudness reduction' in ui
assert 'dialogue' in ui and 'DYN1' in dyn
with zipfile.ZipFile(root/'build/RoomStage-Cinema-0.10-LevelerFix-preview.apk') as z:
 assert z.testzip() is None
 dex=z.read('classes.dex')
 for token in [b'MasterDynamics;',b'DialogueClarity;',b'0.10 Leveler Fix',b'controlPower']:
  assert token in dex,token
 assert not any(n.endswith(('.pk8','.pem','.jks','.keystore')) for n in z.namelist())
# Same source sequence harness executed against the old and new production modules.
import re,math
oldlog=(root/'build/old-leveler-sequence-results.txt').read_text();newlog=(root/'build/new-leveler-sequence-results.txt').read_text()
pattern=r'protection-on quiet10s->loud RMS 50-100ms = ([0-9.]+)'
oldr=float(re.search(pattern,oldlog).group(1));newr=float(re.search(pattern,newlog).group(1))
assert newr < oldr*.3 and abs(20*math.log10(newr/(10**(-18/20))))<2
pattern=r'gain after 2s silence = ([0-9.]+)'
assert float(re.search(pattern,newlog).group(1))<1.001
assert float(re.search(pattern,oldlog).group(1))>1.9
print('PASS: same-harness quiet/loud and pause comparison: new 50–100ms RMS is closer to target; stale positive boost is removed after sustained silence. Synthetic only.')
print('PASS: corrective controller constants/state handling; exact existing peak-limiter/knee/preamp code sections; frozen renderer/dialogue/scope/platform/manifest and source hashes; actual local/helper paths; helper version/update warning; no normal-loop allocation/I/O; APK identity/CRC/private-key exclusion. STATIC ONLY.')
