// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;
import rikka.shizuku.Shizuku;import android.Manifest;import android.content.pm.PackageManager;import android.app.*;import android.os.*;import android.content.*;import android.content.res.*;import android.graphics.*;import android.graphics.drawable.*;import android.media.*;import android.net.Uri;import android.provider.OpenableColumns;import android.database.Cursor;import android.view.*;import android.widget.*;import java.io.*;import java.util.*;import java.util.concurrent.*;

public final class MainActivity extends Activity implements AudioEngine.Listener {
 // v0.5.0 design tokens — deep black / graphite surfaces, restrained blue, cyan and midnight-violet accents.
 private final int BG=0xff05070d,PANEL=0xff0b101b,CARD=0xff101726,INNER=0xff161f31,WHITE=0xfff2f5fb,GRAY=0xff8d97ad,LAV=0xff8fb6ff,VIOLET=0xff5b6cff,CYAN=0xff5fd4f4,STROKE=0xff1d2942,TRACK_OFF=0xff222e46,GLASS=0xff0e1524;
 private final Handler ui=new Handler(Looper.getMainLooper());private final ExecutorService filters=Executors.newSingleThreadExecutor();private android.content.SharedPreferences prefs;
 private Scene scene;private int selected=2;private RoomView room;
 /** F1 (build 2, item 2.7): the per-speaker test tone. One instance, so at most one tone can ever sound. */
 private final SpeakerTestTone speakerTone=new SpeakerTestTone();private LinearLayout root,body,card,mini;private TextView playerTitle,playerStatus,playButton,clock;private SeekBar timeline;private Switch master;private HeadTracker headTracker;private volatile boolean headOn=false;private volatile float headYawDeg=0;private volatile float localPreparedYaw=0;private volatile boolean localPreparedHead=false;private boolean seekDragging=false,destroyed=false,foreground=true,resumeFocus=false;private String fileName="Stereo demo",message="Loading measured HRTFs…",lastError="";
 private Switch backgroundToggle;private TextView backgroundStatus;private boolean updatingBackgroundToggle;
 private TextView controlDelivery,dynamicsInfo,dialogueInfo,targetDialogInfo,motionInfo;
 /** v0.5.5 build 2, item 2.4: when the background effect start was requested, as elapsedRealtime(); 0 = none pending. */
 private long effectStartPending=0;
 private TextView streamInfo;private static final int NOTIFICATION_PERMISSION=212;
 private static final int CAPTURE_CONSENT=213;private static final int MIC_PERMISSION=214;
 private final Shizuku.OnRequestPermissionResultListener shizukuPermission=(code,result)->{if(code==211){if(result==PackageManager.PERMISSION_GRANTED)ui.post(this::startStreamingPending);else toast("Shizuku access denied. Allow RoomStage in Shizuku before retrying.");}};
 // Build 3: declared HERE, with the other fields, because rebuildFilter below reads userControls and Java
 // forbids a forward reference from a field initialiser - CI caught exactly that as "illegal forward reference".
 private UserControls userControls=UserControls.neutral();private AppChoice appChoice=AppChoice.off(0);private volatile long lastPrepareNanos=0,worstPrepareNanos=0;private volatile int prepareCount=0;private volatile boolean lastPrepareAmbience=false;
 private volatile Binaural.Dataset dataset;private volatile BinauralEnhanced.Bank bank;private AudioEngine engine;private AudioManager audio;private AudioFocusRequest focus;private final ArrayList<Slider> sliders=new ArrayList<>();private long revision=0;private boolean filterScheduled=false;
 private final Runnable rebuildFilter=()->{filterScheduled=false;if(dataset==null||destroyed)return;BinauralEnhanced.dialogueAllLayouts=userControls.dialogueAllLayouts;BinauralEnhanced.surroundDelayMs=userControls.surroundDelayMs;final Scene copy=SpatialControls.apply(scene.copy(),userControls);copy.facing=HeadTracker.wrap180(copy.facing+headYawDeg);final long rev=++revision;filters.execute(()->{try{boolean ambNow=ambienceOn();long tp=System.nanoTime();BinauralEnhanced.Bank b=BinauralEnhanced.Bank.prepare(dataset,copy,ambNow);long took=System.nanoTime()-tp;lastPrepareNanos=took;lastPrepareAmbience=ambNow;prepareCount++;if(took>worstPrepareNanos)worstPrepareNanos=took;ui.post(()->{if(!destroyed&&rev==revision){bank=b;engine.bank=b;}});}catch(Exception e){failed("Filter: "+e.getMessage());}});};
 private final Runnable tick=new Runnable(){public void run(){if(destroyed)return;if(room!=null)room.ensureAnimating();if(statusView!=null){String st=statusText();if(!st.equals(lastStatus)){lastStatus=st;statusView.setText(st);}}if(StreamService.requested||StreamService.stopping)effectStartPending=0;if(engine!=null){boolean live=StreamService.requested;if(mini!=null)mini.setVisibility(live?View.GONE:View.VISIBLE);if(playButton!=null)playButton.setText(live?"▶":engine.playing?"Ⅱ":"▶");if(clock!=null)clock.setText(time(engine.position)+" / "+time(engine.duration));if(timeline!=null){timeline.setEnabled(!live);if(!seekDragging&&!live)timeline.setProgress(engine.duration>0?(int)(1000*engine.position/engine.duration):0);}if(playerTitle!=null)playerTitle.setText(fileName);if(playerStatus!=null)playerStatus.setText(message+"  ·  "+(scene.enabled?"3D ON":"BYPASS"));if(backgroundToggle!=null){updatingBackgroundToggle=true;backgroundToggle.setChecked(live);updatingBackgroundToggle=false;}if(backgroundStatus!=null){Bundle b=StreamService.latest;boolean signal=b.getBoolean("hasSignal");backgroundStatus.setText(live?(StreamService.helperConnected?"Shizuku connected":"Connecting helper")+" · "+(signal?"AUDIO RECEIVED":"NO AUDIO")+"\nInput "+Math.round(b.getFloat("inputDb",-120))+" / DSP out "+Math.round(b.getFloat("targetOutputDb",-120))+" dBFS · "+b.getString("outputDevice","route pending")+"\n"+(signal?scene.routingLabel()+" · Effect → Silence test":"Settings cannot be heard until audio arrives"):"Effect off · enable system-wide media");backgroundStatus.setTextColor(live&&!signal?0xffffbb77:GRAY);}if(controlDelivery!=null){Bundle b=StreamService.latest;controlDelivery.setText(live?"Scene sent / prepared / DSP: "+b.getLong("sceneRequested",0)+" / "+b.getLong("scenePrepared",0)+" / "+b.getLong("sceneDsp",0)+(b.getBoolean("hasSignal")?" · audio present":" · no captured audio; settings cannot be heard"):"Settings saved locally · use demo to audition without capture");}if(targetDialogInfo!=null)targetDialogInfo.setText(dynamicsStatus());if(dialogueInfo!=null)dialogueInfo.setText(dialogueStatus());if(dynamicsInfo!=null)dynamicsInfo.setText(dynamicsStatus());if(streamInfo!=null)streamInfo.setText(streamDiagnostics());}ui.postDelayed(this,350);}};
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);getWindow().setBackgroundDrawable(rounded(BG,0));
  prefs=getSharedPreferences("roomstage",MODE_PRIVATE);String saved=prefs.getString("scene",null);scene=saved==null?Scene.movie(Scene.MOVIE_51):Scene.decode(saved);prefs.edit().putString("scene",scene.encode()).apply();selected=prefs.getInt("selected",2);if(selected<0||selected>=Scene.COUNT)selected=2;
  audio=(AudioManager)getSystemService(AUDIO_SERVICE);setVolumeControlStream(AudioManager.STREAM_MUSIC);focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setOnAudioFocusChangeListener(this::focusChanged,ui).build();
  loadUserControls();engine=new AudioEngine(this,this);engine.userControls=userControls;engine.dynamicsSettings=MasterDynamics.Settings.decode(prefs.getString("dynamics",null));engine.dialogueSettings=DialogueClarity.Settings.decode(prefs.getString("dialogue",null));engine.ambienceSettings=AmbienceSteerer.Settings.decode(prefs.getString("ambience",null));headTracker=new HeadTracker(this,this::onHead);Shizuku.addRequestPermissionResultListener(shizukuPermission);buildUI();if(prefs.getBoolean("headtrack",false)&&headTracker.available()){headTracker.setEnabled(true);renderCard();}if(!prefs.getBoolean("introShown",false)||!prefs.getBoolean("ship1Notice",false)||!prefs.getBoolean("ship2Notice",false)||!prefs.getBoolean("levelerFixNotice",false)||!prefs.getBoolean("balancedTopNotice",false)){new AlertDialog.Builder(this).setTitle("First listen").setMessage("Version 0.4.0 · Google Filament 3D scene + head tracking + ambience steering + balanced leveling + final volume + optional Top Center\n\nStart at LOW system volume: the old pre-leveler −6 dB trim no longer attenuates the modern master path. Final volume starts at 0 dB and is separately adjustable from −18 to +6 dB before peak protection. Old scene trim is kept only for legacy compatibility.\n\nSmoother Opura-informed leveling aims at a longer-term −18 dBFS reference, not a constant beat-by-beat output. Reference and final output are shown separately; increasing final volume raises output above the reference. Optional Top Center is OFF until enabled per movie layout. No sub source or bass boost was added.\n\nExisting scene, protection, leveler and dialogue settings are retained; new top defaults OFF and new final volume defaults 0 dB. For the first test use protection ON, leveler ON / 100%, clarity OFF, and LOW system volume.\n\nBOOST LIMIT means a quiet passage cannot reach the target with the +6 dB boost cap. Peak limiting and silence take priority over target chasing. A fixed RMS target is not constant sample amplitude or a hearing-safe volume.\n\nExisting spatial modes and dialogue EQ remain; Top Center is stereo-derived, not Atmos. This is an Opura-informed adaptation, not a bit-identical port; device listening, capture and lip-sync acceptance remain pending.\n\nNew in 0.14/0.15: the Ambience steering toggle lives in the Spatial scene card (movie modes only, default OFF). Head tracking adds a toggle + Recenter row in the same card (yaw-only, default OFF).").setPositiveButton("Got it",(d,w)->prefs.edit().putBoolean("introShown",true).putBoolean("ship1Notice",true).putBoolean("ship2Notice",true).putBoolean("levelerFixNotice",true).putBoolean("balancedTopNotice",true).apply()).show();}if(Build.VERSION.SDK_INT>=33)registerReceiver(noisy,new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),Context.RECEIVER_NOT_EXPORTED);else registerReceiver(noisy,new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));ui.post(tick);
  filters.execute(()->{try(InputStream in=getAssets().open("sadie-d1-grid.bin")){dataset=new Binaural.Dataset(in);Scene sc0=scene.copy();sc0.facing=HeadTracker.wrap180(sc0.facing+headYawDeg);BinauralEnhanced.Bank first=BinauralEnhanced.Bank.prepare(dataset,sc0,ambienceOn());ui.post(()->{if(destroyed)return;bank=first;if(!StreamService.requested)engine.open(null,first);else engine.bank=first;});}catch(Exception e){failed("HRTF initialization: "+e.getMessage());}});
 }
 private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
 private GradientDrawable bg(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
 private GradientDrawable bgStroke(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));d.setStroke(Math.max(1,dp(.8f)),STROKE);return d;}
 private GradientDrawable bgGradient(int a,int b,int r){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(dp(r));d.setStroke(Math.max(1,dp(.8f)),STROKE);return d;}
 private Drawable ripple(Drawable d){return new RippleDrawable(ColorStateList.valueOf(0x3fb8a5f0),d,null);}
 private void styleSwitch(Switch s){s.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{-android.R.attr.state_checked}},new int[]{LAV,0xff4c586e}));s.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{-android.R.attr.state_checked}},new int[]{0x8c4a5fe0,TRACK_OFF}));}
 private void styleSeek(SeekBar s){
  s.setProgressBackgroundTintList(ColorStateList.valueOf(TRACK_OFF));
  GradientDrawable track=new GradientDrawable();track.setColor(TRACK_OFF);track.setCornerRadius(dp(3));
  GradientDrawable prog=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{VIOLET,CYAN,LAV});prog.setCornerRadius(dp(3));
  android.graphics.drawable.ClipDrawable clip=new android.graphics.drawable.ClipDrawable(prog,Gravity.START,android.graphics.drawable.ClipDrawable.HORIZONTAL);
  android.graphics.drawable.LayerDrawable layer=new android.graphics.drawable.LayerDrawable(new Drawable[]{track,clip});
  layer.setId(0,android.R.id.background);layer.setId(1,android.R.id.progress);
  s.setProgressDrawable(layer);
  GradientDrawable halo=new GradientDrawable();halo.setShape(GradientDrawable.OVAL);halo.setColor(0x406fd0f4);halo.setSize(dp(24),dp(24));
  GradientDrawable core=new GradientDrawable();core.setShape(GradientDrawable.OVAL);core.setColors(new int[]{0xffffffff,0xff9fc4ff,LAV});core.setGradientType(GradientDrawable.RADIAL_GRADIENT);core.setGradientRadius(dp(9));core.setSize(dp(16),dp(16));
  android.graphics.drawable.LayerDrawable thumb=new android.graphics.drawable.LayerDrawable(new Drawable[]{halo,core});
  thumb.setLayerInset(1,dp(4),dp(4),dp(4),dp(4));
  s.setThumb(thumb);s.setThumbOffset(dp(4));s.setPadding(dp(12),0,dp(12),0);
 }
 private long lastPop=0;
 private String exportPending="";
 private void pop(TextView v){if(android.provider.Settings.Global.getFloat(getContentResolver(),android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1)==0)return;
  long now=SystemClock.uptimeMillis();if(now-lastPop<160)return;lastPop=now;
  v.animate().scaleX(1.14f).scaleY(1.14f).setDuration(80).withEndAction(()->v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();}
 private LinearLayout col(){LinearLayout v=new LinearLayout(this);v.setOrientation(1);return v;}private LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
 private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setFontFeatureSettings("kern");return t;}
 private TextView label(String s){TextView t=text(s,11,GRAY);t.setAllCaps(true);t.setLetterSpacing(.0f);return t;}
 private TextView capsLabel(String s){TextView t=text(s,10,GRAY);t.setLetterSpacing(.06f);return t;}
 private void animateIn(View v,int i){if(android.provider.Settings.Global.getFloat(getContentResolver(),android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1)==0)return;v.setAlpha(0f);v.setTranslationY(dp(10));v.animate().alpha(1f).translationY(0f).setDuration(220).setStartDelay(Math.min(i,8)*22L).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}
 private TextView button(String s,Runnable on){TextView t=text(s,14,0xffdbe4f5);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(44));t.setPadding(dp(14),dp(8),dp(14),dp(8));t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33bcd6ff),chipBg(false),null));t.setOnClickListener(v->{on.run();});Fx.press(t);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(dp(3),dp(3),dp(3),dp(3));t.setLayoutParams(p);return t;}
 /** State-aware pill: accent gradient when ON, glass chip when OFF (same click contract). */
 private TextView pill(String s,boolean on,Runnable act){TextView t=text(s,13,on?0xffffffff:0xffc7d3ea);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setGravity(Gravity.CENTER);t.setMinHeight(dp(42));t.setPadding(dp(14),dp(8),dp(14),dp(8));t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33bcd6ff),chipBg(on),null));t.setOnClickListener(v->act.run());Fx.press(t);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(dp(3),dp(3),dp(3),dp(3));t.setLayoutParams(p);return t;}
 private View row(View v){LinearLayout r=row();r.addView(v);return r;}
 private void buildUI(){
  float camera=room==null?-18:room.camera;
  root=col();root.setBackgroundColor(BG);root.setPadding(dp(12),dp(4),dp(12),dp(4));setContentView(root);root.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(12)+i.getSystemWindowInsetLeft(),dp(4)+i.getSystemWindowInsetTop(),dp(12)+i.getSystemWindowInsetRight(),dp(4)+i.getSystemWindowInsetBottom());return i;});
  // ---- v0.5.3 seamless sticky 3D scene: ONE scrolling page (brand header -> room slot ->
  // settings card -> tail) inside StickyRoomHost. The live RoomView is the host's overlay
  // child, positioned from the scroll offset (see StickyRoomHost): it first travels 1:1 with
  // the page, pins immediately below the status bar when it reaches the top, condenses in
  // height while the card stays glued to its bottom edge, then stays fixed while the remaining
  // settings scroll underneath it. RoomView is never re-parented, so the Filament surface
  // survives scrolling. The system-wide media switch/status that used to sit above the scene
  // (and the LIVE text in the dock) now lives in the three-dot (⋮) overflow menu.
  ScrollView parameterScroll=new ScrollView(this);parameterScroll.setFillViewport(false);parameterScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);parameterScroll.setVerticalScrollBarEnabled(false);
  LinearLayout page=col();
  // ---- premium header: brand lock-up on the left, compact glass icon buttons on the right
  LinearLayout header=row();
  // v0.5.3: tagged-photo logo (chrome sphere + violet wave ribbons) as the brand badge.
  ImageView brandBadge=new ImageView(this);brandBadge.setImageResource(R.drawable.ic_brand);brandBadge.setScaleType(ImageView.ScaleType.CENTER_CROP);brandBadge.setContentDescription("RoomStage Cinema logo");
  LinearLayout.LayoutParams bl=new LinearLayout.LayoutParams(dp(36),dp(36));bl.rightMargin=dp(9);header.addView(brandBadge,bl);
  LinearLayout brandCol=col();
  TextView brand=text("ROOMSTAGE",9,CYAN);brand.setLetterSpacing(.16f);brand.setAllCaps(true);
  TextView brand2=text("Cinema",17,WHITE);brand2.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));brand2.setLineSpacing(-dp(1),1f);
  brandCol.addView(brand);brandCol.addView(brand2);
  header.addView(brandCol,new LinearLayout.LayoutParams(0,-2,1));
  header.addView(iconButton("Effect",this::streaming));
  header.addView(iconButton("↺",()->reset()));
  header.addView(iconButton("＋",this::presets));
  header.addView(iconButton("⋮",this::menu));
  page.addView(header,new LinearLayout.LayoutParams(-1,-2));
  // ---- spatial view: the ACTUAL Google Filament 3D room lives here (never empty)
  if(room==null){room=new RoomView(this,scene,new RoomView.Change(){public void select(int i){selected=i;room.selected=i;room.burstSelection();renderCard();prefs.edit().putInt("selected",i).apply();}public void moved(){syncSliders();changed();}});}
  else{/* keep the live RoomView on config-change: its engine/surface stay attached, and the scene reference follows the live Scene */room.scene=scene;if(room.getParent() instanceof ViewGroup)((ViewGroup)room.getParent()).removeView(room);}
  room.selected=selected;room.camera=camera;room.ambience=ambienceOn();room.motionMode=motionMode();room.ensureAnimating();
  room.setBackground(rounded(0xff070c16,26));room.setOutlineProvider(new android.view.ViewOutlineProvider(){public void getOutline(View v,android.graphics.Outline o){o.setRoundRect(0,0,v.getWidth(),v.getHeight(),dp(26));}});room.setClipToOutline(true);
  // Adaptive 3D viewport: on a typical phone the room is ~1/3 of the screen height, clamped to
  // 330–400 dp (baseline 0.2.0/0.4.0 used a fixed 320 dp) so the parameter card keeps a useful
  // scroll viewport; tablets (sw>=600dp) keep the baseline 400 dp.
  android.content.res.Configuration cfg=getResources().getConfiguration();
  int screenHdp=cfg.screenHeightDp>0?cfg.screenHeightDp:Math.round(getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density);
  int roomHeight=cfg.smallestScreenWidthDp>=600?Math.max(440,Math.round(screenHdp*.46f)):Math.max(330,Math.round(screenHdp*(screenHdp<680?.50f:.47f)));
  final int fullH=dp(roomHeight);
  // The spacer reserves the room's natural height inside the scrolling page; the host keeps
  // the real RoomView overlaid at the scroll-derived rectangle.
  View roomSpacer=new View(this);roomSpacer.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  page.addView(roomSpacer,new LinearLayout.LayoutParams(-1,fullH));
  card=col();LinearLayout.LayoutParams cardLp=new LinearLayout.LayoutParams(-1,-2);cardLp.topMargin=dp(12);page.addView(card,cardLp);
  // Tail: trailing space at least as tall as the compact sticky room so the LAST setting can
  // always be scrolled out from under the pinned scene into the visible area below it.
  View tail=new View(this);tail.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
  page.addView(tail,new LinearLayout.LayoutParams(-1,Math.max(dp(210),Math.round(fullH*.58f))+dp(24)));
  parameterScroll.addView(page,new ScrollView.LayoutParams(-1,-2));
  StickyRoomHost host=new StickyRoomHost(this);
  root.addView(host,new LinearLayout.LayoutParams(-1,0,1));
  // ---- bottom dock: LOCAL player only (system-wide live state now lives in ⋮)
  mini=new LinearLayout(this);mini.setOrientation(1);mini.setPadding(dp(14),dp(10),dp(12),dp(6));mini.setBackground(cardBg());
  LinearLayout pr=row(),titles=col();playerTitle=text(fileName,15,WHITE);playerTitle.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));playerTitle.setSingleLine(true);playerTitle.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);playerStatus=text(message,10,GRAY);playerStatus.setMaxLines(2);titles.addView(playerTitle);titles.addView(playerStatus);pr.addView(titles,new LinearLayout.LayoutParams(0,-2,1));
  pr.addView(button("Open",this::pick));
  playButton=button("▶",this::togglePlay);playButton.setTextSize(22);playButton.setMinWidth(dp(52));playButton.setMinHeight(dp(52));playButton.setTextColor(0xffffffff);
  GradientDrawable orb=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff7f9cff,VIOLET,0xff4a56d8});orb.setShape(GradientDrawable.OVAL);orb.setStroke(dp(1),0x66bcd6ff);
  playButton.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40bcd6ff),orb,new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff8fb6ff,0xff6fd0ff}){{setShape(GradientDrawable.OVAL);}}));
  LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(dp(52),dp(52));pp.setMargins(dp(8),0,0,0);playButton.setLayoutParams(pp);pr.addView(playButton);
  mini.addView(pr);
  LinearLayout progress=row();clock=text("00:00 / 00:30",11,GRAY);clock.setWidth(dp(86));progress.addView(clock);timeline=new FxSeek(this);timeline.setMax(1000);styleSeek(timeline);progress.addView(timeline,new LinearLayout.LayoutParams(0,dp(34),1));timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){seekDragging=true;}public void onStopTrackingTouch(SeekBar b){engine.seek(engine.duration*b.getProgress()/1000.0);seekDragging=false;}public void onProgressChanged(SeekBar b,int v,boolean user){if(user)clock.setText(time(engine.duration*v/1000.0)+" / "+time(engine.duration));}});mini.addView(progress);LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(-1,-2);mp.topMargin=dp(12);root.addView(mini,mp);
  host.setup(parameterScroll,roomSpacer,room,fullH);
  renderCard();
 }
 /** Small circular glass button for the header. */
 private TextView iconButton(String s,Runnable on){TextView t=text(s,14,WHITE);t.setGravity(Gravity.CENTER);t.setMinWidth(dp(38));t.setMinHeight(dp(38));t.setPadding(dp(7),dp(5),dp(7),dp(5));t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33bcd6ff),glassCircle(),null));t.setOnClickListener(v->{on.run();Fx.flash(t);});Fx.press(t);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-2,-2);p.setMargins(dp(3),dp(2),dp(3),dp(2));t.setLayoutParams(p);return t;}
 private GradientDrawable glassCircle(){GradientDrawable d=new GradientDrawable();d.setShape(GradientDrawable.OVAL);d.setColors(new int[]{0xff141d30,0xff0d1422});d.setGradientType(GradientDrawable.LINEAR_GRADIENT);d.setOrientation(GradientDrawable.Orientation.TL_BR);d.setStroke(dp(1),STROKE);return d;}
 private GradientDrawable rounded(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
 /** Premium glass card background: subtle v-gradient + hairline border. */
 private GradientDrawable cardBg(){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff111a2c,0xff0c1220});d.setCornerRadius(dp(24));d.setStroke(dp(1),0x2212244a + STROKE);return d;}
 private GradientDrawable innerBg(){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff141e33,0xff0f1728});d.setCornerRadius(dp(18));d.setStroke(dp(1),0x331d2942);return d;}
 private GradientDrawable accentPill(){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff6f8cff,0xff4a56d8});d.setCornerRadius(dp(18));d.setStroke(dp(1),0x66bcd6ff);return d;}
 private GradientDrawable chipBg(boolean on){if(on)return accentPill();GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff141d30,0xff0f1626});d.setCornerRadius(dp(18));d.setStroke(dp(1),0x331d2942);return d;}

 private String time(double sec){long s=Math.max(0,(long)sec);return String.format(Locale.US,"%02d:%02d",s/60,s%60);}
 private void renderCard(){if(card==null)return;if(room!=null)room.ambience=ambienceOn();if(selected<0||selected>=Scene.COUNT)selected=2;card.removeAllViews();sliders.clear();card.setPadding(dp(16),dp(16),dp(16),dp(16));card.setBackground(cardBg());
  // v0.5.4 (user request): the card header is the System-wide background media effect block —
  // switch + readable live detail (was the "Spatial scene / 3D audio processing" heading). The
  // 3D processing enable switch moved to the ⋮ menu (Spatial scene 3D processing…).
  LinearLayout heading=row();LinearLayout headCol=col();TextView h=text("Background media effect",17,WHITE);h.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));headCol.addView(h);heading.addView(headCol,new LinearLayout.LayoutParams(0,-2,1));
  backgroundToggle=new FxSwitch(this);backgroundToggle.setContentDescription("System-wide background media effect");backgroundToggle.setChecked(StreamService.requested);styleSwitch(backgroundToggle);backgroundToggle.setOnCheckedChangeListener((v,on)->{if(updatingBackgroundToggle)return;if(on){requestSystemEffect();}else stopService(new Intent(this,StreamService.class));});heading.addView(backgroundToggle);card.addView(heading);
  backgroundStatus=text(StreamService.requested?"Active / connecting · notification has Stop":"Effect off · enable system-wide media",12,GRAY);backgroundStatus.setPadding(dp(2),dp(4),dp(2),dp(2));backgroundStatus.setLineSpacing(dp(2),1f);backgroundStatus.setMaxLines(6);card.addView(backgroundStatus);
  // S2 (build 3, item 3.1): hold-to-bypass, loudness-matched A/B. Press and HOLD to hear the same thing
  // without the spatial rendering; let go to return. The two sides are level-matched, so the comparison is
  // honest rather than "the louder one wins". Peak protection stays ON in both sides - see BypassCompare.
  TextView bypassBtn=button("Hold to bypass (A/B)",null);
  bypassBtn.setOnTouchListener((v,ev)->{
   int a=ev.getAction();
   if(a==android.view.MotionEvent.ACTION_DOWN){
    BypassCompare.active=true;
    v.setAlpha(.6f);
    toast("Bypassed - dry sound, same loudness, protection still on");
    return true;
   }
   if(a==android.view.MotionEvent.ACTION_UP||a==android.view.MotionEvent.ACTION_CANCEL){
    BypassCompare.active=false;
    v.setAlpha(1f);
    return true;
   }
   return false;
  });
  card.addView(bypassBtn);
  TextView bypassNote=text("Hold to compare against the unprocessed sound at the same loudness. Let go to return. Loudness protection is never bypassed.",11,GRAY);
  bypassNote.setPadding(dp(2),dp(2),dp(2),dp(4));card.addView(bypassNote);
  LinearLayout headRow=row();headRow.setPadding(0,dp(8),0,0);headRow.addView(pill("Head tracking · "+(headOn?"ON":"OFF"),headOn,this::headToggle));TextView rec=button("↺ Recenter",()->{headTracker.recenter();toast("Head tracking recentered");});headRow.addView(rec);card.addView(headRow);
  // v0.5.5 (owner report 2026-12-24: "the animation is gone completely"): a labelled control for the
  // holographic view's animation, and a line that always says what the animation is doing and why.
  card.addView(button("Room animation · "+motionLabel(),this::motionDialog));motionInfo=text(motionStatus(),11,GRAY);motionInfo.setPadding(dp(4),dp(2),dp(4),dp(4));motionInfo.setLineSpacing(dp(1.5f),1f);card.addView(motionInfo);
  LinearLayout movies=row();movies.setPadding(0,dp(8),0,0);for(int mode:new int[]{Scene.MOVIE_51,Scene.MOVIE_71}){final int m=mode;TextView choice=button(mode==Scene.MOVIE_51?"5.1-style Movie":"7.1-style Movie",()->activateMovie(m));choice.setTextSize(13);choice.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));choice.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33bcd6ff),chipBg(scene.mode==mode),null));choice.setTextColor(scene.mode==mode?0xffffffff:0xffc7d3ea);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(46),1);cp.setMargins(dp(3),dp(3),dp(3),dp(3));movies.addView(choice,cp);}card.addView(movies);
  TextView source=text(scene.routingLabel()+"\nInput: 2-channel PCM → binaural headphones. Not discrete surround or Atmos.",12,0xff9fb0cc);source.setPadding(dp(2),dp(8),dp(2),dp(6));source.setLineSpacing(dp(2),1f);card.addView(source);
  if(scene.movie()){Switch top=new FxSwitch(this);top.setText("Virtual Top Center · stereo-derived");top.setTextColor(WHITE);top.setChecked(scene.topEnabled);styleSwitch(top);top.setOnCheckedChangeListener((v,on)->{scene.topEnabled=on;changed();renderCard();});card.addView(top);card.addView(pill("Ambience steering · "+(ambienceOn()?"ON":"OFF"),ambienceOn(),this::ambienceToggle));addSlider(card,4,spreadLabel(),0,100,5);if(scene.mode==Scene.MOVIE_71)addSlider(card,7,"Rear share of the front/rear split (0-50)",0,50,1);}
  card.addView(row(button("Dynamics · limiter / leveler",this::dynamicsDialog)));dynamicsInfo=text(dynamicsStatus(),11,GRAY);dynamicsInfo.setPadding(dp(4),dp(2),dp(4),dp(4));dynamicsInfo.setLineSpacing(dp(1.5f),1f);card.addView(dynamicsInfo);
  card.addView(button("Dialogue clarity · Center-mid EQ"+(scene.movie()?"":" · no effect in this layout"),this::dialogueDialog));dialogueInfo=text(dialogueStatus(),11,GRAY);dialogueInfo.setPadding(dp(4),dp(2),dp(4),dp(4));card.addView(dialogueInfo);
  card.addView(capsLabel("SOURCES"));card.getChildAt(card.getChildCount()-1).setPadding(dp(2),dp(10),dp(2),dp(2));
  int[] tabOrder={1,0,4,2,8,3,6,5,7};for(int rowIndex=0;rowIndex<3;rowIndex++){LinearLayout tabs=row();for(int column=0;column<3;column++){final int index=tabOrder[rowIndex*3+column];String title=scene.name(index);TextView t=button(title,()->{selected=index;room.selected=index;room.burstSelection();renderCard();prefs.edit().putInt("selected",index).apply();});t.setTextSize(12);t.setMinHeight(dp(40));t.setPadding(dp(4),dp(4),dp(4),dp(4));t.setTextColor(index==selected?Color.WHITE:RoomView.COLORS[index]);t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33bcd6ff),chipBg(index==selected),null));t.setAlpha(index==Scene.LISTENER||scene.active(index)?1:.5f);LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,dp(42),1);tp.setMargins(dp(2),dp(3),dp(2),dp(3));tabs.addView(t,tp);}card.addView(tabs);}
  // v0.5.5 build 2, item 2.3: this pill was captioned "Top Center · ON/OFF" but tapping it only SELECTED
  // the object and never changed scene.topEnabled, so it looked like a switch and was not one. It now
  // does both. The separate "Virtual Top Center" Switch above is untouched, so the text that
  // source/tests/verify-balanced.py pins there ('scene.topEnabled=on;changed();renderCard();') still stands.
  if(scene.movie())card.addView(pill("Top Center · "+(scene.topEnabled?"ON":"OFF"),scene.topEnabled,()->{selected=Scene.TOP;room.selected=selected;scene.topEnabled=!scene.topEnabled;changed();renderCard();prefs.edit().putInt("selected",selected).apply();toast("Virtual Top Center "+(scene.topEnabled?"ON":"OFF"));}));
  LinearLayout panel=col();panel.setPadding(dp(16),dp(14),dp(16),dp(10));panel.setBackground(innerBg());LinearLayout.LayoutParams panelLp=new LinearLayout.LayoutParams(-1,-2);panelLp.topMargin=dp(8);panel.setLayoutParams(panelLp);TextView panelTitle=text(scene.name(selected),16,WHITE);panelTitle.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));panel.addView(panelTitle);addSlider(panel,0,"Left to right",-3,3,.1f);addSlider(panel,1,"Height",0,3.5f,.1f);addSlider(panel,2,"Back to front",-3,3,.1f);
  if(selected==Scene.LISTENER)addSlider(panel,5,"Facing",-180,180,5);else {addSlider(panel,3,"Level",-24,6,.5f);if(selected==4&&!scene.movie())addSlider(panel,4,spreadLabel(),0,100,5);LinearLayout r=row();CheckBox mute=new CheckBox(this);mute.setText("Mute");mute.setTextColor(WHITE);mute.setButtonTintList(ColorStateList.valueOf(LAV));mute.setChecked(scene.mute[selected]);mute.setOnCheckedChangeListener((v,on)->{scene.mute[selected]=on;changed();renderCard();});r.addView(mute);CheckBox solo=new CheckBox(this);solo.setText("Solo");solo.setTextColor(WHITE);solo.setButtonTintList(ColorStateList.valueOf(LAV));solo.setChecked(scene.solo[selected]);solo.setOnCheckedChangeListener((v,on)->{scene.solo[selected]=on;changed();renderCard();});r.addView(solo);r.addView(button("Clear",()->{Arrays.fill(scene.mute,false);Arrays.fill(scene.solo,false);changed();renderCard();}));panel.addView(r);}
  // F1 (build 2, item 2.7): "Play test tone" for the selected speaker. It is offered only when that
  // speaker can actually be heard in this layout, so there is no button that silently does nothing, and
  // "You" never gets one because nothing plays at the listening position.
  if(selected!=Scene.LISTENER){
   boolean canTone=SpeakerTestTone.canSound(scene,selected);
   TextView toneBtn=button(speakerTone.isPlaying()?"Stop test tone":"Play test tone",()->{
    if(speakerTone.isPlaying()){speakerTone.stop();toast("Test tone stopped");}
    else if(SpeakerTestTone.canSound(scene,selected)){
     if(dataset==null){toast("The renderer is still loading - try again in a moment");return;}
     if(speakerTone.play(dataset,scene,selected))toast("Soft test tone from "+scene.name(selected)+" - low volume, and it stops by itself");
     else toast(scene.name(selected)+" makes no sound in this layout");
    } else toast(scene.name(selected)+" makes no sound in this layout");
    renderCard();
   });
   toneBtn.setEnabled(canTone);toneBtn.setAlpha(canTone?1f:.4f);
   panel.addView(toneBtn);
   TextView toneNote=text(canTone?"A quiet noise from this speaker alone, placed exactly where it is drawn. Fixed low level, peak protection on.":"This speaker makes no sound in this layout.",11,GRAY);
   toneNote.setPadding(dp(2),dp(2),dp(2),0);panel.addView(toneNote);
  }
  // F4 (build 2, item 2.8): the distance and angle of this speaker as real numbers. They are computed
  // from the same Scene the renderer uses, by SceneNumbers, and the host test proves they match an
  // independent recomputation - including the measured fact that POSITIVE azimuth is the LEFT here.
  if(selected!=Scene.LISTENER&&selected>=0&&selected<Scene.COUNT){
   TextView nums=text(SceneNumbers.describe(scene,selected),12,CYAN);
   nums.setPadding(dp(2),dp(6),dp(2),0);panel.addView(nums);
   TextView numsTech=text(SceneNumbers.technical(scene,selected),11,GRAY);
   numsTech.setPadding(dp(2),dp(1),dp(2),0);panel.addView(numsTech);
  }
  // F5 (build 2, item 2.9): named seats, offered when "You" is the selected object. Each one is three
  // numbers written into the listener position - no new DSP, and the centre seat IS the app's default.
  if(selected==Scene.LISTENER){
   TextView seatTitle=text("Where you are sitting",13,WHITE);seatTitle.setPadding(dp(2),dp(8),dp(2),dp(2));panel.addView(seatTitle);
   int curSeat=ScenePresets.seatIndex(scene);
   for(int si=0;si<ScenePresets.seatCount();si++){
    final int which=si;
    boolean here=(curSeat==si);
    TextView sb=button((here?"\u2713 ":"")+ScenePresets.SEAT_NAMES[si],()->{
     ScenePresets.applySeat(scene,which);changed();syncSliders();renderCard();
     toast(ScenePresets.SEAT_NAMES[which]+" - "+SceneNumbers.technical(scene,2));
    });
    panel.addView(sb);
    TextView sd=text(ScenePresets.seatDetail(si),11,GRAY);sd.setPadding(dp(2),0,dp(2),dp(4));panel.addView(sd);
   }
   if(curSeat<0){TextView sd=text("You have dragged yourself to a custom position.",11,GRAY);sd.setPadding(dp(2),dp(2),dp(2),0);panel.addView(sd);}
  }
  card.addView(panel);if(scene.mode==Scene.FOUR_CORNERS||scene.mode==Scene.ALL_OBJECTS){
   addSlider(card,7,"Rear share of the front/rear split (0-50)",0,50,1);
   // F13: the label now says what it does and its real range. Range and units are unchanged - only the
   // words are - so no stored value and no sound changes.
   TextView rn=text("0 = everything in front, 50 = front and rear equally. This control exists only in this layout.",11,GRAY);
   rn.setPadding(dp(18),0,dp(4),dp(4));card.addView(rn);
  }controlDelivery=text("Settings saved locally",11,GRAY);controlDelivery.setPadding(dp(4),dp(6),dp(4),0);card.addView(controlDelivery);TextView input=button("Input: "+scene.routingLabel(),this::routing);card.addView(input);
  // F14 (build 2, item 2.11): one-tap layout presets. Each is a plain Scene the app could already be put
  // into by hand - no new DSP, no new mode. It asks first, because it replaces the saved room.
  card.addView(button("Layout preset…",this::layoutPreset));
  // F9 (build 2, item 2.12): the status panel. One TextView, updated from state that already exists.
  statusView=text(statusText(),11,GRAY);statusView.setPadding(dp(4),dp(8),dp(4),dp(4));card.addView(statusView);lastStatus=statusText();
  String note=scene.movie()?movieNote(selected):selected==Scene.LISTENER?"Listener facing changes sound. Rotating the room changes only the view.":scene.active(selected)?(scene.mode==Scene.ALL_OBJECTS?allObjectNote(selected):scene.mode==Scene.FOUR_CORNERS?"FL/FR are front; RL/RR are rear. Original L feeds FL/RL, R feeds FR/RR, with front+rear weights totaling 1 per channel (before levels). Default 15% rear; at 0%, rear is silent. This is not independent surround or stem separation; no synthetic room, delay or vocal extraction.":scene.mode==0?"Active: original "+(selected==2?"left":"right")+" channel. No vocal/stem extraction.":scene.mode==5?"Active: whole-file stereo ambience object. Width spreads its L/R directions; no reverb is added.":scene.mode==6?"Active: whole-file mono bass audition, low-pass shaped around 120 Hz. No duplicated bass feed.":"Active: whole file mixed to mono at this object. It is NOT an isolated stem unless your file is one."):"Idle in this routing mode. Choose Bring ALL objects together to feed every object simultaneously. Editing here stores its position; it is not an isolated instrument channel.";
  TextView desc=text(note,12,GRAY);desc.setPadding(dp(4),dp(10),dp(4),dp(4));desc.setLineSpacing(dp(2),1f);card.addView(desc);
  if(android.provider.Settings.Global.getFloat(getContentResolver(),android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,1)!=0){int n=Math.min(card.getChildCount(),12);for(int i=0;i<n;i++){final View child=card.getChildAt(i);animateIn(child,i);}}
 }
 /** ---- Room view animation (owner report 2026-12-24) ---- VISUAL ONLY: nothing here touches audio. */
 private int motionMode(){return prefs==null?0:prefs.getInt("motionMode",0);}
 /** F9 (build 2, item 2.12): one panel that says what is being captured and what is acting on the sound
  *  right now. Every field is read from state that ALREADY exists - no new flag, no new polling loop,
  *  and nothing is allocated per frame: this is called from renderCard() and from the existing 350 ms
  *  heartbeat, and the text is only pushed to the view when it actually changed. */
 private String statusText(){
  StringBuilder b=new StringBuilder();
  String target=prefs==null?"":prefs.getString("streamTarget",StreamProtocol.SYSTEM_MEDIA);
  boolean live=StreamService.requested,cap=StreamService.helperConnected;
  b.append("Capture: ").append(live?(cap?"RUNNING - ":"starting - "):"off").append(StreamProtocol.label(target));
  if(StreamService.stopping)b.append(" (stopping)");
  b.append('\n').append("Layout: ").append(scene.routingLabel());
  int muted=0,soloed=0;
  for(int i=0;i<Scene.SOURCES;i++){if(scene.mute[i])muted++;if(scene.solo[i])soloed++;}
  b.append('\n').append("Speakers: ").append(muted==0?"none muted":muted+" muted").append(soloed==0?"":", "+soloed+" soloed");
  MasterDynamics.Settings dyn=MasterDynamics.Settings.decode(prefs==null?null:prefs.getString("dynamics",null));
  b.append('\n').append("Loudness protection: ").append(dyn.protection?"ON":"OFF").append(" · leveler: ").append(dyn.leveler?"ON":"off");
  DialogueClarity.Settings dl=DialogueClarity.Settings.decode(prefs==null?null:prefs.getString("dialogue",null));
  b.append(" · dialogue clarity: ").append(dl.enabled?(scene.movie()?"ON":"on, but no effect in this layout"):"off");
  b.append('\n').append("Ambience steering: ").append(ambienceOn()?"ON":"off").append(" · head tracking: ").append(headOn?"ON, yaw "+String.format(Locale.US,"%.0f°",headYawDeg):"off");
  b.append('\n').append("Effect: ").append(live?"acting on system media":"not running - local preview only");
  return b.toString();
 }
 private TextView statusView;private String lastStatus="";
 private String motionLabel(){int m=room==null?motionMode():room.motionMode;return m==1?"always on":m==2?"off":"automatic";}
 private String motionStatus(){
  if(room==null)return "Room view animation is starting.";
  String note=room.motionNote();
  if(room.animationRunning()&&note.length()==0)return "The room view is animating.";
  if(note.length()>0)return note+". Change this with Room animation above.";
  return "The room view is animating.";}
 private void motionDialog(){
  int cur=room==null?motionMode():room.motionMode;
  String[] items={"Automatic - follow the phone (battery saver slows it, 'remove animations' stops it)",
                 "Always on - animate even in battery saver and even if the system asks for no animation",
                 "Off - never animate the room view"};
  new AlertDialog.Builder(this).setTitle("Room view animation")
   .setSingleChoiceItems(items,cur,(d,w)->{if(room!=null)room.motionMode=w;prefs.edit().putInt("motionMode",w).apply();if(room!=null)room.ensureAnimating();room.invalidate();renderCard();d.dismiss();})
   .setMessage("This is what the holographic room view does between touches: the speaker pulse rings, the beams, the floor energy and the level wave. It never changes the sound.\n\nYour report: the animation had stopped completely. Cause found in the code: the animation loop switched itself off whenever the phone was in battery saver (yours was at 21%) and nothing ever switched it back on, and the view never said why. Battery saver now only slows the animation instead of stopping it, the loop restarts itself, and any reason is written at the top of the view.\n\nCurrently: "+motionStatus())
   .setPositiveButton("Done",null).show();}
 /** 5.4 (F6): the layout as text, including every sound control, so a reinstall can be undone exactly. */
 private String layoutExport(){
  Scene s=scene;StringBuilder b=new StringBuilder("ROOMSTAGE-LAYOUT-1\n");
  b.append("scene=").append(s.encode()).append("\n");
  b.append("controls=").append(userControls().encode()).append("\n");
  b.append("app=").append(appChoice.encode()).append("\n");
  return b.toString();
 }
 /** 5.4 (F6): write it to a real document the owner chooses, so it outlives the app itself. */
 private void exportLayout(){
  try{
   Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);
   i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("text/plain");
   i.putExtra(Intent.EXTRA_TITLE,"roomstage-layout.txt");
   exportPending=layoutExport();
   startActivityForResult(i,4211);
  }catch(Throwable t){toast("This device would not open the file chooser: "+t.getClass().getSimpleName());}
 }
 /** 5.4 (F6): actually write the chosen document. Without this the picker opened and nothing was ever saved,
  *  which would have been the same class of defect as the 3.11 switch that did nothing. */
 private void saveLayoutTo(android.net.Uri uri){
  java.io.OutputStream os=null;
  try{
   os=getContentResolver().openOutputStream(uri,"wt");
   if(os==null){toast("That location could not be written to");return;}
   os.write(exportPending.getBytes("UTF-8"));os.flush();
   toast("Layout saved to that file. It will still be there after you reinstall.");
  }catch(Throwable t){toast("Could not save the layout: "+t.getClass().getSimpleName());}
  finally{if(os!=null)try{os.close();}catch(Throwable ignored){}}
 }
 /** 5.4 (F6): hand it to any app - mail, notes, a messenger, another device. */
 private void shareLayout(){
  try{
   Intent i=new Intent(Intent.ACTION_SEND);
   i.setType("text/plain");
   i.putExtra(Intent.EXTRA_SUBJECT,"Room Stage layout");
   i.putExtra(Intent.EXTRA_TEXT,layoutExport());
   startActivity(Intent.createChooser(i,"Share this layout"));
  }catch(Throwable t){toast("This device would not open the share menu: "+t.getClass().getSimpleName());}
 }
 /** 5.3 (F3) and 5.5 (F12): the truth about the picture, in one line, for the screen. */
 private String pictureTruth(){
  String clash=LayoutCheck.sameSpotWarning(scene);
  return (clash==null?"No two speakers share a spot.":clash)
   +"\n"+"You can hear "+LayoutCheck.audibleCount(scene)+" of the objects in this layout right now. Anything else drawn here is not reaching the sound.";
 }
 /** Copy the whole room as one line of text, so it survives uninstalling the app. */
 private void copySceneText(){
  try{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(android.content.ClipData.newPlainText("RoomStage scene",layoutExport()));toast("Layout copied, including every sound control. Keep it somewhere safe, then use Import a scene from text after reinstalling.");}
  catch(Exception e){toast("Could not copy the layout");}}
 /** Same field counts that Scene.decode() insists on, checked BEFORE the current room is replaced, because
  *  Scene.decode() answers a damaged line with a brand new default scene, which would silently wipe it. */
 private boolean looksLikeScene(String v){if(v==null)return false;try{String[] a=v.split(",");if(a.length<1)return false;
  if(a[0].equals("ROOM3"))return a.length==66;if(a[0].equals("ROOM2"))return a.length==59;if(a[0].equals("ROOM1"))return a.length==46;}catch(Exception ignored){}return false;}
 private void importSceneText(){
  EditText input=new EditText(this);input.setSingleLine(false);input.setMinLines(3);input.setHint("ROOM3,0.0,1.3,1.2,0.0,…");input.setText("");
  new AlertDialog.Builder(this).setTitle("Import a scene from text")
   .setMessage("Paste a scene line copied from RoomStage (it starts with ROOM3, or ROOM2 / ROOM1). Anything unreadable is rejected and your current room is kept.")
   .setView(input)
    .setPositiveButton("Import",(d,w)->{String v=input.getText().toString().trim();if(!looksLikeScene(v)){toast("That is not a complete scene line, so your room was NOT changed");return;}scene=Scene.decode(v);room.scene=scene;changed();renderCard();toast("Scene imported");})
   .setNegativeButton("Cancel",null).show();}
 // -------------------------------------------------------------------------------------------------
 // Build 3 of agents/PLAN-BUILDS.md: the owner's new sound controls. Every one of them is neutral at its
 // default, and SpatialControls.apply() returns the scene it was given when they are, so with nothing turned
 // on the prepared bank and therefore the shipped sound cannot differ at all.
 private UserControls userControls(){return userControls;}
 private int dialogueObjectIndex(){return userControls.dialogueObject>=0&&userControls.dialogueObject<Scene.SOURCES?userControls.dialogueObject:SpatialControls.CENTRE_VOICE;}
 private void loadUserControls(){userControls=UserControls.decode(prefs.getString("controls",null));appChoice=AppChoice.decode(prefs.getString("appchoice",null),Build.VERSION.SDK_INT);}
 private void saveUserControls(UserControls next){userControls=next==null?UserControls.neutral():next;prefs.edit().putString("controls",userControls.encode()).apply();if(engine!=null)engine.userControls=userControls;changed();renderCard();}
 private void saveAppChoice(AppChoice next){appChoice=next==null?AppChoice.off(Build.VERSION.SDK_INT):next;prefs.edit().putString("appchoice",appChoice.encode()).apply();renderCard();}
 private interface OnSeek{void set(int progress);}
 private void seekRow(LinearLayout l,String label,int max,int progress,OnSeek cb){final TextView v=text(label,14,WHITE);l.addView(v);SeekBar s=new FxSeek(this);s.setMax(max);s.setProgress(progress);s.setContentDescription(label);l.addView(s);s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int p,boolean user){if(user)cb.set(p);}});}
 private void soundControls(){
  final UserControls c=userControls();
  LinearLayout l=col();l.setPadding(dp(20),dp(10),dp(20),dp(10));
  l.addView(text("Everything here starts neutral, and while it is neutral your sound is BIT-IDENTICAL to what it was - not close, identical. Turn something on and it is measured, not guessed.",13,GRAY));
  final TextView state=text("",13,LAV);l.addView(state);
  seekRow(l,"3.3  Left / right balance  (0 = centred)",24,Math.round(c.balanceDb)+12,new OnSeek(){public void set(int p){saveUserControls(userControls().withBalanceDb(p-12));state.setText(controlsSummary());}});
  seekRow(l,"3.3  Centre voice level  (0 dB = unchanged)",24,Math.round(c.centreVoiceDb)+12,new OnSeek(){public void set(int p){saveUserControls(userControls().withCentreVoiceDb(p-12));state.setText(controlsSummary());}});
  seekRow(l,"3.5  Bass bus level  (0 dB = unchanged)",24,Math.round(c.bassDb)+12,new OnSeek(){public void set(int p){saveUserControls(userControls().withBass(p-12,userControls().bassSplitHz));state.setText(controlsSummary());}});
  seekRow(l,"3.6  Room size / speaker distance  (1.00 = unchanged)",150,Math.round((c.roomSize-0.5f)*100),new OnSeek(){public void set(int p){saveUserControls(userControls().withRoomSize(0.5f+p/100f));state.setText(controlsSummary());}});
  seekRow(l,"3.7  Loudness target  (in dBFS, 0 = the current -18)",24,Math.round(c.loudnessTargetDb)+30,new OnSeek(){public void set(int p){saveUserControls(userControls().withNight(userControls().nightMode,p-30));state.setText(controlsSummary());}});
  seekRow(l,"3.2  Click-free control changes  (0 ms = off)",100,c.clickFreeMs,new OnSeek(){public void set(int p){saveUserControls(userControls().withClickFreeMs(p));state.setText(controlsSummary());}});
  seekRow(l,"3.8  Fade instead of cut on stop  (0 ms = off)",1000,c.stopFadeMs,new OnSeek(){public void set(int p){saveUserControls(userControls().withStopFadeMs(p));state.setText(controlsSummary());}});
  seekRow(l,"3.9  Rise quietly at start  (0 ms = off)",1000,c.safeStartMs,new OnSeek(){public void set(int p){saveUserControls(userControls().withSafeStart(p,userControls().volumeCapDb));state.setText(controlsSummary());}});
  seekRow(l,"3.9  Maximum volume cap  (0 = no cap, in dBFS)",30,Math.round(-c.volumeCapDb),new OnSeek(){public void set(int p){saveUserControls(userControls().withSafeStart(userControls().safeStartMs,-p));state.setText(controlsSummary());}});
  l.addView(pill("3.5  Bass split · "+c.bassSplitHz+" Hz",c.bassSplitHz==UserControls.SPLIT_120,()->{saveUserControls(userControls().withBass(userControls().bassDb,userControls().bassSplitHz==UserControls.SPLIT_80?UserControls.SPLIT_120:UserControls.SPLIT_80));state.setText(controlsSummary());soundControlsAgain();}));
  l.addView(pill("3.7  Night setting · "+(c.nightMode?"ON":"OFF"),c.nightMode,()->{saveUserControls(userControls().withNight(!userControls().nightMode,userControls().loudnessTargetDb));state.setText(controlsSummary());soundControlsAgain();}));
  l.addView(pill("3.4  Dialogue clarity in ALL layouts · "+(c.dialogueAllLayouts?"ON":"OFF"),c.dialogueAllLayouts,()->{saveUserControls(userControls().withDialogueAllLayouts(!userControls().dialogueAllLayouts,userControls().dialogueObject));state.setText(controlsSummary());soundControlsAgain();}));
  l.addView(pill("3.4  Aim dialogue clarity at · "+scene.name(dialogueObjectIndex()),c.dialogueObject>=0,()->{saveUserControls(userControls().withDialogueAllLayouts(userControls().dialogueAllLayouts,(dialogueObjectIndex()+1)%Scene.SOURCES));state.setText(controlsSummary());soundControlsAgain();}));
  seekRow(l,"5.7  Headphone crossfeed  (0 = off)",60,Math.round(c.crossfeed*100/0.6f),new OnSeek(){public void set(int p){saveUserControls(userControls().withCrossfeed(p*0.6f/60f));state.setText(controlsSummary());}});
  seekRow(l,"5.6  Surround / back speaker delay  (0 ms = off, max 25)",25,Math.round(c.surroundDelayMs),new OnSeek(){public void set(int p){saveUserControls(userControls().withSurroundDelayMs(p));BinauralEnhanced.surroundDelayMs=userControls().surroundDelayMs;state.setText(controlsSummary());}});
  l.addView(pill("3.11  "+appChoice.label(),appChoice.usesPerAppChoice(),()->{saveAppChoice(appChoice.withExperimentalPerApp(!appChoice.experimentalPerApp));toast(appChoice.explanation());soundControlsAgain();}));
  l.addView(text(appChoice.explanation(),12,GRAY));
  l.addView(button("Turn EVERYTHING back to neutral",()->{saveUserControls(UserControls.neutral());toast("All sound controls are neutral again - your sound is bit-identical to the shipped default");soundControlsAgain();}));
  l.addView(text("Every control on this screen is now applied to the live sound. With ALL of them neutral the output is BIT-IDENTICAL to what it was before this screen existed - measured, not claimed: the shipped-sound hash is unchanged, and every control has been proved to change it when switched on.",12,GRAY));
  state.setText(controlsSummary());
  new AlertDialog.Builder(this).setTitle("Sound controls").setView(l).setPositiveButton("Done",(d,w)->{changed();renderCard();}).show();
 }
 private void soundControlsAgain(){ui.postDelayed(()->{if(!destroyed)soundControls();},60);}
 private String controlsSummary(){UserControls c=userControls();if(c.isNeutral())return "ALL NEUTRAL - the shipped sound, bit for bit.";return "balance "+String.format(Locale.US,"%+.0f",c.balanceDb)+" dB · centre "+String.format(Locale.US,"%+.0f",c.centreVoiceDb)+" dB · bass "+String.format(Locale.US,"%+.0f",c.bassDb)+" dB at "+c.bassSplitHz+" Hz · room "+String.format(Locale.US,"%.2f",c.roomSize)+"x"+(c.nightMode?" · NIGHT":"")+" · target "+String.format(Locale.US,"%.0f",c.loudnessTargetDb)+" dBFS";}
 /** What the 3D scene rebuild actually costs ON THIS PHONE. This is the number the owner needs for the reported
  *  3D lag, measured on their own device rather than guessed from a server. */
 private String prepareCost(){double ms=lastPrepareNanos/1e6,worst=worstPrepareNanos/1e6;
  return "3D scene rebuild (Bank.prepare) on THIS device: last "+String.format(Locale.US,"%.2f",ms)+" ms · worst "
   +String.format(Locale.US,"%.2f",worst)+" ms · "+prepareCount+" rebuilds · ambience steering was "
   +(lastPrepareAmbience?"ON":"OFF")+"\nOne audio block is 10.67 ms and the rebuild is throttled at 33 ms. If the worst number above is near or over 33 ms, that IS the 3D stutter. Turn Ambience steering OFF and compare: on a fast desktop CPU, ambience steering made this rebuild about 5.7x more expensive (1.65 ms against 0.29 ms).";}
 private DialogueClarity.Settings claritySettings(){return DialogueClarity.Settings.decode(prefs.getString("dialogue",null));}
 private void saveClarity(boolean enabled,float strength){DialogueClarity.Settings settings=new DialogueClarity.Settings(enabled,strength);prefs.edit().putString("dialogue",settings.encode()).apply();engine.dialogueSettings=settings;}
 private String dialogueStatus(){DialogueClarity.Settings s=claritySettings();float mix=StreamService.requested?StreamService.latest.getFloat("dialogueMix",0):engine.dialogueMix;return "Dialogue clarity "+(s.enabled?Math.round(s.strength*100)+"%":"OFF")+(scene.movie()?" · applied to "+scene.name(dialogueObjectIndex()):(userControls.dialogueAllLayouts?" · applied to "+scene.name(dialogueObjectIndex())+" (all layouts ON)":" · NO EFFECT in this layout - turn on 'Dialogue clarity in all layouts' in Sound controls"))+" · wet "+Math.round(mix*100)+"%";}
 private void dialogueDialog(){DialogueClarity.Settings settings=claritySettings();LinearLayout content=col();content.setPadding(dp(20),dp(10),dp(20),dp(12));content.addView(text("Ship 2 · before Center-mid spatialization\n5.1-style and 7.1-style Movie modes only. Existing spatial modes and dialogue EQ are retained; this release adds an optional movie Top Center and replaces master leveling. Starts OFF so your working sound is preserved.",13,GRAY));
  Switch on=new FxSwitch(this);on.setText("Dialogue clarity");on.setTextColor(WHITE);on.setMinHeight(dp(52));on.setChecked(settings.enabled);content.addView(on);
  TextView strength=text("Clarity strength: "+Math.round(settings.strength*100)+"%",14,WHITE);content.addView(strength);SeekBar slider=new FxSeek(this);slider.setMax(100);slider.setProgress(Math.round(settings.strength*100));slider.setContentDescription("Center-mid dialogue clarity strength");content.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));
  content.addView(text("Begin at 50%. Full strength: broad −4 dB cut near 300 Hz and +4 dB presence bell near 3.2 kHz on the derived Center-mid feed—not the entire mix. Strength blends EQ with the original center. Live changes fade over 100 ms. No lookahead or new audio buffer delay.\n\nThis does not isolate dialogue: centered music and effects are affected too. Too much can thin voices or emphasize sibilance. No bass/front/surround EQ or extra center gain is added. Other original stereo feeds still contain dialogue.\n\nFor A/B, keep system volume and Ship 1 settings fixed, then toggle this control on the same passage. The leveler may adapt over several seconds. Spatial bypass disables the audible clarity contribution; master dynamics remain active. No real-device listening test has been performed by the builder.",12,GRAY));
  on.setOnCheckedChangeListener((v,enabled)->saveClarity(enabled,slider.getProgress()/100f));slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int value,boolean user){if(user){strength.setText("Clarity strength: "+value+"%");saveClarity(on.isChecked(),value/100f);}}});ScrollView scroll=new ScrollView(this);scroll.addView(content);new AlertDialog.Builder(this).setTitle("Ship 2 · Dialogue clarity").setView(scroll).setPositiveButton("Done",null).show();
 }
 private MasterDynamics.Settings dynamicsSettings(){return MasterDynamics.Settings.decode(prefs.getString("dynamics",null));}
 private void saveDynamics(boolean protection,boolean leveler,float strength){MasterDynamics.Settings settings=new MasterDynamics.Settings(protection,leveler,strength,dynamicsSettings().outputDb);prefs.edit().putString("dynamics",settings.encode()).apply();engine.dynamicsSettings=settings;}
 private void saveVolume(float db){MasterDynamics.Settings old=dynamicsSettings(),next=new MasterDynamics.Settings(old.protection,old.leveler,old.strength,db);prefs.edit().putString("dynamics",next.encode()).apply();engine.dynamicsSettings=next;}
 private String targetStateLabel(int state){switch(state){case MasterDynamics.BOOST_LIMIT:return "BOOST LIMIT · target unreachable at +6 dB";case MasterDynamics.CUT_LIMIT:return "CUT LIMIT · target unreachable at −15 dB";case MasterDynamics.PEAK_LIMITED:return "PEAK LIMITED · feedback boost held";case MasterDynamics.SILENT:return "SILENCE · feedback held";case MasterDynamics.PARTIAL_STRENGTH:return "PARTIAL STRENGTH · reference correction blended";case MasterDynamics.DISABLED:return "LEVELER OFF";default:return "LONG-TERM REFERENCE LEVELING";}}
 private String dynamicsStatus(){MasterDynamics.Settings s=dynamicsSettings();Bundle b=StreamService.latest;boolean live=StreamService.requested;float gain=live?b.getFloat("levelerGain",1):engine.levelerGain,pre=live?b.getFloat("autoPreampDb",0):engine.autoPreampDb,limit=live?b.getFloat("limiterDb",0):engine.reduction,out=live?b.getFloat("targetOutputDb",-120):engine.targetOutputDb,fb=live?b.getFloat("feedbackDb",0):engine.feedbackDb,error=live?b.getFloat("targetErrorDb",0):engine.targetErrorDb,reference=live?b.getFloat("referenceOutputDb",-120):engine.referenceOutputDb,volume=live?b.getFloat("volumeGainDb",0):engine.volumeGainDb;int status=live?b.getInt("targetState",MasterDynamics.SILENT):engine.targetState;
  return "Protection "+(s.protection?"ON":"OFF")+" · Leveler "+(s.leveler?Math.round(s.strength*100)+"%":"OFF")+"\nReference −18.0 / leveled "+String.format(Locale.US,"%.1f",reference)+" dBFS RMS (2 s)\nFINAL DSP out "+String.format(Locale.US,"%.1f",out)+" dBFS RMS · Volume "+String.format(Locale.US,"%+.1f",volume)+" dB\n"+targetStateLabel(status)+"\nAuto "+String.format(Locale.US,"%.1f",pre)+" dB · Level "+String.format(Locale.US,"%+.1f",20*Math.log10(Math.max(1e-9,gain)))+" dB · Calibration "+String.format(Locale.US,"%+.1f",fb)+" dB · Limit "+String.format(Locale.US,"%.1f",limit)+" dB";
 }
 private void dynamicsDialog(){MasterDynamics.Settings settings=dynamicsSettings();LinearLayout content=col();content.setPadding(dp(20),dp(10),dp(20),dp(12));
  content.addView(text("0.5.4 · sticky 3D scene + Google Filament + perspective holo view 3D spatial scene + head tracking + ambience steering + smoother reference leveling + independent final volume\nApplies to live capture and local demo. Spatial bypass does not disable these master controls. No lookahead or added audio buffering.",13,GRAY));
  targetDialogInfo=text(dynamicsStatus(),13,WHITE);targetDialogInfo.setTextIsSelectable(true);targetDialogInfo.setPadding(0,dp(10),0,dp(10));content.addView(targetDialogInfo);
  Switch protection=new FxSwitch(this);protection.setText("Auto-preamp + peak limiter");protection.setTextColor(WHITE);protection.setMinHeight(dp(52));protection.setChecked(settings.protection);content.addView(protection);
  content.addView(text("Filter-response headroom estimate; linked sample ceiling 0.944 (~−0.5 dBFS), 80 ms release. Not true-peak or hearing protection. Cannot repair source clipping.",12,GRAY));
  Switch leveler=new FxSwitch(this);leveler.setText("Volume leveler");leveler.setTextColor(WHITE);leveler.setMinHeight(dp(52));leveler.setChecked(settings.leveler);content.addView(leveler);
  TextView strength=text("Leveler strength: "+Math.round(settings.strength*100)+"%",14,WHITE);content.addView(strength);SeekBar slider=new FxSeek(this);slider.setMax(100);slider.setProgress(Math.round(settings.strength*100));slider.setContentDescription("Volume leveler strength");content.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));
  content.addView(button("Final volume & safety",this::safety));
  content.addView(text("100% strength aims for a longer-term −18 dBFS RMS REFERENCE before final volume and peak protection. Opura-informed 2 s amplitude averaging and slow measured-reference calibration avoid chasing individual bass beats. Natural short-term output variation remains; adaptation across different passages can take several seconds. This is not a bit-identical Opura port.\n\nFinal volume is independent: 0 dB = unity, range −18 to +6 dB. The leveler does not undo this adjustment. Positive boost can engage the limiter, reduce dynamics and reintroduce pumping; begin at 0 dB and low system volume. The top and Dynamics FINAL meters share the same actual post-protection 200 ms measurement. The reference has a separate 2 s meter.\n\nLeveler gain stays within −15…+6 dB. BOOST LIMIT / CUT LIMIT refers to the reference. PEAK LIMITED refers to final sample protection. Lower strengths blend correction. Silence never drives upward calibration; sustained silence clears retained positive boost. Leveler OFF returns gain to unity over 0.6 s, but independent final volume remains active.\n\nNo new audio buffer/lookahead or bass boost. Strong leveling or high final volume can still cause modulation, expose noise or alter dynamics. Digital RMS is not LUFS, earphone SPL or hearing protection. Meters are before the temporary routing Silence-test mute, Android volume and DAC. Keep protection ON and system volume LOW. Stop/reconnect can restore louder dry playback.",12,GRAY));
  protection.setOnCheckedChangeListener((v,on)->saveDynamics(on,leveler.isChecked(),slider.getProgress()/100f));leveler.setOnCheckedChangeListener((v,on)->saveDynamics(protection.isChecked(),on,slider.getProgress()/100f));
  slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}public void onProgressChanged(SeekBar b,int value,boolean user){if(user){strength.setText("Leveler strength: "+value+"%");saveDynamics(protection.isChecked(),leveler.isChecked(),value/100f);}}});
  ScrollView scroll=new ScrollView(this);scroll.addView(content);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Dynamics · reference / final output").setView(scroll).setPositiveButton("Done",null).create();dialog.setOnDismissListener(d->targetDialogInfo=null);dialog.show();
 }
 private void activateMovie(int mode){
  if(scene.mode==mode){toast("Already selected; use Reset to restore this layout");return;}
  prefs.edit().putString("movieSaved/"+scene.mode,scene.encode()).apply();float trim=scene.trim;boolean enabled=scene.enabled;
  String saved=prefs.getString("movieSaved/"+mode,null);Scene next=saved==null?Scene.movie(mode):Scene.decode(saved);if(next.mode!=mode)next=Scene.movie(mode);
  next.trim=trim;next.enabled=enabled;scene=next;room.scene=scene;selected=0;room.selected=0;changed();renderCard();
 }
 private String movieNote(int source){if(source==Scene.TOP)return "Optional Top Center: high-band stereo mid, not a decoded height/Atmos channel. Enabling it shares the original center budget (center 0.16 M + top 0.08 M). No added bass feed, reverb or reflections. Generic HRTF elevation is not guaranteed. Use the Top switch to enable; position, level, mute and solo are real DSP controls.";if(source==Scene.LISTENER)return "Original movie sources start at ear height; optional Top Center starts elevated. Facing changes sound; camera changes only the drawing.";if(!scene.active(source))return "Unused in 5.1-style mode. Switch to 7.1-style to activate the side pair. This is a virtual layout, not recovered movie channels.";if(source==0)return "Center: "+(scene.topEnabled?"0.16":"0.24")+" × (L+R)/2 above the bass split. All centered content, not isolated dialogue. No automatic dialogue extraction or boost.";if(source==5)return "Bass: 15% of each original low band to this mono bus; 85% stays at each front. Shared ~120 Hz one-pole split, not a decoded LFE channel or bass boost.";if(source==2||source==3)return "Front: matching original stereo channel, with shared bass management. No personalized KZ equalization. Flat headphone EQ; measured generic HRTFs still color sound.";return "Surround: opposite-polarity stereo difference (L−R)/2 above the bass split. Mono cancels here. 7.1-style splits a fixed difference budget between side and back pairs. Level, position, mute and solo change real filters; no auto gain redistribution.";}
 private void activateAll(){scene.mode=Scene.ALL_OBJECTS;Arrays.fill(scene.solo,false);changed();renderCard();}
 private String allObjectNote(int source){String routing=source==0?"Vocal: 0.16 × stereo mid (L+R)/2, high-band. Contains ALL centered content, not extracted vocals.":source==1?"Top Center: 0.08 × stereo mid, high-band, positioned above you. This does not recover a real height channel; perceived elevation depends on HRTF fit.":source==4?"Ambience: quiet opposite-polarity stereo side feeds (L−R)/2 at spread directions. Side content is not isolated room ambience, and mono input cancels here. Width changes actual directions; no reverb.":source==5?"Sub: low-passed input only (~120 Hz). Each input sends 25% of its low band here and 75% to its front object. This is a normalized shared bass bus, not a full-volume extra bass copy.":source==6||source==7?"Rear: stereo-derived high-band feed from the matching original channel. Direct stereo budget is shared front/rear; there is no independent rear recording.":"Front: matching original stereo channel, with most direct high-band weight plus 75% of its low band. Front/rear, mid and side are budgeted, not each full-strength copies.";return routing+" All eight objects remain together. Mute/solo/level/position apply to the selected feed; muting does not boost the others. Start at low volume.";}
 private static final class Slider{int kind;float min,step;SeekBar seek;TextView value;Slider(int k,float m,float st,SeekBar s,TextView v){kind=k;min=m;step=st;seek=s;value=v;}}
 private float read(int kind){switch(kind){case 0:return scene.x[selected];case 1:return scene.y[selected];case 2:return scene.z[selected];case 3:return scene.db[selected];case 4:return scene.width*100;case 5:return scene.facing;case 7:return scene.rear*100;default:return scene.trim;}}
 private String format(int k,float v){if(k==0)return Math.abs(v)<.05?"Middle":String.format(Locale.US,"%.1f m %s",Math.abs(v),v<0?"left":"right");if(k==1)return String.format(Locale.US,"%.1f m up",v);if(k==2)return Math.abs(v)<.05?"Middle":String.format(Locale.US,"%.1f m to the %s",Math.abs(v),v<0?"back":"front");if(k==3||k==6)return String.format(Locale.US,"%+.1f dB",v);if(k==4||k==7)return Math.round(v)+"%";return Math.abs(v)<1?"Straight ahead":Math.round(Math.abs(v))+"° "+(v<0?"left":"right");}
 private void write(int k,float v){switch(k){case 0:scene.x[selected]=v;break;case 1:scene.y[selected]=v;break;case 2:scene.z[selected]=v;break;case 3:scene.db[selected]=v;break;case 4:scene.width=v/100;break;case 5:scene.facing=v;break;case 7:scene.rear=v/100;break;default:scene.trim=v;}}
 private void addSlider(LinearLayout parent,int kind,String label,float min,float max,float step){LinearLayout r=row();TextView name=text(label,14,0xffd5deee),value=text(format(kind,read(kind)),14,CYAN);value.setGravity(Gravity.RIGHT);value.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));r.addView(name,new LinearLayout.LayoutParams(0,-2,1));r.addView(value);parent.addView(r);SeekBar seek=new FxSeek(this);seek.setMax(Math.round((max-min)/step));seek.setProgress(Math.round((read(kind)-min)/step));styleSeek(seek);seek.setContentDescription(label);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(40));p.topMargin=dp(2);p.bottomMargin=dp(12);parent.addView(seek,p);sliders.add(new Slider(kind,min,step,seek,value));seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}public void onProgressChanged(SeekBar s,int progress,boolean user){if(user){float v=min+progress*step;write(kind,v);value.setText(format(kind,v));pop(value);s.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);changed();}}});}
 private void syncSliders(){for(Slider s:sliders){float v=read(s.kind);s.seek.setProgress(Math.round((v-s.min)/s.step));s.value.setText(format(s.kind,v));}}
 private boolean ambienceOn(){return AmbienceSteerer.Settings.decode(prefs.getString("ambience",null)).enabled;}
 private void ambienceToggle(){
  boolean next=!ambienceOn();
  if(next&&!prefs.getBoolean("ambienceNotice",false)){
   new AlertDialog.Builder(this).setTitle("Ambience steering · first listen")
    .setMessage("Optional gentle surround steering for the 5.1/7.1-style Movie modes.\n\n\u00b7 Stereo-derived diffuse estimate only: no discrete 5.1/7.1, Atmos, rear channels, dialogue isolation or guaranteed overhead.\n\u00b7 Centered/coherent material stays in front; only a confidence-weighted diffuse estimate steers to the existing surrounds.\n\u00b7 Gain is bounded \u22122.0 / +3.0 dB and moves slowly (linked, no swish or pump). Existing peak protection and Dialogue Clarity are unchanged.\n\u00b7 Default OFF: your current sound is unchanged until you enable it.\n\nStart at low volume and A/B with the toggle. First-pass device listening is still on you; the builder performed host-level tests only.")
    .setPositiveButton("Enable",(d,w)->{prefs.edit().putBoolean("ambienceNotice",true).apply();ambienceApply(true);})
    .setNegativeButton("Cancel",null).show();
   return;
  }
  ambienceApply(next);
 }
 private void ambienceApply(boolean on){
  prefs.edit().putString("ambience",new AmbienceSteerer.Settings(on).encode()).apply();
  engine.ambienceSettings=new AmbienceSteerer.Settings(on);
  renderCard();changed();
 }
 private void onHead(boolean enabled,float yawDeg){headOn=enabled;headYawDeg=enabled?yawDeg:0;if(room!=null){room.headYawDeg=headYawDeg;room.invalidate();}StreamService.headUpdate(enabled,yawDeg);if(HeadTracker.needPrepare(enabled,localPreparedHead,yawDeg,localPreparedYaw)){localPreparedHead=enabled;localPreparedYaw=yawDeg;if(!filterScheduled){filterScheduled=true;ui.postDelayed(rebuildFilter,33);}}}
 private void headToggle(){
  boolean next=!headOn;
  if(next&&!headTracker.available()){toast("No rotation sensor available on this device");return;}
  if(next&&!prefs.getBoolean("headNotice",false)){
   new AlertDialog.Builder(this).setTitle("Head tracking · first listen")
    .setMessage("Yaw-only world lock: the soundstage stays fixed in the room while you turn your head.\n\n\u00b7 Hold the device UPRIGHT (portrait) or strap it screen-forward on your head.\n\u00b7 Tap Recenter after you settle facing the screen. Slow yaw drift is normal; recenter anytime.\n\u00b7 Turning your head right should move the soundstage left relative to you.\n\u00b7 Motion-to-sound latency is NOT measured by the builder; host tests cover the math, device feel is on you.\n\u00b7 Default OFF; your sound is unchanged until you enable it.")
    .setPositiveButton("Enable",(d,w)->{prefs.edit().putBoolean("headNotice",true).apply();headApply(true);})
    .setNegativeButton("Cancel",null).show();
   return;
  }
  headApply(next);
 }
 private void headApply(boolean on){prefs.edit().putBoolean("headtrack",on).apply();headTracker.setEnabled(on);if(!on){headOn=false;headYawDeg=0;localPreparedHead=false;localPreparedYaw=0;}renderCard();}
 private void changed(){BypassCompare.active=false;speakerTone.stop();room.invalidate();prefs.edit().putString("scene",scene.encode()).apply();if(!filterScheduled){filterScheduled=true;ui.postDelayed(rebuildFilter,33);}}
 /** F14: pick a layout, and be told exactly what it is before the saved room is replaced. */
 private void layoutPreset(){
  final String[] items=new String[ScenePresets.layoutCount()];
  for(int i=0;i<items.length;i++)items[i]=ScenePresets.LAYOUT_NAMES[i]+" - "+ScenePresets.LAYOUT_DETAILS[i];
  new AlertDialog.Builder(this).setTitle("Layout preset").setItems(items,(d,which)->{
   new AlertDialog.Builder(this).setTitle("Use "+ScenePresets.LAYOUT_NAMES[which]+"?")
    .setMessage(ScenePresets.LAYOUT_DETAILS[which]+".\n\nThis replaces the room you have now. Your seat is kept. To keep the current room instead, cancel and use Presets \u2192 Save current scene.")
    .setNegativeButton("Cancel",null)
    .setPositiveButton("Use it",(d2,w2)->{
     Scene ns=ScenePresets.buildLayout(which,scene);
     if(ns==null){toast("That layout could not be built");return;}
     scene=ns;changed();syncSliders();renderCard();
     toast(ScenePresets.LAYOUT_NAMES[which]+" - "+scene.routingLabel());
    }).show();
  }).show();
 }
 /** F13: "Width" was one word for two different jobs. The renderer uses it as a level scale in the cinema
  *  layouts and as a spread in DEGREES in the others, so the label now says which one this layout uses.
  *  Words only: the stored value, the range and the maths are untouched. */
 private String spreadLabel(){
  return scene.movie()?"Surround and side level (0-100)":"Ambience spread (0-60\u00b0)";
 }
 private void routing(){String[] options={"Stereo → Front Left & Front Right only","Whole input → Vocal (mono)","Whole input → Center (mono)","Whole input → Front Left (mono)","Whole input → Front Right (mono)","Whole stereo input → Ambience (stereo spread)","Whole input → Sub (low-pass mono)","Stereo → Front Left/Right + Rear Left/Right (derived)","Legacy ALL objects · stereo-derived","5.1-style Movie · stereo-derived","7.1-style Movie · stereo-derived"};new AlertDialog.Builder(this).setTitle("Input routing · no AI stem separation").setSingleChoiceItems(options,scene.mode,(d,w)->{d.dismiss();if(w==Scene.MOVIE_51||w==Scene.MOVIE_71){activateMovie(w);return;}if(scene.movie()){confirmLeaveMovie(w);return;}scene.mode=w;Arrays.fill(scene.solo,false);changed();renderCard();if(w>0&&w<7)toast("Whole input is assigned to the object. This does not isolate vocals or instruments.");}).setNegativeButton("Cancel",null).show();}
 /** Leaving a 5.1/7.1-style layout used to rebuild the room at once, without asking: every speaker
  * position, level, mute/solo, surround control, facing and the Top Center switch were lost, while the
  * far milder "Reset current layout?" did ask first (finding 4.5 in agents/11-findings-verified.md).
  * Now it asks, in the same words and with the same preserved items as reset(). Nothing about the
  * sound changes: the same code runs after "Leave and rebuild" as ran before, and "Cancel" changes nothing. */
 private void confirmLeaveMovie(int w){new AlertDialog.Builder(this).setTitle("Leave the cinema layout?").setMessage("Changing to this routing rebuilds the room: every speaker position, level, mute/solo, the surround controls, facing and the Virtual Top Center switch go back to their defaults. Output trim and enabled/bypass are kept. If you want to keep this room, cancel and save it first from Scene presets.").setPositiveButton("Leave and rebuild",(dd,ww)->{float trim=scene.trim;boolean enabled=scene.enabled;scene=new Scene();scene.trim=trim;scene.enabled=enabled;room.scene=scene;scene.mode=w;Arrays.fill(scene.solo,false);changed();renderCard();if(w>0&&w<7)toast("Whole input is assigned to the object. This does not isolate vocals or instruments.");}).setNegativeButton("Cancel",null).show();}
 private void pick(){if(bank==null){toast("HRTFs are still loading");return;}Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,10);}catch(Exception e){failed("Android file picker unavailable");}}
 @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==4211&&result==RESULT_OK&&data!=null&&data.getData()!=null){saveLayoutTo(data.getData());return;}if(req==CAPTURE_CONSENT){captureConsentResult(result,data);return;}if(req==10&&result==RESULT_OK&&data!=null&&data.getData()!=null){Uri uri=data.getData();try{getContentResolver().takePersistableUriPermission(uri,data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}prefs.edit().putString("lastUri",uri.toString()).apply();open(uri);}}
 private void open(Uri uri){if(bank==null)return;if(StreamService.requested){stopService(new Intent(this,StreamService.class));toast("Background media effect turned off, because you opened local audio. Tap Effect to turn it back on.");}engine.play(false);audio.abandonAudioFocusRequest(focus);if(uri==null)fileName="Stereo demo";else{fileName="Local audio";try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())fileName=c.getString(0);}catch(Exception ignored){}}if(playerTitle!=null)playerTitle.setText(fileName);message="Opening…";engine.open(uri,bank);}
 private void togglePlay(){if(StreamService.requested){stopService(new Intent(this,StreamService.class));toast("Background media effect stopped. Tap Effect to turn it back on.");return;}if(!engine.loaded){toast("Wait for audio to be ready, or choose another file");return;}if(engine.playing){engine.play(false);resumeFocus=false;message="Paused";audio.abandonAudioFocusRequest(focus);}else{if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){toast("Audio focus denied");return;}if(engine.duration>0&&engine.position>=engine.duration-.05)engine.seek(0);engine.play(true);message="Playing · "+engine.format;}}
 @Override public void state(String s){ui.post(()->{if(!destroyed){message=s;if(!foreground)engine.play(false);}});}
 @Override public void failed(String error){ui.post(()->{if(destroyed)return;lastError=error;message="Stopped · see error";engine.play(false);new AlertDialog.Builder(this).setTitle("Playback notice").setMessage(error+"\n\nTry the built-in stereo demo or a local mono/stereo WAV, FLAC, MP3 or AAC file supported by Android. This preview has no FFmpeg or multichannel decoder.").setPositiveButton("OK",null).show();});}
 private void reset(){new AlertDialog.Builder(this).setTitle("Reset current layout?").setMessage("Resets positions, levels, mute/solo and surround controls for this layout. Output trim and enabled/bypass state are preserved.").setPositiveButton("Reset",(d,w)->{float trim=scene.trim;boolean enabled=scene.enabled;scene=scene.movie()?Scene.movie(scene.mode):new Scene();scene.trim=trim;scene.enabled=enabled;room.scene=scene;changed();renderCard();}).setNegativeButton("Cancel",null).show();}
 private void presets(){ArrayList<String> names=new ArrayList<>();names.add("Save current scene…");names.add("Import a scene from text…");names.add("Copy this scene as text");names.add("Save layout to a file  (survives reinstall)");names.add("Share this layout");names.add("What you see vs what you hear");names.add("Load full holographic scene");names.add("Load front stereo listening scene");for(String key:prefs.getAll().keySet())if(key.startsWith("preset/"))names.add(key.substring(7));new AlertDialog.Builder(this).setTitle("Scene presets").setItems(names.toArray(new String[0]),(d,w)->{if(w==2){copySceneText();return;}if(w==3){exportLayout();return;}if(w==4){shareLayout();return;}if(w==5){new AlertDialog.Builder(this).setTitle("What you see vs what you hear").setMessage(pictureTruth()).setPositiveButton("OK",null).show();return;}if(w==6){scene=new Scene();room.scene=scene;changed();renderCard();return;}if(w==7){scene=new Scene();scene.mode=0;scene.x[2]=-1.2f;scene.x[3]=1.2f;scene.z[2]=scene.z[3]=2.1f;scene.y[2]=scene.y[3]=1.3f;room.scene=scene;changed();renderCard();return;}if(w==1){importSceneText();return;}if(w==0){EditText input=new EditText(this);input.setSingleLine();input.setHint("Preset name");new AlertDialog.Builder(this).setTitle("Save scene").setView(input).setPositiveButton("Save",(dd,ww)->{String name=input.getText().toString().trim();if(name.length()<1||name.length()>40){toast("Use a name from 1 to 40 characters");return;}prefs.edit().putString("preset/"+name,scene.encode()).apply();toast("Scene saved");}).setNegativeButton("Cancel",null).show();}else{scene=Scene.decode(prefs.getString("preset/"+names.get(w),null));room.scene=scene;changed();renderCard();}}).setNegativeButton("Close",null).show();}
 private void menu(){String[] items={"Open local audio…","Play built-in demo","Open last selected file","Spatial scene 3D processing…","System-wide media effect…","Input routing","Final volume & safety","Sound controls (new)","Scene presets","Diagnostics","About / measured HRTFs"};new AlertDialog.Builder(this).setTitle("RoomStage").setItems(items,(d,w)->{switch(w){case 0:pick();break;case 1:open(null);break;case 2:String u=prefs.getString("lastUri",null);if(u==null)toast("No previous file");else open(Uri.parse(u));break;case 3:sceneProcessing();break;case 4:streaming();break;case 5:routing();break;case 6:safety();break;case 7:soundControls();break;case 8:presets();break;case 9:diagnostics();break;default:about();}}).show();}
 /** v0.5.4: the 3D processing enable switch moved here (⋮ menu) — same Scene.enabled flag and
  *  same bypass behaviour; every source/level/routing choice is kept while bypassed. */
 private void sceneProcessing(){LinearLayout content=col();content.setPadding(dp(20),dp(10),dp(20),dp(12));
  content.addView(text("Spatial scene · 3D audio processing\nTurns the binaural 3D scene processing on or off for the local demo and the system-wide effect. Off = stereo bypass (BYPASS); master protection/leveler, dialogue clarity and the system-wide effect itself stay active.",13,GRAY));
  master=new FxSwitch(this);master.setText("3D audio processing");master.setTextColor(WHITE);master.setMinHeight(dp(52));master.setChecked(scene.enabled);styleSwitch(master);master.setOnCheckedChangeListener((v,on)->{scene.enabled=on;changed();renderCard();});content.addView(master);
  content.addView(text("Positions, levels, mute/solo and routing are kept while bypassed; turning it back on restores the saved scene. Movie modes, ambience steering, head tracking and every per-source control stay on the Spatial scene card below the 3D view.",12,GRAY));
  new AlertDialog.Builder(this).setTitle("Spatial scene").setView(content).setPositiveButton("Done",null).show();}
 private void safety(){LinearLayout l=col();l.setPadding(dp(20),dp(10),dp(20),dp(10));l.addView(text("Independent FINAL volume: after leveling, before peak protection, in processed and spatial-bypass playback. 0 dB is unity—not the old −6 dB pre-leveler trim. Raising this increases final output above the −18 dBFS reference. Start at low system volume.\n\nKeep protection ON. The linked 0.944 sample ceiling is not true-peak or hearing protection. Boost can hit the limiter, compress peaks and cause pumping. Lower final volume if that happens. Old scene trim is preserved for legacy compatibility but not applied in the modern master path.",14,GRAY));TextView value=text(String.format(Locale.US,"Final volume: %+.1f dB",dynamicsSettings().outputDb),16,WHITE);l.addView(value);SeekBar volume=new FxSeek(this);volume.setContentDescription("Independent final volume before limiter");volume.setMax(48);volume.setProgress(Math.round((dynamicsSettings().outputDb+18)*2));l.addView(volume);volume.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar v){}public void onStopTrackingTouch(SeekBar v){}public void onProgressChanged(SeekBar v,int progress,boolean user){if(user){float db=-18+progress*.5f;value.setText(String.format(Locale.US,"Final volume: %+.1f dB",db));saveVolume(db);}}});new AlertDialog.Builder(this).setTitle("Final volume & safety").setView(l).setPositiveButton("Done",null).show();}
 private void showText(String title,String msg){TextView t=text(msg,13,0xffdbe4f5);t.setTextIsSelectable(true);t.setLineSpacing(dp(2),1f);t.setPadding(dp(20),dp(14),dp(20),dp(16));ScrollView s=new ScrollView(this);s.addView(t);dialog(title,s).show();}
 private AlertDialog.Builder dialog(String title,View content){AlertDialog.Builder b=new AlertDialog.Builder(this);TextView h=text(title,18,WHITE);h.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setCustomTitle(titleView(h));if(content!=null)b.setView(content);return darkButtons(b);}
 private View titleView(TextView h){LinearLayout l=col();l.setPadding(dp(22),dp(18),dp(22),dp(6));l.addView(h);return l;}
 private AlertDialog.Builder darkButtons(AlertDialog.Builder b){b.setPositiveButton("Done",null);return b;}
 private void diagnostics(){String s="RoomStage Cinema 0.5.4 · Android 14/16\n"+android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL+" / Android "+android.os.Build.VERSION.RELEASE+"\nHRTF: SADIE II D1 KU100, 312 grid entries (266 unique directions), 256 taps, 48 kHz\nInterpolation: bilinear measured HRIR\nDSP: Java overlap-save FFT, 256-frame blocks, 8-block filter crossfade\nOutput: Android AudioTrack float stereo / 48 kHz\nInput: "+engine.format+"\nLoaded: "+engine.loaded+" · running: "+engine.running+"\nRouting mode: "+scene.mode+"\nPosition: "+time(engine.position)+"\nLimiter reduction: "+String.format(Locale.US,"%.1f dB",engine.reduction)+"\nLast error: "+lastError+"\n\nBlock time is 5.33 ms; total device latency is NOT measured. No on-device test has been performed by the builder.\n\nScene:\n"+scene.encode()+"\n\nSpatial renderer: "+(room==null?"-":room.rendererInfo());showText("Diagnostics",s+"\n\n"+streamDiagnostics());}
 private void about(){showText("RoomStage Cinema 0.5.4","Android 14 / API 34 and Android 16 / API 36 capture profiles retained. Requires Shizuku via wireless debugging/ADB (shell UID 2000), explicit authorization and foreground notification. No device testing was performed by the builder.\n\n5.1-style Movie and 7.1-style Movie are STEREO-DERIVED virtual layouts, not discrete multichannel decoding, Atmos, vocal isolation or recovered LFE. Start with 5.1-style; try 7.1-style for side/back width. Both use ear-height defaults; optional stereo-derived virtual top, no recovered height channels, added reverb or widening delay or KZ-specific EQ. Surround and side level (0-100) adjusts a fixed matrix, not source separation.\n\nMeasured SADIE II v2-2 D1 KU100 HRTFs, University of York, Apache-2.0. Original 48 kHz / 256-tap bank retained byte-for-byte. One common normalization; generic, not personalized for your ears or KZ EDC Pro. Database: https://zenodo.org/records/12092466 . Full provenance and notices are bundled.\n\nSystem-wide media loopback is experimental and OEM-dependent. Kodi/mpv/VLC and other players must output normal mixed PCM stereo; encoded passthrough, direct/exclusive USB, offload and protected paths may bypass capture. No universal player compatibility is certified. Audio remains in RAM; no Internet/microphone/broad storage permission. App/shell output exclusions, Stop, silence test and watchdog retained.\n\nHeadphone output is stereo at 48 kHz. Independent final volume replaces the modern path pre-leveler trim, starts at 0 dB. Optional Top Center is available in both movie modes; no new sub or bass boost. Ship 2 adds optional pre-render Center-mid dialogue EQ in movie modes only. Default OFF, strength 50%. Centered music/effects are affected too. No reflections or renderer rewrite. Optional Ambience steering (0.14) is a gentle confidence-weighted surround lift, stereo-derived and OFF by default; see AMBIENCE-STEERING-DESIGN.md. Head tracking (0.15) is yaw-only world lock, OFF by default; hold the device upright or strap it on your head and use Recenter; see HEAD-TRACKING-DESIGN.md. This 0.5.4 preview keeps the smoother Opura-informed average leveling while retaining the master auto-preamp/limiter (0.944 sample ceiling) and an adjustable RMS leveler, both initially ON. See Dynamics for controls and limitations. Not true-peak or hearing protection. Keep system volume low: Stop/reconnect can restore louder dry audio. Run the Silence test; if original sound continues, stop. Never run the old RoomStage effect simultaneously.\n\nFirst-party app: Apache-2.0, no warranty. Shizuku: MIT; AndroidX: Apache-2.0. Legacy routing is available under Input routing.");}
 private void focusChanged(int change){if(change==AudioManager.AUDIOFOCUS_GAIN){if(resumeFocus&&foreground)engine.play(true);resumeFocus=false;}else{resumeFocus=change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT&&engine.playing;engine.play(false);}}
 private final BroadcastReceiver noisy=new BroadcastReceiver(){public void onReceive(Context c,Intent i){engine.play(false);resumeFocus=false;message="Paused · headphones disconnected";}};
 @Override protected void onPause(){super.onPause();BypassCompare.active=false;speakerTone.stop();foreground=false;ui.removeCallbacks(tick);engine.play(false);resumeFocus=false;audio.abandonAudioFocusRequest(focus);prefs.edit().putString("scene",scene.encode()).apply();}
 @Override protected void onResume(){super.onResume();foreground=true;ui.removeCallbacks(tick);ui.post(tick);}
 @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);buildUI();}
 @Override protected void onDestroy(){Shizuku.removeRequestPermissionResultListener(shizukuPermission);destroyed=true;BypassCompare.active=false;speakerTone.stop();if(headTracker!=null)headTracker.close();ui.removeCallbacksAndMessages(null);filters.shutdownNow();engine.stop();audio.abandonAudioFocusRequest(focus);try{unregisterReceiver(noisy);}catch(Exception ignored){}super.onDestroy();}

 private void captureHelp(){showText("Movie players · setup & routing test","1. Stop the old RoomStage effect and other virtualizers/equalizers first. Connect the USB-C DAC and KZ earphones; use LOW system volume. No KZ-specific correction is applied.\n\n2. In Kodi/mpv/VLC or another player, use normal Android mixed PCM output. For this stereo capture build, choose a stereo downmix / 2.0 output where your player offers it. Turn encoded audio passthrough OFF. Avoid direct/exclusive USB and audio offload options if present. Names and availability depend on the player version. The movie itself can still have a 5.1 or 7.1 soundtrack; the player makes the stereo downmix first.\n\n3. Start Shizuku via wireless debugging on this device and authorize RoomStage Cinema. Choose 5.1-style Movie or 7.1-style Movie; both are explicitly stereo-derived. Enable system-wide media, then start/resume the player. If needed pause, Reconnect route, then resume at low volume.\n\n4. Return here or use the notification. Check AUDIO RECEIVED and Input: 2 channels. Run the 2-second Silence test. If the original sound continues, STOP: capture meters are not proof of exclusive output. Re-test after switching players or DACs.\n\n5. If there is no audio, the movie cannot be affected. Copy diagnostics. Protected/vendor/direct paths may be unsupported. Do not increase gain to fix missing capture.\n\n6. Switch movie modes while playing; filters crossfade over eight DSP blocks. Total audio/video latency is NOT measured. If lip sync is off, adjust audio synchronization in your player after testing; no fixed offset is promised.\n\n7. Keep the notification available. Stop/reconnect may restore louder dry playback. Headphone disconnect asks exposed media sessions to pause, best-effort only. Android 14/16 API profiles are source-checked, not a device-compatibility guarantee.");}
 private void requestSystemEffect(){
  if(StreamService.requested){toast("Stop the current effect before changing scope");return;}
  Runnable begin=()->{prefs.edit().putString("streamTarget",StreamProtocol.SYSTEM_MEDIA).apply();startStreamingPending();};
  if(prefs.getBoolean("globalMediaConsentV3",false)){begin.run();return;}
  new AlertDialog.Builder(this).setTitle("Enable system-wide media effect?").setMessage("Redirect media playback from other apps through RoomStage's spatial DSP, including private media and ads. No app-by-app selection is required. RoomStage and shell output are excluded to prevent feedback. Audio stays in RAM; nothing is saved or uploaded.\n\nThe effect runs in the background until you turn it off. System-wide Stop restores ordinary unprocessed playback; it does not pause music. Calls, alarms and notifications by their usual usages are not targeted. Protected/vendor audio may not work.\n\nStart at low volume. Run the notification's Silence test: if the original music remains audible, stop. On-device routing is unverified.").setPositiveButton("Enable",(d,w)->{prefs.edit().putBoolean("globalMediaConsentV3",true).apply();begin.run();}).setNegativeButton("Cancel",null).show();
 }
 private void streaming(){
  LinearLayout content=col();content.setPadding(dp(20),dp(12),dp(20),dp(12));
  // v0.5.4: the background-effect switch/status now lives on the main Spatial scene card header;
  // this dialog keeps the enable/stop/reconnect/test/diagnostics controls (no duplicate switch).
  content.addView(text("Android 14 or 16 + Shizuku (wireless debugging/ADB). System-wide media is the default: enable once, then use your music apps normally. You can press Home, turn off the screen where your source allows it, or close this interface; the foreground service keeps processing. No reboot auto-start.\n\nRun the notification's silence test after starting and when testing a new app/output. Stop if the original music remains audible. Turn off competing spatializers. Vendor compatibility and background survival are NOT device-verified. Portrait is locked; Android may override orientation in multi-window mode.",13,GRAY));
  content.addView(text("WITHOUT SHIZUKU · recommended\nCaptures the apps you choose, needs no Developer Options, no wireless debugging and no Shizuku, so payment and banking apps keep working. Needs Android 10 or newer and asks for consent each time you start.\n\nChosen: "+chosenAppLabels()+"\nStatus: "+CaptureService.phase+(CaptureService.verdictText.length()==0?"":"\n"+CaptureService.verdictText),13,WHITE));
  content.addView(button("Capture an app WITHOUT Shizuku",this::startNoShizuku));
  content.addView(button("Choose which apps to capture",this::chooseCaptureApps));
  content.addView(button("Stop the no-Shizuku capture",()->stopService(new Intent(this,CaptureService.class))));
  content.addView(button("What this route can and cannot do",this::noShizukuHelp));
  TextView capInfo=text(captureDiagnostics(),12,WHITE);capInfo.setTextIsSelectable(true);capInfo.setPadding(0,dp(10),0,dp(8));content.addView(capInfo);
  content.addView(button("Copy no-Shizuku diagnostics",()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("RoomStage capture",captureDiagnostics()));toast("Copied");}));
  content.addView(text("WITH SHIZUKU · only for apps that block capture\nKeep this for apps that send silence to a normal capture. It needs Developer Options and wireless debugging, which is what breaks payment apps on many phones.",13,GRAY));
  content.addView(button("Enable system-wide media effect",this::requestSystemEffect));
  content.addView(button("Stop effect / restore normal playback",()->stopService(new Intent(this,StreamService.class))));
  content.addView(button("Reconnect route · low volume",()->{if(StreamService.requested)startService(new Intent(this,StreamService.class).setAction(StreamService.RECONNECT));else toast("Enable the effect first");}));
  content.addView(button("Movie-player setup / silence test",this::captureHelp));
  content.addView(button("2-second silence test",()->{if(StreamService.requested)startService(new Intent(this,StreamService.class).setAction(StreamService.TEST));else toast("Enable the effect first");}));
  content.addView(button("Battery / background settings",()->{try{startActivity(new Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}}));
  content.addView(text("If your OEM stops the service, allow RoomStage and Shizuku background activity in device battery settings. No root, permanent setting changes or exemption request is made automatically. Force-stop, reboot, Shizuku death and some battery restrictions require manual restart. This does not unlock YouTube background playback.",12,GRAY));
  streamInfo=text(streamDiagnostics(),12,WHITE);streamInfo.setTextIsSelectable(true);streamInfo.setPadding(0,dp(14),0,dp(10));content.addView(streamInfo);
  content.addView(button("Copy effect diagnostics",()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("RoomStage effect",streamDiagnostics()));toast("Copied");}));
  content.addView(button("Open Shizuku",()->{Intent i=getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");if(i!=null)startActivity(i);else toast("Open the Shizuku app manually");}));
  content.addView(text("Optional restricted-app mode\nUse only if you prefer to limit processing to one listed app. Stop the active effect before changing scope. Its Stop action attempts to pause that selected app.",14,GRAY));int count=0;
  for(String pkg:StreamProtocol.PACKAGES){try{getPackageManager().getApplicationInfo(pkg,0);count++;final String source=pkg;content.addView(button("Only: "+StreamProtocol.label(pkg)+(pkg.endsWith(".debug")?" (debug)":pkg.endsWith(".fast")?" (fast)":pkg.endsWith(".profileable")?" (profileable)":""),()->{if(StreamService.requested){toast("Stop the current effect before changing scope");return;}prefs.edit().putString("streamTarget",source).apply();startStreamingPending();}));}catch(PackageManager.NameNotFoundException ignored){}}
  if(count==0)content.addView(text("No restricted-mode app detected. System-wide media does not need a matching package ID.",13,WHITE));
  ScrollView scroll=new ScrollView(this);scroll.addView(content);AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Cinema effect · Android 14 / 16").setView(scroll).setPositiveButton("Done",null).create();dialog.setOnDismissListener(d->streamInfo=null);dialog.show();
 }
 private void startStreamingPending(){
  // v0.5.5 build 2, item 2.4: two fast taps on Effect both got through, because the guard below tests
  // StreamService.requested and that flag is only set once the service is actually up - so the second tap
  // called startForegroundService again and capture was restarted. The other agent's list was right. A
  // short pending window closes it. It is a TIMESTAMP, not a boolean, so it cannot get stuck: it expires
  // by itself after 4 s and is also cleared as soon as the effect reports in (see tick).
  if(effectStartPending!=0&&android.os.SystemClock.elapsedRealtime()-effectStartPending<4000){toast("The background effect is already starting - one moment.");return;}
  if(StreamService.stopping){toast("Releasing previous audio route; retry in a moment");return;}if(StreamService.requested)return;if(!PlatformSupport.backgroundEnabled(Build.VERSION.SDK_INT)){toast(PlatformSupport.requirement()+"; current API "+Build.VERSION.SDK_INT);return;}if(bank==null){toast("Wait for HRTFs to load");return;}
  try{if(!Shizuku.pingBinder()){toast("Shizuku is not connected yet. Start it via wireless debugging, return here and retry.");return;}if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED){Shizuku.requestPermission(211);return;}if(Shizuku.getUid()!=2000){toast("Use Shizuku's wireless debugging/ADB mode, not root mode");return;}}catch(Throwable t){toast("Shizuku: "+t.getMessage());return;}
  if(checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){notificationHelp("The background effect needs the NOTIFICATIONS permission to show its persistent notification, which Android requires for this kind of service."+"\n"+"This is the Notifications permission. If you already granted Notification access under Special app access, that is a different setting and does not count.");return;}
  engine.stop();resumeFocus=false;audio.abandonAudioFocusRequest(focus);changed();prefs.edit().putString("streamLastError","").apply();String target=prefs.getString("streamTarget",StreamProtocol.SYSTEM_MEDIA);
  effectStartPending=android.os.SystemClock.elapsedRealtime();
  try{startForegroundService(new Intent(this,StreamService.class).setAction(StreamService.START).putExtra("target",target));}catch(Throwable t){effectStartPending=0;toast("Could not start background effect: "+t.getMessage());}
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==NOTIFICATION_PERMISSION){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)startStreamingPending();else toast("Allow notifications so the persistent background-effect Stop control is available, then retry.");}}
 // ---------------- N4/N5 of agents/PLAN-NO-SHIZUKU.md: the route that needs no Shizuku ----------------
 private String chosenAppLabels(){
  java.util.List<String> names=chosenPackages();
  if(names.isEmpty())return "every app the system offers for media playback";
  StringBuilder b=new StringBuilder();
  for(int i=0;i<names.size();i++){if(i>0)b.append(", ");b.append(names.get(i));}
  return b.toString();
 }
 private java.util.List<String> chosenPackages(){
  java.util.List<String> out=new java.util.ArrayList<String>();
  String raw=prefs.getString("captureApps","");
  if(raw==null||raw.length()==0)return out;
  for(String pkg:raw.split(","))if(pkg.trim().length()>0)out.add(pkg.trim());
  return out;
 }
 /** The owner granted Notification access and was still asked for notifications. Those are two different
  *  Android settings, and the app used to just ask again with no explanation. Now it says which one is needed
  *  and offers to open the exact page, so the user can actually end the loop. */
 private void notificationHelp(String why){
  new AlertDialog.Builder(this).setTitle("Allow notifications for RoomStage?")
   .setMessage(why)
   .setPositiveButton("Ask now",(d,w)->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFICATION_PERMISSION))
   .setNeutralButton("Open notification settings",(d,w)->openNotificationSettings())
   .setNegativeButton("Not now",null).show();
 }
 private void openNotificationSettings(){
  try{
   Intent i=new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
   i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());startActivity(i);
  }catch(Throwable t){
   try{Intent i=new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName()));startActivity(i);}
   catch(Throwable t2){toast("Open Settings - Apps - RoomStage Cinema - Notifications, and allow them");}
  }
 }
 private void noShizukuHelp(){
  showText("Capturing without Shizuku",
   "This route uses Android's own capture: the same one your phone's screen recorder uses. It needs no Shizuku, no wireless debugging and no Developer Options, so banking and payment apps are not disturbed.\n\n"
   + "WHAT IT NEEDS\nAndroid 10 or newer. A consent prompt every time you start. A permanent notification while it runs. The Microphone permission, which Android requires for capturing other apps' audio - RoomStage never opens the microphone.\n\n"
   + "WHAT IT CAN CAPTURE\nApps that allow it. You tested your own apps with the built-in screen recorder and heard sound from all of them.\n\n"
   + "WHAT IT CANNOT\nAn app that blocks audio capture. DRM-protected films and series. Voice and video calls - Android never allows those. Android ends the session when you lock the screen on Android 15 and newer; just start it again.\n\n"
   + "If an app gives you pure silence, RoomStage will say so instead of pretending. Use the Shizuku route for that one app.");
 }
 private void chooseCaptureApps(){
  final java.util.List<String> pkgs=new java.util.ArrayList<String>();
  final java.util.List<String> labels=new java.util.ArrayList<String>();
  try{
   Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
   java.util.List<android.content.pm.ResolveInfo> apps=getPackageManager().queryIntentActivities(home,0);
  for(android.content.pm.ResolveInfo ri:apps){
    String pkg=ri.activityInfo==null?null:ri.activityInfo.packageName;
    if(pkg==null||pkg.equals(getPackageName()))continue;
    pkgs.add(pkg);labels.add(String.valueOf(ri.loadLabel(getPackageManager())));
   }
  }catch(Throwable t){toast("Could not list apps: "+t);return;}
  if(pkgs.isEmpty()){toast("No apps found to choose from");return;}
  final java.util.List<String> chosen=chosenPackages();
  boolean[] checked=new boolean[pkgs.size()];
  for(int i=0;i<pkgs.size();i++)checked[i]=chosen.contains(pkgs.get(i));
  new AlertDialog.Builder(this).setTitle("Which apps should be captured?")
   .setMultiChoiceItems(labels.toArray(new String[0]),checked,(d,which,on)->{if(on){if(!chosen.contains(pkgs.get(which)))chosen.add(pkgs.get(which));}else chosen.remove(pkgs.get(which));})
   .setPositiveButton("Save",(d,w)->{StringBuilder b=new StringBuilder();for(int i=0;i<chosen.size();i++){if(i>0)b.append(",");b.append(chosen.get(i));}prefs.edit().putString("captureApps",b.toString()).apply();toast(chosen.isEmpty()?"Capturing every media app":"Capturing "+chosenAppLabels());})
   .setNegativeButton("Cancel",null)
   .setNeutralButton("Clear choice",(d,w)->{prefs.edit().putString("captureApps","").apply();toast("Capturing every media app");})
   .show();
 }
 private void startNoShizuku(){
  if(!PlaybackCaptureStream.supported(Build.VERSION.SDK_INT)){toast(CaptureRoute.unavailableReason(Build.VERSION.SDK_INT));return;}
  if(StreamService.requested){toast("Stop the Shizuku effect first - only one capture can run at a time");return;}
  if(CaptureService.requested){toast("Already capturing. Stop it first.");return;}
  if(bank==null){toast("HRTFs are still loading");return;}
  // FIXED 2026-12-25 from the owner's report ("notification access is given, still asking for it"): this route
  // starts a foreground service, so on Android 13+ it must hold the NOTIFICATIONS permission. It never asked for
  // it, so the capture notification could not be shown even when everything else was right.
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
   notificationHelp("RoomStage needs the NOTIFICATIONS permission to show its capture notification, which Android requires while capturing."+"\n"+"This is the Notifications permission under App info - Notifications. It is NOT the same as Notification access under Special app access - granting that one does not grant this.");return;
  }
  if(Build.VERSION.SDK_INT>=23&&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
   toast("Android needs the Microphone permission to capture other apps' audio. RoomStage never records the room.");
   requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},MIC_PERMISSION);return;
  }
  askCaptureConsent();
 }
 private void askCaptureConsent(){
  try{
   android.media.projection.MediaProjectionManager mpm=(android.media.projection.MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
   if(mpm==null){toast("This device has no screen-capture service");return;}
   // FIXED 2026-12-25 from the owner's screenshot: their phone offered "Share one app", and if that is chosen
   // Android restricts the whole projection to a single app, so the OTHER apps whose audio we came for cannot be
   // captured at all. Android 14 made that the default and documented the way to opt out: createConfigForDefaultDisplay().
   // We must capture other apps' audio, so the entire display is required.
   // Reached by reflection on purpose. MediaProjectionConfig arrived in Android 14, but the android.jar stub this
   // repository compiles against locally does not declare createConfigForDefaultDisplay(), so a direct call could
   // not be compiled here and would have been pushed unproven. Reflection compiles everywhere, works on a real
   // Android 14+ device, and falls back to the plain request anywhere it is missing.
   // 5.1 of agents/PLAN-BUILDS.md Build 5. Until now the 3.11 "choice of any media app" switch was labelled,
   // stored and shown in the UI but NEVER reached this request - it always asked for the whole display, so the
   // control did nothing at all. That was a defect in shipped work and it is fixed here.
   // OFF (the shipped default): behave EXACTLY as Build 4 fixed it - the whole display, because a single-app
   // projection cannot capture the OTHER apps whose audio we came for.
   // ON and supported: ask the system for its own per-app picker instead. Still EXPERIMENTAL and OEM-dependent,
   // as the label says, and it cannot defeat an app that opts out of audio capture - nothing can.
   if(Build.VERSION.SDK_INT>=34){
    try{
     String configMethod=(appChoice!=null)?appChoice.consentConfigMethod():"createConfigForDefaultDisplay";
     Object cfg=mpm.getClass().getMethod(configMethod).invoke(mpm);
     if(appChoice!=null&&appChoice.usesPerAppChoice())toast("Experimental: your phone will offer an app picker. Apps that block audio capture still cannot be captured.");
     java.lang.reflect.Method m=mpm.getClass().getMethod("createScreenCaptureIntent",Class.forName("android.media.projection.MediaProjectionConfig"));
     Object intent=m.invoke(mpm,cfg);
     if(intent instanceof Intent){startActivityForResult((Intent)intent,CAPTURE_CONSENT);return;}
    }catch(Throwable ignored){}
   }
   startActivityForResult(mpm.createScreenCaptureIntent(),CAPTURE_CONSENT);
  }catch(Throwable t){toast("Could not ask for capture consent: "+t);}
 }
 private void captureConsentResult(int result,Intent data){
  if(result!=RESULT_OK||data==null){toast("Capture not started - the consent prompt was declined");return;}
  java.util.List<String> pkgs=chosenPackages();
  java.util.List<String> realPkgs=new java.util.ArrayList<String>();
  java.util.List<Integer> uids=new java.util.ArrayList<Integer>();
  for(String pkg:pkgs){
   try{android.content.pm.ApplicationInfo ai=getPackageManager().getApplicationInfo(pkg,0);
    if(ai.uid==android.os.Process.myUid())continue;
    realPkgs.add(pkg);uids.add(Integer.valueOf(ai.uid));
   }catch(Throwable ignored){}
  }
  if(pkgs.isEmpty()){CaptureService.chosenPackages=null;CaptureService.chosenUids=null;}
  else if(realPkgs.isEmpty()){toast("None of the chosen apps is installed. Choose the apps again.");return;}
  else{
   CaptureService.chosenPackages=realPkgs.toArray(new String[0]);
   int[] u=new int[uids.size()];for(int i=0;i<u.length;i++)u[i]=uids.get(i).intValue();
   CaptureService.chosenUids=u;
  }
  Intent svc=new Intent(this,CaptureService.class);
  svc.setAction(CaptureService.ACTION_START);
  svc.putExtra(CaptureService.EXTRA_RESULT_CODE,result);
  svc.putExtra(CaptureService.EXTRA_RESULT_DATA,data);
  try{
   if(Build.VERSION.SDK_INT>=26)startForegroundService(svc);else startService(svc);
   toast("Capture starting. Allow the notification, then play something in the chosen app.");
  }catch(Throwable t){toast("Could not start the capture: "+t);}
 }
 /** The owner tested the no-Shizuku route and the only diagnostics on screen described the SHIZUKU route, so it
  *  said "Session requested: false" while they were in fact capturing. These are the numbers for the route in use. */
 /** The owner tested the no-Shizuku route and the only diagnostics on screen described the SHIZUKU route, so it
  *  said "Session requested: false" while they were in fact capturing. These are the numbers for the route in use. */
 private String captureDiagnostics(){
  String nl="\n";
  StringBuilder d=new StringBuilder("NO-SHIZUKU CAPTURE"+nl);
  d.append("Supported on this Android: ").append(PlaybackCaptureStream.supported(Build.VERSION.SDK_INT)?"yes":"no - needs Android 10+").append(nl);
  d.append("Notifications permission: ").append(Build.VERSION.SDK_INT<33?"not needed below Android 13":(checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED?"granted":"NOT GRANTED - the capture notification cannot be shown")).append(nl);
  d.append("Microphone permission: ").append(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED?"granted (Android requires it; the microphone is never opened)":"NOT GRANTED").append(nl);
  java.util.List<String> chosen=chosenPackages();
  d.append("Chosen apps: ").append(chosen.isEmpty()?"every media app":chosenAppLabels()).append(nl);
  d.append("State: ").append(CaptureService.requested?"RUNNING":"stopped").append(" - ").append(CaptureService.phase).append(nl);
  d.append("Verdict: ").append(SilenceVerdict.name(CaptureService.verdict)).append(nl);
  if(CaptureService.verdictText.length()>0)d.append(CaptureService.verdictText).append(nl);
  PlaybackCaptureStream live=CaptureService.live;
  if(live!=null){d.append("Input / output: ").append(live.inputDb).append(" / ").append(live.outputDb).append(" dBFS, limiter ").append(live.reduction).append(" dB").append(nl);}
  else d.append("No live capture stream."+nl);
  if(CaptureService.lastError.length()>0)d.append("Last error: ").append(CaptureService.lastError).append(nl);
  return d.toString();
 }
 private String streamDiagnostics(){
  Bundle b=StreamService.latest;String sh;try{sh=Shizuku.pingBinder()?(Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED?"connected / authorized":"connected / permission needed"):"not connected";}catch(Throwable t){sh="unavailable: "+t.getClass().getSimpleName();}
  String err=b.getString("error","");if(err.isEmpty())err=prefs.getString("streamLastError","");
  return "RoomStage Cinema 0.5.4 · preview"
   +"\nDevice: "+Build.MANUFACTURER+" "+Build.MODEL+" · Android "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT
   +"\nAPI profile: "+PlatformSupport.reference(Build.VERSION.SDK_INT)
   +"\nHelper API check: "+b.getString("apiCheck","not run")+"\nShizuku: "+sh
   +"\nSession requested: "+StreamService.requested+" · helper active: "+b.getBoolean("active")
   +"\nState: "+b.getString("phase","not started")
   +"\nScope: "+b.getString("target",prefs.getString("streamTarget","not selected"))
   +"\nMovie mode requested: "+scene.routingLabel()
   +"\nCapture: "+b.getInt("captureChannels",0)+" channels / "+b.getInt("captureRate",0)+" Hz (0 = not open)"
   +"\nStereo-derived only; does NOT indicate movie soundtrack channel count"
   +"\nPrepared / settled mode IDs: "+b.getInt("preparedMode",-1)+" / "+b.getInt("settledMode",-1)+" (9 = 5.1-style, 10 = 7.1-style)"
   +"\nScene sent / prepared / DSP: "+b.getLong("sceneRequested",0)+" / "+b.getLong("scenePrepared",0)+" / "+b.getLong("sceneDsp",0)
   +"\nInput / output RMS: "+Math.round(b.getFloat("inputDb",-120))+" / "+Math.round(b.getFloat("targetOutputDb",-120))+" dBFS"
   +"\nHas signal: "+b.getBoolean("hasSignal")+" · nonzero samples: "+b.getLong("nonZeroSamples",0)+" · recorder silenced: "+b.getBoolean("clientSilenced")
   +"\nInput device: "+b.getString("inputDevice","not routed")+"\nOutput device: "+b.getString("outputDevice","not routed")
   +"\nPlaying apps: "+b.getString("playingApps","not queried")+"\nPlayback tracks: "+b.getString("playback","not queried")
   +"\nTarget UID: "+b.getInt("targetUid",-1)+" · helper UID: "+b.getInt("helperUid",-1)
   +"\nExcluded app / helper UIDs: "+b.getInt("excludedClientUid",android.os.Process.myUid())+" / "+b.getInt("excludedHelperUid",2000)
   +"\nInterface: portrait lock · no sensor rotation"
   +"\nRoute flags: "+b.getInt("routeFlags",0)+" (2 = exclusive loopback; 3/copy is NOT used)"
   +"\nFrames: "+b.getLong("frames",0)+" · output underruns: "+b.getInt("underruns",0)
   +"\n"+prepareCost()+"\nDialogue requested / processed: "+b.getLong("dialogueRequested",0)+" / "+b.getLong("dialogueApplied",0)+" · "+dialogueStatus()+"\nDynamics requested / applied: "+b.getLong("dynamicsRequested",0)+" / "+b.getLong("dynamicsApplied",0)+"\n"+dynamicsStatus()+"\nAmbience requested / applied: "+b.getLong("ambienceRequested",0)+" / "+b.getLong("ambienceApplied",0)+" · g "+String.format(Locale.US,"%.2f",b.getFloat("steerGain",1))+"x · "+(AmbienceSteerer.Settings.decode(b.getString("ambienceSettings",null)).enabled?"ON":"OFF")+(b.getBoolean("ambienceEligible",false)?" · active in movie modes":" · inactive outside movie modes")+"\nHead tracking: "+(b.getBoolean("headEnabled",false)?"ON":"OFF")+" · yaw "+String.format(Locale.US,"%.1f",b.getFloat("headYaw",0))+"° · prepared "+String.format(Locale.US,"%.1f",b.getFloat("headPreparedYaw",0))+"° · updates "+b.getLong("headUpdates",0)+" · sensor "+HeadTracker.sensorName()+"\nDetector: "+b.getFloat("detectorDb",-120)+" dBFS RMS\nLimiter: "+String.format(Locale.US,"%.1f",b.getFloat("limiterDb",0))+" dB reduction"
   +"\nError: "+(err.isEmpty()?"none reported":err)
   +"\n\nPolicy registration and meters do not prove exclusive physical output. Confirm with the silence test. Device playback, total latency and sound quality were NOT tested by the builder.";
 }

 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 private void styleDialog(AlertDialog d){if(d==null)return;try{android.view.Window w=d.getWindow();if(w!=null){w.setBackgroundDrawable(rounded(0xff0e1524,26));}d.setOnShowListener(x->{if(d.getButton(AlertDialog.BUTTON_POSITIVE)!=null)d.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(CYAN);if(d.getButton(AlertDialog.BUTTON_NEGATIVE)!=null)d.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(GRAY);});}catch(Exception ignored){}}
}
