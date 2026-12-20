#!/usr/bin/env python3
"""Source-signature audit ONLY: no Android execution, no runtime permission/routing proof."""
from pathlib import Path
import hashlib,json,re
root=Path(__file__).resolve().parents[1]
r=root/'third_party/api-references/android16'
refs=json.loads((r/'references.json').read_text())
for ref in refs:
 assert '/android-16.0.0_r1/' in ref['url']
 assert hashlib.sha256((r/ref['file']).read_bytes()).hexdigest()==ref['sha256'],ref['file']
patterns={
 'AudioMixingRule.java':[r'RULE_MATCH_UID\s*=\s*0x1\s*<<\s*2',r'RULE_MATCH_ATTRIBUTE_USAGE\s*=\s*0x1',r'setTargetMixRole\(@MixRole int mixRole\)',r'addMixRule\(int rule, Object property\)',r'excludeMixRule\(int rule, Object property\)'],
 'AudioMix.java':[r'ROUTE_FLAG_LOOP_BACK\s*=\s*0x1\s*<<\s*1',r'MIX_TYPE_PLAYERS\s*=\s*0',r'Builder\(@NonNull AudioMixingRule rule\)',r'getRegistration\(\)',r'setRouteFlags\(@RouteFlags int routeFlags\)'],
 'AudioPolicy.java':[r'Builder\(Context context\)',r'addMix\(@NonNull AudioMix mix\)',r'context.getAttributionSource\(\)',r'"addr="\s*\+\s*mix.getRegistration\(\)',r'addTag\(AudioRecord.SUBMIX_FIXED_VOLUME\)'],
 'AudioManager.java':[r'static int registerAudioPolicyStatic\(@NonNull AudioPolicy policy\)',r'static void unregisterAudioPolicyAsyncStatic\(@NonNull AudioPolicy policy\)',r'policy.getAttributionSource\(\)'],
 'AudioRecord.java':[r'Builder setContext\(@NonNull Context context\)',r'Builder setAudioAttributes\(@NonNull AudioAttributes attributes\)',r'SUBMIX_FIXED_VOLUME\s*=\s*"fixedVolume"',r'context.getAttributionSource\(\)'],
 'AudioTrack.java':[r'Builder setContext\(@NonNull Context context\)',r'context.getAttributionSource\(\)'],
 'AudioAttributes.java':[r'Builder setInternalCapturePreset\(int preset\)',r'Builder addTag\(String tag\)'],
 'ActivityThread.java':[r'class AppBindData',r'AppBindData mBoundApplication',r'Application mInitialApplication',r'ActivityThread currentActivityThread\(\)',r'ActivityThread systemMain\(\)',r'ContextImpl getSystemContext\(\)'],
 'AndroidManifest.xml':['android.permission.MODIFY_AUDIO_ROUTING','android.permission.RECORD_AUDIO','android.permission.MEDIA_CONTENT_CONTROL'],
}
count=0
for name,tests in patterns.items():
 source=(r/name).read_text()
 for pattern in tests:
  assert re.search(pattern,source),f'{name}: {pattern}'
  count+=1
print(f'PASS: pinned Android 16 source SHA-256 for {len(refs)} files and {count} source signature/constant/attribution checks. SOURCE AUDIT ONLY; reflection/access, OEM behavior and audio routing NOT executed.')
