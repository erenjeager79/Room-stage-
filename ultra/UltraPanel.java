// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;

import java.io.InputStream;
import java.util.Locale;

/**
 * RoomStage Ultra optional control panel.
 *
 * Supplements the existing 3D speaker editor.
 */
public final class UltraPanel {

    private static final int BG =
            Color.rgb(8, 13, 25);

    private static final int CARD =
            Color.rgb(19, 29, 48);

    private static final int CYAN =
            Color.rgb(68, 220, 255);

    private static final int GREEN =
            Color.rgb(95, 235, 180);

    private static final int FG =
            Color.rgb(232, 241, 255);

    private static final int DIM =
            Color.rgb(158, 178, 208);

    private static final String KEY =
            "ultra060";

    private final Activity activity;

    private final SharedPreferences prefs;

    private LinearLayout body;

    private boolean spatial;
    private boolean dialogue;
    private boolean eq;
    private boolean room;

    private float spatialStrength;
    private float dialogueStrength;
    private float roomAmount;

    private final float[] bands =
            new float[5];

    private UltraPanel(Activity activity) {

        this.activity = activity;

        prefs = activity.getSharedPreferences(
                "roomstage",
                Context.MODE_PRIVATE);

        load();
    }

    private void load() {

        UltraDSP.Options s =
                UltraDSP.Options.decode(
                        prefs.getString(KEY, null));

        spatial = s.spatial;
        dialogue = s.dialogue;
        eq = s.eq;
        room = s.room;

        spatialStrength = s.spatialStrength;
        dialogueStrength = s.dialogueStrength;
        roomAmount = s.roomAmount;

        System.arraycopy(
                s.bands,0,bands,0,5);

        UltraDSP.options = s;
    }

    private void save() {

        UltraDSP.Options s =
                new UltraDSP.Options(
                        spatial,
                        dialogue,
                        eq,
                        room,
                        spatialStrength,
                        dialogueStrength,
                        roomAmount,
                        bands);

        UltraDSP.options = s;

        prefs.edit()
                .putString(KEY,s.encode())
                .apply();
    }

    private int dp(int x) {

        return Math.round(
                x * activity.getResources()
                .getDisplayMetrics().density);
    }

    private static GradientDrawable background(
            int fill,
            int border) {

        GradientDrawable d =
                new GradientDrawable();

        d.setColor(fill);

        d.setCornerRadius(24f);

        d.setStroke(2,border);

        return d;
    }

    public static void install(Activity activity) {

        final UltraPanel panel =
                new UltraPanel(activity);

        activity.getWindow()
                .getDecorView()
                .post(() -> {

            if (activity.isFinishing() ||
                activity.isDestroyed())
                return;

            Button button =
                    new Button(activity);

            button.setText("ULTRA");

            button.setTextSize(11);

            button.setTextColor(CYAN);

            button.setAllCaps(false);

            button.setTypeface(
                    Typeface.DEFAULT_BOLD);

            button.setMinWidth(0);
            button.setMinimumWidth(0);

            button.setMinHeight(0);
            button.setMinimumHeight(0);

            button.setPadding(
                    panel.dp(8),
                    0,
                    panel.dp(8),
                    0);

            button.setBackground(
                    background(
                            Color.rgb(10,29,45),
                            CYAN));

            button.setContentDescription(
                    "RoomStage Ultra settings");

            button.setOnClickListener(
                    v -> panel.show());

            FrameLayout.LayoutParams lp =
                    new FrameLayout.LayoutParams(
                            panel.dp(76),
                            panel.dp(38),
                            Gravity.END | Gravity.TOP);

            lp.topMargin = panel.dp(54);
            lp.rightMargin = panel.dp(10);

            button.setElevation(panel.dp(8));

            activity.addContentView(button,lp);

            button.setOnTouchListener(
                    new View.OnTouchListener() {

                float downX;
                float downY;
                float startX;
                float startY;

                boolean dragging;

                @Override
                public boolean onTouch(
                        View v,MotionEvent e) {

                    switch(e.getActionMasked()) {

                        case MotionEvent.ACTION_DOWN:

                            downX=e.getRawX();
                            downY=e.getRawY();

                            startX=v.getX();
                            startY=v.getY();

                            dragging=false;

                            return true;

                        case MotionEvent.ACTION_MOVE:

                            float dx=e.getRawX()-downX;
                            float dy=e.getRawY()-downY;

                            if(Math.hypot(dx,dy)
                                    >panel.dp(8))
                                dragging=true;

                            if(dragging) {

                                View parent =
                                        (View)v.getParent();

                                float maxX=Math.max(
                                        0,
                                        parent.getWidth()
                                        -v.getWidth());

                                float maxY=Math.max(
                                        0,
                                        parent.getHeight()
                                        -v.getHeight());

                                v.setX(Math.max(
                                        0,
                                        Math.min(
                                                maxX,
                                                startX+dx)));

                                v.setY(Math.max(
                                        0,
                                        Math.min(
                                                maxY,
                                                startY+dy)));
                            }

                            return true;

                        case MotionEvent.ACTION_UP:

                            if(!dragging)
                                v.performClick();

                            return true;

                        case MotionEvent.ACTION_CANCEL:
                            return true;
                    }

                    return false;
                }
            });
        });
    }

    private TextView text(
            String value,
            int size,
            int color) {

        TextView t =
                new TextView(activity);

        t.setText(value);

        t.setTextSize(size);

        t.setTextColor(color);

        t.setPadding(
                dp(10),dp(7),dp(10),dp(7));

        body.addView(t);

        return t;
    }

    private void heading(String value) {

        TextView title =
                text(value,17,CYAN);

        title.setTypeface(
                Typeface.DEFAULT_BOLD);

        title.setPadding(
                dp(10),dp(20),dp(10),dp(7));
    }

    private interface Toggle {

        void changed(boolean value);
    }

    private interface Slider {

        void changed(float value);
    }

    private void toggle(
            String label,
            boolean initial,
            Toggle change) {

        Switch sw =
                new Switch(activity);

        sw.setText(label);

        sw.setTextSize(15);

        sw.setTextColor(FG);

        sw.setChecked(initial);

        sw.setPadding(
                dp(12),dp(12),
                dp(12),dp(12));

        sw.setBackground(
                background(CARD,
                        Color.rgb(35,53,78)));

        sw.setOnCheckedChangeListener(
                (button,value) -> {

                    change.changed(value);

                    save();
                });

        body.addView(sw);
    }

    private void slider(
            String label,
            float initial,
            float min,
            float max,
            boolean decibels,
            Slider change) {

        TextView description =
                text("",13,DIM);

        SeekBar bar =
                new SeekBar(activity);

        int steps = decibels ? 120 : 100;

        bar.setMax(steps);

        int position =
                Math.round(
                        (initial-min)
                        /(max-min)*steps);

        bar.setProgress(
                Math.max(
                        0,
                        Math.min(steps,position)));

        description.setText(
                format(
                        label,
                        initial,
                        decibels));

        bar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(
                    SeekBar seek,
                    int progress,
                    boolean user) {

                if(!user)
                    return;

                float value =
                        min+(max-min)
                        *progress/(float)steps;

                description.setText(
                        format(
                                label,
                                value,
                                decibels));

                change.changed(value);

                save();
            }

            @Override
            public void onStartTrackingTouch(
                    SeekBar seek) {
            }

            @Override
            public void onStopTrackingTouch(
                    SeekBar seek) {
            }
        });

        body.addView(bar);
    }

    private static String format(
            String label,
            float value,
            boolean db) {

        if(db)

            return String.format(
                    Locale.US,
                    "%s     %+.1f dB",
                    label,
                    value);

        return String.format(
                Locale.US,
                "%s     %.0f%%",
                label,
                value*100f);
    }

    private Button action(
            String label,
            int color) {

        Button b =
                new Button(activity);

        b.setText(label);

        b.setTextColor(color);

        b.setAllCaps(false);

        b.setBackground(
                background(CARD,color));

        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(49));

        lp.setMargins(
                dp(4),dp(12),
                dp(4),dp(4));

        body.addView(b,lp);

        return b;
    }

    private void show() {

        load();

        ScrollView scroll =
                new ScrollView(activity);

        scroll.setBackgroundColor(BG);

        body =
                new LinearLayout(activity);

        body.setOrientation(
                LinearLayout.VERTICAL);

        body.setPadding(
                dp(12),dp(12),
                dp(12),dp(24));

        scroll.addView(body);

        TextView title =
                text(
                        "ROOMSTAGE  /  ULTRA",
                        22,CYAN);

        title.setTypeface(
                Typeface.DEFAULT_BOLD);

        text(
                "0.6.0 RC  •  EXPERIMENTAL",
                12,GREEN);

        text(
                "Stereo-derived binaural surround",
                13,DIM);

        RoomPreview preview =
                new RoomPreview(activity);

        body.addView(
                preview,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(225)));

        text(
                "Drag to rotate the acoustic room preview. "
                +"Use the original room editor to move "
                +"actual virtual speakers.",
                12,DIM);

        heading("P4  /  Spatial Intelligence");

        toggle(
                "Frequency-aware surround",
                spatial,
                value -> spatial=value);

        slider(
                "Spatial strength",
                spatialStrength,
                0f,1f,false,
                value -> spatialStrength=value);

        text(
                "Analyzes low, middle and high frequency "
                +"energy. Requires original ambience "
                +"steering to be enabled.",
                12,DIM);

        heading("P5  /  Dialogue Dynamics");

        toggle(
                "Dialogue-aware leveling",
                dialogue,
                value -> dialogue=value);

        slider(
                "Dialogue priority",
                dialogueStrength,
                0f,1f,false,
                value -> dialogueStrength=value);

        text(
                "Reduces some non-centered material "
                +"by up to 2 dB. Centered music can "
                +"also trigger this detector.",
                12,DIM);

        heading("P6  /  HRTF Diagnostics");

        final TextView diagnostic =
                text(
                        "SADIE II D1 KU100\n"
                        +"48 kHz • 256 taps\n"
                        +"Measured-response diagnostic ready.",
                        13,GREEN);

        Button audit =
                action(
                        "Run HRTF directional audit",
                        CYAN);

        audit.setOnClickListener(
                v -> {

                    audit.setEnabled(false);

                    diagnostic.setText(
                            "Analyzing HRTF responses…");

                    new Thread(
                            () -> {

                        String result;

                        try {

                            result = runAudit();

                        } catch(Throwable e) {

                            result =
                                    "Diagnostic error: "
                                    +e.getClass()
                                    .getSimpleName()
                                    +"  "
                                    +e.getMessage();
                        }

                        final String answer=result;

                        activity.runOnUiThread(
                                () -> {

                            if(activity.isDestroyed())
                                return;

                            diagnostic.setText(answer);

                            audit.setEnabled(true);
                        });

                    },"Ultra HRTF audit").start();
                });

        heading("P7  /  Headphone Parametric EQ");

        toggle(
                "Enable headphone EQ",
                eq,
                value -> eq=value);

        String[] names = {

            "90 Hz  •  Bass",
            "280 Hz  •  Warmth",
            "1.1 kHz  •  Midrange",
            "3.2 kHz  •  Presence",
            "8.5 kHz  •  Treble"
        };

        for(int i=0;i<5;i++) {

            final int index=i;

            slider(
                    names[i],
                    bands[i],
                    -6f,6f,true,
                    value -> bands[index]=value);
        }

        text(
                "Manual headphone correction. "
                +"Start flat. Positive EQ adjustments "
                +"reserve digital headroom. "
                +"No unverified earphone profile is applied.",
                12,DIM);

        heading("P8  /  Acoustic Room");

        toggle(
                "Geometric early reflections",
                room,
                value -> room=value);

        slider(
                "Reflection amount",
                roomAmount,
                0f,1f,false,
                value -> roomAmount=value);

        text(
                "Virtual room: 5.2 × 6.4 × 2.7 m.\n"
                +"First-order stereo reflection model. "
                +"No feedback reverb.",
                12,DIM);

        heading("P9  /  System Information");

        text(
                "48,000 Hz stereo processing\n"
                +"256-frame DSP blocks\n"
                +"2 ms P2 limiter lookahead\n"
                +"P3 spatial synchronization\n"
                +"No cloud audio processing",
                13,GREEN);

        text(
                "Experimental processing. "
                +"Not discrete Atmos decoding, "
                +"vocal isolation or hearing protection.\n"
                +"Keep listening volume low while testing.",
                12,DIM);

        Button reset =
                action(
                        "Reset Ultra processing",
                        Color.rgb(255,170,110));

        AlertDialog dialog =
                new AlertDialog.Builder(activity)
                        .setView(scroll)
                        .setPositiveButton(
                                "Done",null)
                        .create();

        reset.setOnClickListener(
                v -> {

                    UltraDSP.Options defaults =
                            UltraDSP.Options.defaults();

                    UltraDSP.options=defaults;

                    prefs.edit()
                            .putString(
                                    KEY,
                                    defaults.encode())
                            .apply();

                    dialog.dismiss();

                    show();
                });

        dialog.show();
    }

    private String runAudit()
            throws Exception {

        Binaural.Dataset dataset;

        try(InputStream in=
                    activity.getAssets().open(
                            "sadie-d1-grid.bin")) {

            dataset =
                    new Binaural.Dataset(in);
        }

        float[] l=new float[256];
        float[] r=new float[256];

        float[] previousL=new float[256];
        float[] previousR=new float[256];

        double maxStep=0;
        double minEnergy=Double.MAX_VALUE;

        int worstAngle=0;

        int count=0;

        StringBuilder report=
                new StringBuilder();

        for(int angle=-180;
            angle<=180;
            angle+=2) {

            java.util.Arrays.fill(l,0f);
            java.util.Arrays.fill(r,0f);

            dataset.interpolate(
                    (float)angle,
                    0f,
                    l,r);

            double left=0;
            double right=0;

            double difference=0;

            for(int i=0;i<256;i++) {

                if(!Float.isFinite(l[i]) ||
                   !Float.isFinite(r[i]))

                    throw new IllegalStateException(
                            "Non-finite HRTF");

                left+=(double)l[i]*l[i];

                right+=(double)r[i]*r[i];

                double dl=l[i]-previousL[i];
                double dr=r[i]-previousR[i];

                difference+=dl*dl+dr*dr;
            }

            double energy=left+right;

            if(energy<1e-14)

                throw new IllegalStateException(
                        "Empty response at "+angle);

            minEnergy=Math.min(
                    minEnergy,energy);

            if(count>0) {

                double step=Math.sqrt(
                        difference/energy);

                if(step>maxStep) {

                    maxStep=step;

                    worstAngle=angle;
                }
            }

            if(angle==-90 ||
               angle==0 ||
               angle==90) {

                double ild=10*Math.log10(
                        (left+1e-15)/
                        (right+1e-15));

                report.append(
                        String.format(
                                Locale.US,
                                "%+d° ILD: %+.2f dB\n",
                                angle,ild));
            }

            System.arraycopy(
                    l,0,previousL,0,256);

            System.arraycopy(
                    r,0,previousR,0,256);

            count++;
        }

        return String.format(
                Locale.US,
                "Directional samples: %d\n"
                +"Finite and nonempty: PASS\n"
                +"Largest normalized 2° change: %.4f\n"
                +"Location: %d°\n"
                +"Minimum energy: %.7f\n\n%s\n"
                +"Diagnostic only — localization accuracy "
                +"requires listening tests.",
                count,maxStep,worstAngle,
                minEnergy,report.toString());
    }

    private static final class RoomPreview
            extends View {

        private final Paint paint =
                new Paint(Paint.ANTI_ALIAS_FLAG);

        private final float[] x =
                new float[8];

        private final float[] y =
                new float[8];

        private static final float[][] POINTS = {

            {-2.6f,0f,-3.2f},
            { 2.6f,0f,-3.2f},
            { 2.6f,0f, 3.2f},
            {-2.6f,0f, 3.2f},

            {-2.6f,2.7f,-3.2f},
            { 2.6f,2.7f,-3.2f},
            { 2.6f,2.7f, 3.2f},
            {-2.6f,2.7f, 3.2f}
        };

        private static final int[][] EDGES = {

            {0,1},{1,2},{2,3},{3,0},

            {4,5},{5,6},{6,7},{7,4},

            {0,4},{1,5},{2,6},{3,7}
        };

        private float yaw=.55f;
        private float pitch=.42f;

        private float previousX;
        private float previousY;

        RoomPreview(Context context) {

            super(context);

            setBackground(
                    background(
                            Color.rgb(7,19,34),
                            Color.rgb(33,80,112)));

            setContentDescription(
                    "Interactive acoustic room preview");
        }

        @Override
        protected void onDraw(Canvas canvas) {

            super.onDraw(canvas);

            float w=getWidth();
            float h=getHeight();

            float scale=
                    Math.min(w/9f,h/6.2f);

            double cy=Math.cos(yaw);
            double sy=Math.sin(yaw);

            double cp=Math.cos(pitch);
            double sp=Math.sin(pitch);

            for(int i=0;i<8;i++) {

                float[] p=POINTS[i];

                double px=p[0]*cy-p[2]*sy;
                double pz=p[0]*sy+p[2]*cy;

                double py=p[1]-1.35;

                x[i]=(float)(
                        w*.5+px*scale);

                y[i]=(float)(
                        h*.5
                        -(py*cp-pz*sp)*scale);
            }

            paint.setStyle(
                    Paint.Style.STROKE);

            paint.setStrokeWidth(
                    Math.max(2f,w/270f));

            for(int i=0;i<EDGES.length;i++) {

                int a=EDGES[i][0];
                int b=EDGES[i][1];

                paint.setColor(
                        i<4
                        ? CYAN
                        : Color.rgb(41,105,145));

                canvas.drawLine(
                        x[a],y[a],
                        x[b],y[b],
                        paint);
            }

            paint.setStyle(
                    Paint.Style.FILL);

            for(int i=0;i<8;i++) {

                paint.setColor(
                        i<4?CYAN:GREEN);

                canvas.drawCircle(
                        x[i],y[i],
                        Math.max(3f,w/110f),
                        paint);
            }

            paint.setColor(GREEN);

            canvas.drawCircle(
                    w*.5f,h*.5f,
                    w/55f,paint);

            paint.setTextSize(
                    Math.max(18f,w/31f));

            paint.setColor(FG);

            canvas.drawText(
                    "ACOUSTIC ROOM",
                    20f,
                    36f,
                    paint);
        }

        @Override
        public boolean onTouchEvent(
                MotionEvent event) {

            switch(event.getActionMasked()) {

                case MotionEvent.ACTION_DOWN:

                    previousX=event.getX();
                    previousY=event.getY();

                    getParent()
                            .requestDisallowInterceptTouchEvent(
                                    true);

                    return true;

                case MotionEvent.ACTION_MOVE:

                    yaw+=(event.getX()-previousX)*.009f;

                    pitch+=(event.getY()-previousY)*.006f;

                    pitch=Math.max(
                            -.8f,
                            Math.min(.95f,pitch));

                    previousX=event.getX();
                    previousY=event.getY();

                    postInvalidateOnAnimation();

                    return true;

                case MotionEvent.ACTION_UP:

                    performClick();

                case MotionEvent.ACTION_CANCEL:

                    getParent()
                            .requestDisallowInterceptTouchEvent(
                                    false);

                    return true;
            }

            return super.onTouchEvent(event);
        }

        @Override
        public boolean performClick() {

            super.performClick();

            return true;
        }
    }
}
