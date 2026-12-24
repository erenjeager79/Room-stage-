package in.roomstage.cinema;

import java.io.FileInputStream;

/** Executable answer to "no memory leaks" for everything in RoomStage that can run without a device.
 *
 *  This does NOT read the code and pronounce it clean. It runs each entry point of the app's own
 *  engine and scene code many times over, forces GC, and measures what is still retained. A real leak
 *  shows up as retained heap that keeps growing between rounds; ordinary garbage does not.
 *
 *  Reported per workload: heap retained after round 1 and after the last round, and the growth.
 *  Exit code 1 if any workload grows by more than LIMIT_KB across the measured rounds.
 *
 *  The 11th candidate, HeadTracker, cannot be loaded here at all (it implements an Android sensor
 *  interface), so it is excluded and named as excluded rather than quietly dropped.
 *
 *  What this CANNOT prove, and does not claim: the Android view layer (RoomView / CanvasScene),
 *  Filament's native engine, AudioTrack/MediaCodec native buffers, Shizuku binders and the system
 *  audio path. Those need a device. agents/11-findings-verified.md says so in as many words. */
public final class MemoryGrowthProbe {
 static final double LIMIT_KB = 512.0;
 static int failures = 0;

 static long used() {
  for (int i = 0; i < 4; i++) { System.gc(); try { Thread.sleep(30); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
  Runtime rt = Runtime.getRuntime();          // plain API: no stub needed, works on any JVM
  return rt.totalMemory() - rt.freeMemory();
 }

 interface Work { void run(int round); }

 static void workload(String name, int rounds, Work w) {
  w.run(0);                                   // warm up: class loading, caches that are meant to fill once
  long first = used();
  for (int r = 1; r <= rounds; r++) w.run(r);
  long last = used();
  double growthKb = (last - first) / 1024.0;
  boolean leaked = growthKb > LIMIT_KB;
  if (leaked) failures++;
  System.out.printf("%-46s retained %8.1f KB -> %8.1f KB   growth %8.1f KB   %s%n",
    name, first / 1024.0, last / 1024.0, growthKb, leaked ? "LEAK / UNBOUNDED GROWTH" : "bounded");
 }

 public static void main(String[] args) throws Exception {
  String grid = args.length > 0 ? args[0] : "source/app/src/main/assets/sadie-d1-grid.bin";
  Binaural.Dataset data;
  try (java.io.InputStream in = new FileInputStream(grid)) { data = new Binaural.Dataset(in); }
  System.out.println("MemoryGrowthProbe - RoomStage's own code, headless, no device, nothing listened to");
  System.out.println("A leak = retained heap that keeps growing across rounds. Limit " + (int) LIMIT_KB + " KB per workload.");
  System.out.println();

  workload("Scene.encode() + Scene.decode() x40000", 8, r -> {
   for (int i = 0; i < 5000; i++) { Scene s = Scene.movie(i % 2 == 0 ? Scene.MOVIE_51 : Scene.MOVIE_71); s.x[i % 10] = (i % 61) - 30; Scene.decode(s.encode()); } });

  workload("Scene.copy() x40000", 8, r -> {
   Scene s = new Scene(); for (int i = 0; i < 5000; i++) { s.mode = i % 11; s.copy(); } });

  workload("BinauralEnhanced.Bank.prepare(), all 11 modes", 4, r -> {
   for (int i = 0; i < 40; i++) for (int mode = 0; mode <= Scene.MOVIE_71; mode++) { Scene s = mode >= 9 ? Scene.movie(mode) : new Scene(); s.mode = mode; BinauralEnhanced.Bank.prepare(data, s); } });

  workload("BinauralEnhanced.Processor.process() x24000 blocks", 4, r -> {
   Scene s = Scene.movie(Scene.MOVIE_71);
   BinauralEnhanced.Processor p = new BinauralEnhanced.Processor(BinauralEnhanced.Bank.prepare(data, s), MasterDynamics.Settings.defaults(), DialogueClarity.Settings.defaults());
   float[] in = new float[512], out = new float[512];
   for (int b = 0; b < 6000; b++) { for (int n = 0; n < 512; n++) in[n] = (float) Math.sin((b * 512 + n) * 0.01); p.process(in, out); } });

  workload("Binaural (legacy) Bank.prepare + process", 4, r -> {
   Scene s = new Scene(); Binaural.Processor p = new Binaural.Processor(Binaural.Bank.prepare(data, s));
   float[] in = new float[512], out = new float[512];
   for (int b = 0; b < 4000; b++) { for (int n = 0; n < 512; n++) in[n] = (float) Math.cos((b * 512 + n) * 0.013); p.process(in, out); } });

  workload("MasterDynamics.process() x40000", 8, r -> {
   MasterDynamics.Settings st = MasterDynamics.Settings.defaults();
   MasterDynamics d = new MasterDynamics(48000, 2, st); float[] buf = new float[128];
   for (int i = 0; i < 5000; i++) { java.util.Arrays.fill(buf, 0.1f + (i % 7) * 0.01f); d.process(buf, 0, 64, 1f, st); } });

  workload("DialogueClarity.process() x40000", 8, r -> {
   DialogueClarity d = new DialogueClarity(); float[] stem = new float[256], delta = new float[256];
   DialogueClarity.Settings st = new DialogueClarity.Settings(true, 0.5f);
   for (int i = 0; i < 5000; i++) { java.util.Arrays.fill(stem, 0.05f); d.process(stem, delta, 256, st); } });

  workload("AmbienceSteerer x40000", 8, r -> {
   AmbienceSteerer a = new AmbienceSteerer(); float[] l = new float[256], rr = new float[256];
   for (int i = 0; i < 5000; i++) { java.util.Arrays.fill(l, 0.02f); java.util.Arrays.fill(rr, 0.02f); a.process(l, rr, 256, 48000, true); } });

  workload("settings encode/decode x20000", 8, r -> {
   for (int i = 0; i < 2500; i++) { MasterDynamics.Settings.decode(MasterDynamics.Settings.defaults().encode()); DialogueClarity.Settings.decode(new DialogueClarity.Settings(i % 2 == 0, (i % 100) / 100f).encode()); AmbienceSteerer.Settings.decode(new AmbienceSteerer.Settings(i % 2 == 0).encode()); } });

  workload("malformed input x20000 (must not cache garbage)", 8, r -> {
   for (int i = 0; i < 2500; i++) { Scene.decode("ROOM3,broken," + i); Scene.decode(null); MasterDynamics.Settings.decode("x" + i); DialogueClarity.Settings.decode(null); AmbienceSteerer.Settings.decode("###" + i); } });

  // HeadTracker is deliberately NOT measured here: it implements android.hardware.SensorEventListener, so it
  // cannot even be loaded on a host JVM. Its pure helpers are covered by HeadTrackingTest (42/42) instead.

  System.out.println();
  if (failures == 0) { System.out.println("MEMORY-GROWTH OK: no unbounded growth in any of the 10 workloads that can run headless."); }
  else { System.out.println("MEMORY-GROWTH FAILED: " + failures + " workload(s) grew without bound."); }
  System.out.println("NOT PROVED HERE: RoomView/CanvasScene drawing, Filament native engine, AudioTrack/MediaCodec");
  System.out.println("native buffers, Shizuku binders. Those need a device and are listed as open in the findings doc.");
  System.exit(failures == 0 ? 0 : 1);
 }
}
