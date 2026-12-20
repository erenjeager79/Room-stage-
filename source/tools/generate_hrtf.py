#!/usr/bin/env python3
"""Rebuild the bundled measured grid from the exact SADIE II SOFA archive.
Requires numpy and h5py (scipy is not required; selected source indices are pinned).
Usage: python3 tools/generate_hrtf.py [path/to/D1_HRIR_SOFA.zip]
Without a path, downloads the source archive to ~/.cache/roomstage/.
"""
import hashlib,io,json,struct,sys,urllib.request,zipfile
from pathlib import Path
import h5py,numpy as np
root=Path(__file__).resolve().parents[1]
meta=json.loads((root/'app/src/main/assets/HRTF-PROVENANCE.json').read_text())
if len(sys.argv)>1:p=Path(sys.argv[1])
else:
 p=Path.home()/'.cache/roomstage/D1_HRIR_SOFA.zip';p.parent.mkdir(parents=True,exist_ok=True)
 if not p.exists():
  url='https://zenodo.org/api/records/12092466/files/D1_HRIR_SOFA.zip/content'
  print('Downloading',url)
  with urllib.request.urlopen(url,timeout=180) as r:p.write_bytes(r.read())
b=p.read_bytes()
if hashlib.sha256(b).hexdigest()!=meta['archive_sha256']:raise SystemExit('Source archive hash mismatch')
with zipfile.ZipFile(io.BytesIO(b)) as z, h5py.File(io.BytesIO(z.read(meta['member'])),'r') as f:
 source=f['Data.IR'][:];data=source[meta['source_indices']].astype('<f4')
 assert float(f['Data.SamplingRate'][0])==48000 and data.shape==(312,2,256)
 assert np.all(f['Data.Delay'][:]==0)
 data*=np.float64(meta['common_linear_gain'])
 payload=struct.pack('<5i',0x48524952,48000,24,13,256)+data.tobytes()
if hashlib.sha256(payload).hexdigest()!=meta['asset_sha256']:raise SystemExit('Rebuilt bank differs; check numpy conversion behavior')
out=root/'app/src/main/assets/sadie-d1-grid.bin';out.write_bytes(payload)
print('Exact bank reproduced:',out.name,len(payload),'bytes, SHA-256',meta['asset_sha256'])
