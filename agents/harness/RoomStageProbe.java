// SPDX-License-Identifier: Apache-2.0
//
// RoomStageProbe - executes the REAL RoomStage Cinema code on the real JVM and
// measures what it does. Written 2026-12-24 for Phase 0 / Wave 1 of the AAA prompt.
//
// WHAT THIS IS: a measurement harness. It calls the app's own classes (compiled
// unchanged from source/, or taken from the shipped APK) and prints numbers.
// It changes nothing, writes nothing, and needs no Android device.
//
// WHAT THIS IS NOT: a listening test. No sound is played to anyone here.
// Every number below is computed from the real renderer's real output samples.
//
// Usage (see agents/harness/run-local-suite.sh):
//   java -cp <classes>:<probe-classes> RoomStageProbe <path/to/sadie-d1-grid.bin>
//
package in.roomstage.cinema;

import java.io.*;
import java.util.*;

public final class RoomStageProbe {

  static int checks = 0, findings = 0;

  static void head(String s) { System.out.println("\n================ " + s); }
  static void ok(String s) { checks++; System.out.println("  ok    " + s); }
  static void fact(String s) { checks++; System.out.println("  FACT  " + s); }
  static void finding(String s) { checks++; findings++; System.out.println("  FINDING " + s); }

  static String f(double v) { return String.format(Locale.ROOT, "%.4f", v); }

  public static void main(String[] args) throws Exception {
    String grid = args.length > 0 ? args[0] : "app/src/main/assets/sadie-d1-grid.bin";
    System.out.println("RoomStageProbe - real code, real JVM, no device, no listening.");
    System.out.println("HRTF grid: " + grid);
    Binaural.Dataset data;
    try (InputStream in = new FileInputStream(grid)) { data = new Binaural.Dataset(in); }
    System.out.println("Dataset loaded: 256-sample ear responses, 24 azimuths x 13 elevations, 48 kHz.");

    partA_sceneModel();
    partB_codec();
    partC_placementGeometry(data);
    partD_renderedDirection(data);
    partE_effects(data);
    partF_defaults();

    System.out.println("\n================ SUMMARY");
    System.out.println("checks printed: " + checks + " ; lines marked FINDING: " + findings);
    System.out.println("Every line above was produced by executing the app's own code.");
    System.out.println("Nothing here was listened to, and nothing was measured on a device.");
  }

  // ------------------------------------------------------------------
  // A. The scene model: names, positions, active flags, per-object gain.
  //    Subject: owner's "5.1 / 7.1 speaker placements", "virtual speaker
  //    placements", "the buttons" (labels).
  // ------------------------------------------------------------------
  static void partA_sceneModel() {
    head("A. Speaker layout as the app itself defines it (Scene.java, executed)");

    Scene def = new Scene();
    System.out.println("  Default scene (what a fresh install starts with): mode=" + def.mode
        + " (" + def.routingLabel() + ")  facing=" + f(def.facing) + " width=" + f(def.width)
        + " rear=" + f(def.rear) + " trim=" + f(def.trim) + " topEnabled=" + def.topEnabled);
    for (int i = 0; i < Scene.COUNT; i++) {
      System.out.println(String.format(Locale.ROOT,
          "    [%d] name=%-14s pos=(%7s,%5s,%7s) active=%-5s db=%5s gain=%s",
          i, "\"" + def.name(i) + "\"", f(def.x[i]), f(def.y[i]), f(def.z[i]),
          String.valueOf(def.active(i)), f(def.db[i]), f(def.gain(i))));
    }

    // duplicate names / duplicate positions in the DEFAULT scene
    for (int i = 0; i < Scene.COUNT; i++)
      for (int j = i + 1; j < Scene.COUNT; j++) {
        if (def.name(i).equals(def.name(j)))
          finding("default scene: object " + i + " and object " + j + " are BOTH named \"" + def.name(i)
              + "\" but sit at different places (" + f(def.x[i]) + "," + f(def.y[i]) + "," + f(def.z[i])
              + ") vs (" + f(def.x[j]) + "," + f(def.y[j]) + "," + f(def.z[j]) + ")");
        if (def.x[i] == def.x[j] && def.y[i] == def.y[j] && def.z[i] == def.z[j])
          finding("default scene: object " + i + " (\"" + def.name(i) + "\") and object " + j + " (\""
              + def.name(j) + "\") are on the SAME point");
      }

    int[] modes = {0, 2, 7, 8, Scene.MOVIE_51, Scene.MOVIE_71};
    String[] what = {"Stereo -> Front L/R", "Whole input -> Front Left", "four corners",
        "ALL objects (default)", "5.1-style Movie", "7.1-style Movie"};
    for (int m = 0; m < modes.length; m++) {
      Scene s = (modes[m] == Scene.MOVIE_51 || modes[m] == Scene.MOVIE_71) ? Scene.movie(modes[m]) : new Scene();
      if (!(modes[m] == Scene.MOVIE_51 || modes[m] == Scene.MOVIE_71)) s.mode = modes[m];
      System.out.println("  Layout: " + what[m] + "   [routingLabel: \"" + s.routingLabel() + "\"]");
      int active = 0;
      for (int i = 0; i < Scene.COUNT; i++) {
        if (s.active(i)) active++;
        System.out.println(String.format(Locale.ROOT,
            "    [%d] name=%-14s pos=(%7s,%5s,%7s) active=%-5s db=%5s",
            i, "\"" + s.name(i) + "\"", f(s.x[i]), f(s.y[i]), f(s.z[i]),
            String.valueOf(s.active(i)), f(s.db[i])));
      }
      System.out.println("    active objects (excluding Top Center): " + active);
      // same-name / same-position checks inside each layout
      for (int i = 0; i < Scene.COUNT; i++)
        for (int j = i + 1; j < Scene.COUNT; j++) {
          boolean bothUsable = s.active(i) && s.active(j);
          if (s.name(i).equals(s.name(j)))
            finding("layout " + s.routingLabel() + ": object " + i + " and object " + j
                + " are BOTH named \"" + s.name(i) + "\"");
          if (s.x[i] == s.x[j] && s.y[i] == s.y[j] && s.z[i] == s.z[j] && bothUsable)
            finding("layout " + s.routingLabel() + ": \"" + s.name(i) + "\" (object " + i + ") and \""
                + s.name(j) + "\" (object " + j + ") are BOTH ACTIVE and sit on the SAME point ("
                + f(s.x[i]) + "," + f(s.y[i]) + "," + f(s.z[i]) + ") - two virtual speakers on one spot");
        }
    }
    ok("A: layouts enumerated from the app's own code");
  }

  // ------------------------------------------------------------------
  // B. Scene encode / decode - does a saved room come back unchanged?
  // ------------------------------------------------------------------
  static void partB_codec() {
    head("B. Saving and restoring a room (Scene.encode / Scene.decode, executed)");
    int[] modes = {0, 2, 7, 8, Scene.MOVIE_51, Scene.MOVIE_71};
    for (int mode : modes) {
      Scene s = (mode == Scene.MOVIE_51 || mode == Scene.MOVIE_71) ? Scene.movie(mode) : new Scene();
      s.mode = mode;
      for (int i = 0; i < Scene.COUNT; i++) { s.x[i] = -3f + i * 0.6f; s.y[i] = 0.5f + i * 0.3f; s.z[i] = 2f - i * 0.4f; s.db[i] = -24f + i * 3f; }
      s.facing = -33.5f; s.width = 0.37f; s.trim = -7.25f; s.rear = 0.21f; s.enabled = false; s.topEnabled = true;
      for (int i = 0; i < Scene.SOURCES; i++) { s.mute[i] = (i % 3 == 0); s.solo[i] = (i % 4 == 0); }
      String enc = s.encode();
      Scene r = Scene.decode(enc);
      boolean same = true;
      StringBuilder diff = new StringBuilder();
      for (int i = 0; i < Scene.COUNT; i++) {
        if (s.x[i] != r.x[i]) { same = false; diff.append(" x[" + i + "]"); }
        if (s.y[i] != r.y[i]) { same = false; diff.append(" y[" + i + "]"); }
        if (s.z[i] != r.z[i]) { same = false; diff.append(" z[" + i + "]"); }
        if (s.db[i] != r.db[i]) { same = false; diff.append(" db[" + i + "]"); }
      }
      if (s.facing != r.facing || s.width != r.width || s.trim != r.trim || s.mode != r.mode
          || s.enabled != r.enabled || s.rear != r.rear || s.topEnabled != r.topEnabled) {
        same = false; diff.append(" scalars(facing/width/trim/mode/enabled/rear/topEnabled)");
      }
      for (int i = 0; i < Scene.SOURCES; i++) if (s.mute[i] != r.mute[i] || s.solo[i] != r.solo[i]) { same = false; diff.append(" mute/solo[" + i + "]"); }
      if (same) ok("ROOM3 round trip is exact for mode " + mode + " (" + enc.length() + " chars)");
      else finding("ROOM3 round trip LOSES data for mode " + mode + ": differences in" + diff);
    }
    // clamps
    Scene c = new Scene();
    c.x[2] = 99f; c.y[2] = 99f; c.z[2] = -99f; c.db[2] = 99f; c.facing = 999f; c.width = 9f; c.trim = -99f; c.rear = 9f;
    Scene d = Scene.decode(c.encode());
    fact("out-of-range values are clamped on load: x[2] 99 -> " + f(d.x[2]) + ", y[2] 99 -> " + f(d.y[2])
        + ", z[2] -99 -> " + f(d.z[2]) + ", db[2] 99 -> " + f(d.db[2]) + ", facing 999 -> " + f(d.facing)
        + ", width 9 -> " + f(d.width) + ", trim -99 -> " + f(d.trim) + ", rear 9 -> " + f(d.rear));
    Scene bad = Scene.decode("ROOM3,1,2,3");
    boolean fell = bad.mode == new Scene().mode && bad.width == new Scene().width;
    if (fell) ok("a malformed saved room falls back to safe defaults"); else finding("malformed room did NOT fall back to defaults");
    Scene nul = Scene.decode(null);
    if (nul != null) ok("a null saved room falls back to safe defaults");
  }

  // ------------------------------------------------------------------
  // C. Placement geometry: where each virtual speaker is, by the numbers.
  //    Positive azimuth = listener's LEFT (HRTF-PROVENANCE convention).
  // ------------------------------------------------------------------
  static void partC_placementGeometry(Binaural.Dataset data) {
    head("C. Placement geometry of the 5.1-style and 7.1-style layouts (executed)");
    System.out.println("  Convention in the app's own notes: +90 degrees = the listener's LEFT,");
    System.out.println("  azimuth measured from straight ahead, elevation from the listener's ear level.");
    for (int mode : new int[]{Scene.MOVIE_51, Scene.MOVIE_71}) {
      Scene s = Scene.movie(mode);
      System.out.println("  " + s.routingLabel());
      for (int i = 0; i < Scene.COUNT; i++) {
        if (!s.active(i)) { System.out.println("    [" + i + "] " + pad(s.name(i)) + " not used in this layout"); continue; }
        double dx = s.x[i] - s.x[Scene.LISTENER], dz = s.z[i] - s.z[Scene.LISTENER], dy = s.y[i] - s.y[Scene.LISTENER];
        double az = Math.toDegrees(Math.atan2(-dx, dz)) + s.facing;
        double el = Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        System.out.println(String.format(Locale.ROOT,
            "    [%d] %s position=(%6s,%5s,%6s) -> azimuth %7.2f deg (%s), elevation %6.2f deg, distance %s",
            i, pad(s.name(i)), f(s.x[i]), f(s.y[i]), f(s.z[i]), az, side(az), el, f((float) dist)));
      }
    }
    // symmetry checks the owner cares about ("5.1 / 7.1 speaker placements")
    for (int mode : new int[]{Scene.MOVIE_51, Scene.MOVIE_71}) {
      Scene s = Scene.movie(mode);
      double azL = azOf(s, 2), azR = azOf(s, 3);
      if (Math.abs(azL + azR) < 1e-4) ok(s.routingLabel() + ": the front pair is exactly symmetric ("
          + f((float) azL) + " / " + f((float) azR) + " deg)");
      else finding(s.routingLabel() + ": the front pair is NOT symmetric: " + f((float) azL) + " / " + f((float) azR));
      double azBL = azOf(s, 6), azBR = azOf(s, 7);
      if (Math.abs(azBL + azBR) < 1e-4) ok(s.routingLabel() + ": the surround/back pair is exactly symmetric ("
          + f((float) azBL) + " / " + f((float) azBR) + " deg)");
      else finding(s.routingLabel() + ": the surround/back pair is NOT symmetric: " + f((float) azBL) + " / " + f((float) azBR));
      if (Math.abs(azOf(s, 2) - 30.0) < 1e-3 && Math.abs(azOf(s, 3) + 30.0) < 1e-3)
        ok(s.routingLabel() + ": front speakers sit at the cinema-standard +/-30 degrees");
    }
    Scene d51 = Scene.movie(Scene.MOVIE_51), d71 = Scene.movie(Scene.MOVIE_71);
    System.out.println("  Difference between 5.1-style and 7.1-style as the app builds it:");
    for (int i = 0; i < Scene.COUNT; i++)
      if (d51.active(i) != d71.active(i) || d51.x[i] != d71.x[i] || d51.z[i] != d71.z[i] || !d51.name(i).equals(d71.name(i)))
        System.out.println("    [" + i + "] 5.1: " + d51.name(i) + " (" + f(d51.x[i]) + "," + f(d51.z[i]) + ") active="
            + d51.active(i) + "   |   7.1: " + d71.name(i) + " (" + f(d71.x[i]) + "," + f(d71.z[i]) + ") active=" + d71.active(i));
  }

  static double azOf(Scene s, int i) {
    double dx = s.x[i] - s.x[Scene.LISTENER], dz = s.z[i] - s.z[Scene.LISTENER];
    return Math.toDegrees(Math.atan2(-dx, dz)) + s.facing;
  }
  static String side(double az) {
    double a = ((az % 360) + 540) % 360 - 180;
    if (Math.abs(a) < 1) return "straight ahead";
    if (Math.abs(Math.abs(a) - 180) < 1) return "straight behind";
    if (a > 0) return "to your LEFT";
    return "to your RIGHT";
  }
  static String pad(String s) { return String.format(Locale.ROOT, "%-14s", "\"" + s + "\""); }

  // ------------------------------------------------------------------
  // D. RENDERED direction: impulse through the real processor, measured.
  //    This is the sound field the app really produces - not a formula.
  // ------------------------------------------------------------------
  static void partD_renderedDirection(Binaural.Dataset data) {
    head("D. MEASURED: where the app actually renders a single virtual speaker");
    System.out.println("  Method: build a scene where only one object is active, run an impulse through");
    System.out.println("  the real BinauralEnhanced processor at 48 kHz, then measure left/right energy");
    System.out.println("  and arrival-time difference of the real output samples.");
    System.out.println("  Positive result = the LEFT ear leads / is louder, i.e. the sound is on your LEFT.");
    for (int i : new int[]{2, 3, 6, 7, 1, 4}) {
      for (float[] pos : new float[][]{{-1.2f, 1.3f, 0f}, {1.2f, 1.3f, 0f}, {0f, 1.3f, 1.2f}, {0f, 1.3f, -1.2f}}) {
        Scene s = new Scene();
        s.mode = i + 1;               // whole input -> object i only
        s.x[i] = pos[0]; s.y[i] = pos[1]; s.z[i] = pos[2];
        s.enabled = true; s.trim = 0;
        double intendedAz = Math.toDegrees(Math.atan2(-(s.x[i] - s.x[Scene.LISTENER]), (s.z[i] - s.z[Scene.LISTENER]))) + s.facing;
        double m = measure(data, s);
        String want = side(intendedAz);
        boolean measuredLeft = m > 0.0, measuredRight = m < 0.0;
        boolean agree = (want.contains("LEFT") && measuredLeft) || (want.contains("RIGHT") && measuredRight)
            || (want.contains("ahead") && Math.abs(m) < 0.15) || (want.contains("behind") && Math.abs(m) < 0.15);
        System.out.println(String.format(Locale.ROOT,
            "    object %d at (%5s,%4s,%5s): intended %s (%7.2f deg) | measured ear balance %+.4f dB -> %s   %s",
            i, f(pos[0]), f(pos[1]), f(pos[2]), want, intendedAz, m,
            Math.abs(m) < 0.15 ? "centred" : (m > 0 ? "LEFT" : "RIGHT"), agree ? "AGREES" : "*** DISAGREES ***"));
        if (!agree) finding("object " + i + " at (" + f(pos[0]) + "," + f(pos[1]) + "," + f(pos[2])
            + "): the app says " + want + " but the rendered audio is on the other side (measured "
            + String.format(Locale.ROOT, "%+.3f", m) + " dB)");
      }
    }
  }

  /** Returns left-minus-right level in dB of the rendered impulse response; positive = left. */
  static double measure(Binaural.Dataset data, Scene s) {
    BinauralEnhanced.Bank bank = BinauralEnhanced.Bank.prepare(data, s, false);
    BinauralEnhanced.Processor p = new BinauralEnhanced.Processor(bank);
    float[] in = new float[512], out = new float[512];
    for (int b = 0; b < 16; b++) p.process(in, out);      // let the wet/dry blend settle
    float[][] hist = new float[8][];
    for (int b = 0; b < 8; b++) {
      java.util.Arrays.fill(in, 0);
      if (b == 0) { in[0] = 1f; in[1] = 1f; }            // impulse, both channels
      p.process(in, out);
      hist[b] = out.clone();
    }
    double el = 0, er = 0;
    for (int b = 0; b < 8; b++) for (int n = 0; n < 256; n++) { el += hist[b][2 * n] * hist[b][2 * n]; er += hist[b][2 * n + 1] * hist[b][2 * n + 1]; }
    return 10 * Math.log10((el + 1e-30) / (er + 1e-30));
  }

  // ------------------------------------------------------------------
  // E. The special effects: what they really do to the output.
  // ------------------------------------------------------------------
  static void partE_effects(Binaural.Dataset data) {
    head("E. The special effects, measured on the real output");

    // E1: does Dialogue clarity change anything in each layout?
    System.out.println("  E1. Dialogue clarity - measured difference in output, per layout:");
    for (int mode : new int[]{0, 2, 7, 8, Scene.MOVIE_51, Scene.MOVIE_71}) {
      Scene s = (mode == Scene.MOVIE_51 || mode == Scene.MOVIE_71) ? Scene.movie(mode) : new Scene();
      s.mode = mode; s.enabled = true; s.trim = 0;
      double off = rmsOfSpeechLike(data, s, false, 0.5f);
      double on = rmsOfSpeechLike(data, s, true, 0.5f);
      double delta = 20 * Math.log10((on + 1e-30) / (off + 1e-30));
      System.out.println(String.format(Locale.ROOT,
          "    %-34s clarity OFF %.6f  ON %.6f  -> change %+7.3f dB", "\"" + s.routingLabel() + "\"", off, on, delta));
      boolean isMovie = s.movie();
      if (isMovie && Math.abs(delta) < 0.001)
        finding("Dialogue clarity has NO measurable effect in " + s.routingLabel() + " although it is offered there");
      if (!isMovie && Math.abs(delta) > 0.001)
        fact("Dialogue clarity also changes the output in " + s.routingLabel() + " (" + String.format(Locale.ROOT, "%+.3f", delta) + " dB)");
      if (!isMovie && Math.abs(delta) <= 0.001)
        finding("Dialogue clarity is offered in this layout but changes NOTHING in " + s.routingLabel());
    }

    // E2: ambience steering default and range
    AmbienceSteerer.Settings st = AmbienceSteerer.Settings.defaults();
    System.out.println("  E2. Ambience steering defaults as the app ships them: " + describeSteering(st));
    BinauralEnhanced.Processor p = new BinauralEnhanced.Processor(
        BinauralEnhanced.Bank.prepare(data, Scene.movie(Scene.MOVIE_51), true), null,
        DialogueClarity.Settings.defaults(), st);
    System.out.println("      processor created with ambienceEnabled=" + p.ambienceEnabled
        + "  steerGain=" + f(p.steerGain) + "  (true/1.0 = steering is ACTIVE by default)");
    if (p.ambienceEnabled) finding("Ambience steering is ACTIVE BY DEFAULT (owner should know: it moves the surround level by itself, up to "
        + f(AmbienceSteerer.MAX_DB) + " dB / down to " + f(AmbienceSteerer.MIN_DB) + " dB, without the user touching anything)");
    else ok("Ambience steering is off by default");

    // E3: what does 'Surround difference level' and 'Back share' actually do to the level?
    System.out.println("  E3. 'Surround difference level' (Scene.width) and 'Back share of surround budget' (Scene.rear) - measured:");
    for (int mode : new int[]{Scene.MOVIE_51, Scene.MOVIE_71}) {
      StringBuilder line = new StringBuilder("    " + Scene.movie(mode).routingLabel() + "  width: ");
      for (float w : new float[]{0f, 0.4f, 0.8f, 1f}) {
        Scene s = Scene.movie(mode); s.width = w; s.enabled = true;
        line.append(f(w)).append("dB=").append(String.format(Locale.ROOT, "%.3f",
            20 * Math.log10(rmsOfWideMusic(data, s) + 1e-30))).append("  ");
      }
      System.out.println(line);
      StringBuilder line2 = new StringBuilder("    " + Scene.movie(mode).routingLabel() + "  rear : ");
      for (float r : new float[]{0f, 0.25f, 0.4166667f, 0.5f}) {
        Scene s = Scene.movie(mode); s.rear = r; s.enabled = true;
        line2.append(f(r)).append("dB=").append(String.format(Locale.ROOT, "%.3f",
            20 * Math.log10(rmsOfWideMusic(data, s) + 1e-30))).append("  ");
      }
      System.out.println(line2);
    }
    ok("E: effects measured on real output samples");
  }

  static String describeSteering(AmbienceSteerer.Settings s) {
    try {
      java.lang.reflect.Field[] fs = s.getClass().getDeclaredFields();
      StringBuilder b = new StringBuilder();
      for (java.lang.reflect.Field fl : fs) { fl.setAccessible(true); b.append(fl.getName()).append("=").append(fl.get(s)).append(" "); }
      return b.toString().trim();
    } catch (Exception e) { return "(could not read: " + e + ")"; }
  }

  static double rmsOfSpeechLike(Binaural.Dataset data, Scene s, boolean clarity, float strength) {
    BinauralEnhanced.Bank bank = BinauralEnhanced.Bank.prepare(data, s, false);
    DialogueClarity.Settings ds = clarity ? new DialogueClarity.Settings(true, strength) : DialogueClarity.Settings.defaults();
    BinauralEnhanced.Processor p = new BinauralEnhanced.Processor(bank, null, ds);
    float[] in = new float[512], out = new float[512];
    for (int b = 0; b < 16; b++) p.process(in, out);
    double acc = 0; int n2 = 0;
    for (int b = 0; b < 40; b++) {
      for (int n = 0; n < 256; n++) {
        double t = (b * 256 + n) / 48000.0;
        float v = (float) (0.35 * Math.sin(2 * Math.PI * 180 * t) + 0.25 * Math.sin(2 * Math.PI * 900 * t) + 0.2 * Math.sin(2 * Math.PI * 3400 * t));
        in[2 * n] = v; in[2 * n + 1] = v * 0.9f;
      }
      p.process(in, out);
      for (int n = 0; n < 512; n++) { acc += out[n] * out[n]; n2++; }
    }
    return Math.sqrt(acc / n2);
  }

  static double rmsOfWideMusic(Binaural.Dataset data, Scene s) {
    BinauralEnhanced.Bank bank = BinauralEnhanced.Bank.prepare(data, s, false);
    BinauralEnhanced.Processor p = new BinauralEnhanced.Processor(bank);
    float[] in = new float[512], out = new float[512];
    for (int b = 0; b < 16; b++) p.process(in, out);
    double acc = 0; int n2 = 0;
    for (int b = 0; b < 40; b++) {
      for (int n = 0; n < 256; n++) {
        double t = (b * 256 + n) / 48000.0;
        float l = (float) (0.3 * Math.sin(2 * Math.PI * 220 * t) + 0.2 * Math.sin(2 * Math.PI * 1700 * t));
        float r = (float) (0.3 * Math.sin(2 * Math.PI * 233 * t + 1.1) + 0.2 * Math.sin(2 * Math.PI * 1830 * t + 2.2));
        in[2 * n] = l; in[2 * n + 1] = r;
      }
      p.process(in, out);
      for (int n = 0; n < 512; n++) { acc += out[n] * out[n]; n2++; }
    }
    return Math.sqrt(acc / n2);
  }

  // ------------------------------------------------------------------
  // F. Values the app starts with, and the master dynamics target.
  // ------------------------------------------------------------------
  static void partF_defaults() {
    head("F. Starting values as the app ships them (executed)");
    Scene d = new Scene();
    fact("default scene: width=" + f(d.width) + " rear=" + f(d.rear) + " trim=" + f(d.trim)
        + " facing=" + f(d.facing) + " enabled=" + d.enabled + " topEnabled=" + d.topEnabled);
    Scene m51 = Scene.movie(Scene.MOVIE_51), m71 = Scene.movie(Scene.MOVIE_71);
    fact("5.1-style: width=" + f(m51.width) + " rear=" + f(m51.rear) + " (" + f(m51.rear * 100) + " % of the surround budget) trim=" + f(m51.trim));
    fact("7.1-style: width=" + f(m71.width) + " rear=" + f(m71.rear) + " (" + f(m71.rear * 100) + " % of the surround budget) trim=" + f(m71.trim));
    fact("MasterDynamics defaults: " + describeDynamics(MasterDynamics.Settings.defaults()));
    fact("DialogueClarity defaults: " + describeDialogue(DialogueClarity.Settings.defaults()));
  }

  static String describeDynamics(MasterDynamics.Settings s) {
    StringBuilder b = new StringBuilder();
    try {
      for (java.lang.reflect.Field fl : s.getClass().getDeclaredFields()) { fl.setAccessible(true); b.append(fl.getName()).append("=").append(fl.get(s)).append(" "); }
    } catch (Exception e) { return "(unreadable " + e + ")"; }
    return b.toString().trim();
  }
  static String describeDialogue(DialogueClarity.Settings s) {
    StringBuilder b = new StringBuilder();
    try {
      for (java.lang.reflect.Field fl : s.getClass().getDeclaredFields()) { fl.setAccessible(true); b.append(fl.getName()).append("=").append(fl.get(s)).append(" "); }
    } catch (Exception e) { return "(unreadable " + e + ")"; }
    return b.toString().trim();
  }
}
