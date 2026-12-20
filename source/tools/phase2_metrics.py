#!/usr/bin/env python3
"""Phase-2 metrics v2: A (discrete per-speaker HRIR truth) vs B0/B1/Bprod.
Tone files: slots detected from the INPUT by per-channel activity -> ground-truth
azimuth per slot (no schedule guessing). Program files: fixed analysis windows.
Output: /home/user/phase2-render/metrics.json + markdown on stdout."""
import wave, json, math, os, sys
import numpy as np

SR = 48000
import os
WORK = os.environ.get("PHASE2_WORK", "/home/user/phase2-render/work")
SRC  = os.environ.get("PHASE2_SRC", "/tmp/sample/wav")
SPEC_N = 1 << 18
EDGE = 0.05          # shrink slot edges (s) to skip fades

MAPS = {2:[2,3], 3:[2,3,0], 4:[2,3,6,7], 5:[2,3,0,6,7], 6:[2,3,0,5,6,7],
        7:[2,3,0,5,6,7,-1], 8:[2,3,0,5,1,4,6,7]}
def scene_az(mode, idx):
    if idx == 0: return 0.0
    if idx == 2: return 30.0
    if idx == 3: return -30.0
    if idx == 5: return 0.0
    if idx == 1: return 90.0
    if idx == 4: return -90.0
    if idx == 6: return 150.0 if mode == 7 else 110.0
    if idx == 7: return -150.0 if mode == 7 else -110.0
    return None

def read_wav(path):
    with wave.open(path, "rb") as w:
        assert w.getsampwidth() == 2 and w.getframerate() == SR, path
        ch, n = w.getnchannels(), w.getnframes()
        raw = w.readframes(n)
    x = np.frombuffer(raw, dtype="<i2").astype(np.float32) / 32768.0
    return x.reshape(-1, ch)

def detect_slots(x, ch_map, mode):
    """-> list of (s, e, scene_idx) using per-frame dominant channel."""
    nfr = max(1, (len(x) - 2400) // 1200)
    hop, win = 1200, 2400
    e = np.empty((nfr, x.shape[1]))
    for i in range(nfr):
        seg = x[i*hop:i*hop+win].astype(np.float64)
        e[i] = np.sqrt(np.mean(seg*seg, axis=0))
    thr = 0.10 * e.max()
    dom = np.where(e.max(axis=1) > thr, e.argmax(axis=1), -1)
    slots, s = [], None
    for i in range(nfr):
        d = dom[i]
        if s is None:
            if d >= 0: s = (i, d)
        else:
            if d != s[1]:
                if i - s[0] >= 6 and s[1] >= 0:
                    slots.append((s[0]*0.025, i*0.025, s[1]))
                s = (i, d) if d >= 0 else None
    if s is not None and nfr - s[0] >= 6 and s[1] >= 0:
        slots.append((s[0]*0.025, nfr*0.025, s[1]))
    out = []
    for a, b, c in slots:
        if b - a < 0.20: continue
        a2, b2 = a + EDGE, b - EDGE
        if b2 - a2 < 0.12: continue
        scene = ch_map[c] if c < len(ch_map) else None
        out.append((round(a2,3), round(b2,3), scene))
    return out

def slot_f0(w):
    m = w[:,0].astype(np.float64) + w[:,1].astype(np.float64)
    if len(m) < 64: return None
    S = np.abs(np.fft.rfft(m*np.hanning(len(m))))
    fr = np.fft.rfftfreq(len(m), 1/SR)
    k = int(np.argmax(S[1:])) + 1
    return float(fr[k])

def rms(x): return float(np.sqrt(np.mean(np.square(x.astype(np.float64)))) if len(x) else 0.0)
def db(x): return 20*math.log10(max(x, 1e-12))
def ild(w): return db(rms(w[:,0])) - db(rms(w[:,1]))

def itd_tone(w, f0):
    m = w[len(w)//4: 3*len(w)//4]
    if len(m) < 64 or f0 is None: return None
    win = np.hanning(len(m))
    FL = np.fft.rfft(m[:,0].astype(np.float64)*win)
    FR = np.fft.rfft(m[:,1].astype(np.float64)*win)
    k = int(round(f0*(len(m)/SR)))
    if k < 1 or k >= len(FL): return None
    if abs(FL[k]) < 1e-8 or abs(FR[k]) < 1e-8: return None
    dphi = np.angle(FL[k]) - np.angle(FR[k])
    dphi = (dphi + np.pi) % (2*np.pi) - np.pi
    return dphi/(2*np.pi*f0)

def itd_env(w):
    m = w[len(w)//4: 3*len(w)//4]
    if len(m) > 4*SR: m = m[:4*SR]
    m = m.astype(np.float64)
    if len(m) < 512: return None
    n = len(m)
    def env(sig):
        S = np.fft.fft(sig, 2*n)
        h = np.zeros(2*n); h[0] = h[n] = 1; h[1:n] = 1
        return np.abs(np.fft.ifft(S*h))
    eL, eR = env(m[:,0]), env(m[:,1])
    eL -= eL.mean(); eR -= eR.mean()
    if rms(eL) < 1e-9 or rms(eR) < 1e-9: return None
    maxlag = int(0.002*SR)
    L = len(eL)
    N = 1 << (2*L-1).bit_length()
    C = np.fft.irfft(np.fft.rfft(eL, N)*np.conj(np.fft.rfft(eR, N)), N)
    lags = np.arange(-maxlag, maxlag+1)
    seg = np.array([C[l % N] for l in lags])
    i = int(np.argmax(np.abs(seg)))
    if 0 < i < len(seg)-1:
        y0,y1,y2 = seg[i-1], seg[i], seg[i+1]
        den = (y0 - 2*y1 + y2)
        d = (y0-y2)/(2*den) if den != 0 else 0
    else:
        d = 0
    return (lags[i] + d)/SR

BANDS = [(30,60),(60,120),(120,250),(250,500),(500,1000),(1000,2000),
         (2000,4000),(4000,8000),(8000,16000)]
def band_energies(w):
    m = w.astype(np.float64)
    if len(m) > SPEC_N: m = m[:SPEC_N]
    n = len(m)
    if n < 32: return None, None
    S = (np.abs(np.fft.rfft(m[:,0]*np.hanning(n)))**2 +
         np.abs(np.fft.rfft(m[:,1]*np.hanning(n)))**2)
    fr = np.fft.rfftfreq(n, 1/SR)
    out = []
    for lo,hi in BANDS:
        mask = (fr>=lo)&(fr<hi)
        out.append(float(S[mask].sum()))
    return out, float(max(out))

def analyze(tag, mode, tone):
    A  = read_wav(f"{WORK}/{tag}-A.wav")
    B0 = read_wav(f"{WORK}/{tag}-B0.wav")
    B1 = read_wav(f"{WORK}/{tag}-B1.wav")
    BP = read_wav(f"{WORK}/{tag}-Bprod.wav")
    res = {"tag": tag, "mode": mode}
    res["level_db"] = {k: round(db(rms(x)),3) for k,x in
                       [("A",A),("B0",B0),("B1",B1),("Bprod",BP)]}
    res["level_delta_b0"] = round(abs(db(rms(A))-db(rms(B0))),3)

    if tone:
        inp = read_wav(f"{SRC}/{tone}.wav")
        slots = detect_slots(inp, MAPS[inp.shape[1]], mode)
        dn = read_wav(f"{WORK}/{tag}-IN.wav")   # stereo downmix actually fed to the app
        slot_rows = []
        for (s,e,scene) in slots:
            wa, wb = A[int(s*SR):int(e*SR)], B0[int(s*SR):int(e*SR)]
            if len(wa) < 64: continue
            # Downmix-silence validity guard (disclosed): some corpus slots (LFE-only tones)
            # are EXCLUDED from the stereo downmix by design; the stereo-input app then
            # correctly renders digital silence there, and pipeline A (discrete speakers,
            # LFE included) does not. Spectral/ILD comparison against A is undefined for
            # such slots -> flagged, reported with absolute levels, and skipped by the gate.
            dseg = dn[int(s*SR):int(e*SR)]
            din_db = db(rms(dseg)) if len(dseg) else -400.0
            silent = din_db < -80.0
            f0 = slot_f0(wa)
            ia, ib = ild(wa), ild(wb)
            ta, tb = itd_tone(wa,f0), itd_tone(wb,f0)
            truth = scene_az(mode, scene) if scene is not None else None
            row = {"t": f"{s:.2f}-{e:.2f}", "scene": scene, "az": truth, "f0": round(f0,1) if f0 else None,
                   "in_downmix_db": round(din_db,1), "downmix_silent": silent,
                   "ild_A": round(ia,2), "ild_B0": round(ib,2), "dILD": round(ib-ia,2),
                   "itd_A_us": (None if ta is None else round(ta*1e6,1)),
                   "dITD_us": (None if ta is None or tb is None else round((tb-ta)*1e6,1)),
                   "dom_truth": (None if truth is None or abs(ia) < 1.0 else
                                 bool((truth > 0) == (ia > 0)) if truth != 0 else None),
                   "dom_A_B0": (None if abs(ia) < 1.0 else bool((ia>0)==(ib>0)))}
            # spectral (relative threshold; skipped for downmix-silent slots)
            ea, peak_a = band_energies(wa)
            eb, _ = band_energies(wb)
            if ea and peak_a and not silent:
                diffs = [10*math.log10(max(b,1e-20)) - 10*math.log10(max(a,1e-20))
                         for a,b in zip(ea,eb)
                         if 10*math.log10(max(a,1e-20)) > 10*math.log10(max(peak_a,1e-20)) - 40]
                if diffs:
                    row["spec_mean"] = round(float(np.mean(diffs)),2)
                    row["spec_max"] = round(float(np.max(np.abs(diffs))),2)
            slot_rows.append(row)
        res["slots"] = slot_rows
    else:
        # program windows (from corpus audit: active regions)
        wins = {"dtshra": [(1.0,43.0)], "ddplus": [(34,44),(44.5,54.5),(55,65),(65.5,75.5),(76,82)],
                "atmosT": [(1,57)], "atmosE": [(1,57)], "core": [(0.5,6.0)]}[tag]
        slot_rows = []
        for (s,e) in wins:
            wa, wb = A[int(s*SR):int(e*SR)], B0[int(s*SR):int(e*SR)]
            ia, ib = ild(wa), ild(wb)
            ta, tb = itd_env(wa), itd_env(wb)
            ea, peak_a = band_energies(wa); eb, _ = band_energies(wb)
            row = {"t": f"{s}-{e}", "ild_A": round(ia,2), "ild_B0": round(ib,2),
                   "dILD": round(ib-ia,2),
                   "itd_A_us": (None if ta is None else round(ta*1e6,1)),
                   "dITD_us": (None if ta is None or tb is None else round((tb-ta)*1e6,1)),
                   "dom_A_B0": (None if abs(ia) < 1.0 else bool((ia>0)==(ib>0)))}
            if ea and peak_a:
                diffs = [10*math.log10(max(b,1e-20)) - 10*math.log10(max(a,1e-20))
                         for a,b in zip(ea,eb)
                         if 10*math.log10(max(a,1e-20)) > 10*math.log10(max(peak_a,1e-20)) - 40]
                if diffs:
                    row["spec_mean"] = round(float(np.mean(diffs)),2)
                    row["spec_max"] = round(float(np.max(np.abs(diffs))),2)
            slot_rows.append(row)
        res["slots"] = slot_rows

    # ambience effect + low band + corr (whole file)
    d_all = db(rms(B1)) - db(rms(B0))
    def band_sum(x, lo=None, hi=None, cap=SPEC_N):
        m = x[:min(len(x), cap)].astype(np.float64)
        S = (np.abs(np.fft.rfft(m[:,0]*np.hanning(len(m))))**2 +
             np.abs(np.fft.rfft(m[:,1]*np.hanning(len(m))))**2)
        fr = np.fft.rfftfreq(len(m), 1/SR)
        mask = np.ones_like(fr, dtype=bool)
        if lo is not None: mask &= fr>=lo
        if hi is not None: mask &= fr<hi
        return float(S[mask].sum())
    hfB1 = band_sum(B1, lo=2000); hfB0 = band_sum(B0, lo=2000)
    res["ambience_delta_db"] = round(d_all,3)
    res["ambience_hf_delta_db"] = round(10*math.log10(max(hfB1,1e-20)) - 10*math.log10(max(hfB0,1e-20)),3)
    loB0 = band_sum(B0, hi=120); loA = band_sum(A, hi=120)
    res["lowband_delta_db"] = round(10*math.log10(max(loB0,1e-20)) - 10*math.log10(max(loA,1e-20)),2)
    a2, b2 = A.ravel(), B0.ravel()
    n = min(len(a2), len(b2), SR*60)
    res["corr_A_B0"] = round(float(np.corrcoef(a2[:n], b2[:n])[0,1]),3)
    return res

def main():
    tone = {"stereo":"stereo","lcr":"center","quad":"quad","s50":"surround50",
            "s51":"surround51","s61":"surround61","s71":"surround71"}
    modes = {"stereo":5,"lcr":5,"quad":5,"s50":5,"s51":5,"s61":5,"s71":7,
             "dtshra":5,"ddplus":7,"atmosT":7,"atmosE":7,"core":5}
    out = []
    for t in ["stereo","lcr","quad","s50","s51","s61","s71","dtshra","ddplus","atmosT","atmosE","core"]:
        print(f"analyzing {t}...", flush=True)
        out.append(analyze(t, modes[t], tone.get(t)))
    with open(os.environ.get("PHASE2_METRICS", "/home/user/phase2-render/metrics.json"),"w") as f:
        json.dump(out, f, indent=1)

    print("\n=== LEVEL (matched: B0 must equal A) ===")
    for r in out:
        print(f"{r['tag']:8s} A={r['level_db']['A']:8.3f} B0={r['level_db']['B0']:8.3f} delta={r['level_delta_b0']:.3f} dB")
    print("\n=== SLOTS ===")
    for r in out:
        print(f"--- {r['tag']} mode{r['mode']}  amb dRMS={r['ambience_delta_db']:+.3f} dB  "
              f"HF={r['ambience_hf_delta_db']:+.3f} dB  low<120={r['lowband_delta_db']:+.2f} dB  corr={r['corr_A_B0']}")
        for s in r["slots"]:
            dt = "" if s.get("dom_truth") is None else ("T-OK" if s["dom_truth"] else "T-BAD")
            da = "" if s.get("dom_A_B0") is None else ("A-OK" if s["dom_A_B0"] else "A-BAD")
            az = s.get("az")
            print(f"  {s['t']:>14s} az={str(az):>6s} f0={str(s.get('f0')):>6s} "
                  f"ILD A={s['ild_A']:+6.2f} B0={s['ild_B0']:+6.2f} d={s['dILD']:+6.2f} "
                  f"ITD A={str(s['itd_A_us']):>7s} d={str(s['dITD_us']):>7s} {dt} {da}"
                  + (f" spec m={s['spec_mean']:+.1f} max={s['spec_max']:.1f}" if 'spec_mean' in s else ""))
    dild = [abs(s["dILD"]) for r in out for s in r["slots"]]
    ditd = [abs(s["dITD_us"]) for r in out for s in r["slots"] if s.get("dITD_us") is not None]
    doms = [s["dom_A_B0"] for r in out for s in r["slots"] if s.get("dom_A_B0") is not None]
    trues = [s["dom_truth"] for r in out for s in r["slots"] if s.get("dom_truth") is not None]
    print("\n=== AGGREGATES ===")
    print(f"slots={len(dild)}  mean|dILD|={np.mean(dild):.2f} dB  max|dILD|={max(dild):.2f} dB")
    if ditd: print(f"ITD slots={len(ditd)}  mean|dITD|={np.mean(ditd):.1f} us  max|dITD|={max(ditd):.1f} us")
    if doms: print(f"dominance A-vs-B0: {sum(doms)}/{len(doms)}")
    if trues: print(f"dominance vs TRUTH az: {sum(trues)}/{len(trues)}")
    lv = [r["level_delta_b0"] for r in out]
    print(f"level delta max={max(lv):.3f} dB (target<=0.2)")

if __name__ == "__main__":
    main()
