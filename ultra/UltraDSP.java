here// SPDX-License-Identifier: Apache-2.0
package in.roomstage.cinema;

/**
 * RoomStage Cinema Ultra
 * Experimental 0.6.0 DSP extensions.
 *
 * All optional processing defaults to OFF.
 * 48 kHz stereo, 256-frame renderer blocks.
 *
 * No file access, network access or Android dependencies.
 */
public final class UltraDSP {

    static final int RATE = 48000;

    public static final class Options {

        public final boolean spatial;
        public final boolean dialogue;
        public final boolean eq;
        public final boolean room;

        public final float spatialStrength;
        public final float dialogueStrength;
        public final float roomAmount;

        public final float[] bands;

        public Options(
                boolean spatial,
                boolean dialogue,
                boolean eq,
                boolean room,
                float spatialStrength,
                float dialogueStrength,
                float roomAmount,
                float[] bands) {

            this.spatial = spatial;
            this.dialogue = dialogue;
            this.eq = eq;
            this.room = room;

            this.spatialStrength =
                    clip(spatialStrength, 0f, 1f);

            this.dialogueStrength =
                    clip(dialogueStrength, 0f, 1f);

            this.roomAmount =
                    clip(roomAmount, 0f, 1f);

            this.bands = new float[5];

            if (bands != null) {

                for (int i = 0;
                     i < Math.min(5, bands.length);
                     i++) {

                    this.bands[i] =
                            clip(bands[i], -6f, 6f);
                }
            }
        }

        public static Options defaults() {

            return new Options(
                    false,
                    false,
                    false,
                    false,
                    .5f,
                    .5f,
                    .25f,
                    new float[5]
            );
        }

        public String encode() {

            StringBuilder b =
                    new StringBuilder("ULTRA1");

            b.append('|').append(spatial ? 1 : 0);
            b.append('|').append(dialogue ? 1 : 0);
            b.append('|').append(eq ? 1 : 0);
            b.append('|').append(room ? 1 : 0);

            b.append('|').append(spatialStrength);
            b.append('|').append(dialogueStrength);
            b.append('|').append(roomAmount);

            for (float band : bands)
                b.append('|').append(band);

            return b.toString();
        }

        public static Options decode(String value) {

            try {

                if (value == null)
                    return defaults();

                String[] a = value.split("\\|", -1);

                if (a.length != 13 ||
                    !"ULTRA1".equals(a[0]))
                    return defaults();

                float[] gain = new float[5];

                for (int i = 0; i < 5; i++)
                    gain[i] =
                        Float.parseFloat(a[8 + i]);

                return new Options(
                        "1".equals(a[1]),
                        "1".equals(a[2]),
                        "1".equals(a[3]),
                        "1".equals(a[4]),
                        Float.parseFloat(a[5]),
                        Float.parseFloat(a[6]),
                        Float.parseFloat(a[7]),
                        gain
                );

            } catch (Exception ignored) {

                return defaults();
            }
        }
    }

    public static volatile Options options =
            Options.defaults();

    public static void configure(String encoded) {

        options = Options.decode(encoded);
    }

    private static float clip(
            float x, float lo, float hi) {

        if (!Float.isFinite(x))
            return 0f;

        return Math.max(lo, Math.min(hi, x));
    }

    private static float sat(float x) {

        return clip(x, 0f, 1f);
    }

    private static float finite(float x) {

        return Float.isFinite(x)
                ? clip(x, -64f, 64f)
                : 0f;
    }

    private static float dbGain(float db) {

        return (float) Math.pow(
                10.0, db / 20.0);
    }

    // --------------------------------------------
    // P4: frequency-aware confidence analysis
    // --------------------------------------------

    private static final float LOW_A =
            (float)(1.0 - Math.exp(
                    -2.0 * Math.PI * 350.0 / RATE));

    private static final float HIGH_A =
            (float)(1.0 - Math.exp(
                    -2.0 * Math.PI * 3500.0 / RATE));

    private float lowL;
    private float lowR;
    private float upperL;
    private float upperR;

    private final double[] powerL = new double[3];
    private final double[] powerR = new double[3];
    private final double[] cross = new double[3];

    private float spatialDb;
    private float centerConfidence;
    private float dialogueDb;

    private float spatialTarget;

    private Options blockOptions = options;

    private void accumulate(
            int band, float l, float r) {

        powerL[band] += (double) l * l;
        powerR[band] += (double) r * r;
        cross[band] += (double) l * r;
    }

    private float correlation(int band) {

        double d = Math.sqrt(
                powerL[band] * powerR[band]);

        if (d < 1e-10)
            return 0f;

        return clip(
                (float)(cross[band] / d),
                -1f, 1f);
    }

    private float balance(int band) {

        double a = powerL[band];
        double b = powerR[band];

        double largest = Math.max(a, b);

        if (largest < 1e-10)
            return 0f;

        return (float)Math.sqrt(
                Math.min(a, b) / largest);
    }

    private float diffuse(int band) {

        float rho =
                Math.abs(correlation(band));

        float confidence =
                sat((.85f - rho) / .55f);

        float balanced =
                sat((balance(band) - .15f) / .55f);

        return confidence * balanced;
    }

    public float analyze(
            float[] input,
            boolean ambienceEnabled,
            float originalDb) {

        Options s = options;

        blockOptions = s;

        if (!s.spatial && !s.dialogue) {

            spatialDb = 0f;
            centerConfidence = 0f;
            dialogueDb = 0f;

            lowL = lowR = 0f;
            upperL = upperR = 0f;

            return originalDb;
        }

        for (int b = 0; b < 3; b++) {

            powerL[b] = 0;
            powerR[b] = 0;
            cross[b] = 0;
        }

        int frames = input.length / 2;

        for (int i = 0; i < frames; i++) {

            float l = finite(input[2 * i]);
            float r = finite(input[2 * i + 1]);

            lowL += LOW_A * (l - lowL);
            lowR += LOW_A * (r - lowR);

            upperL += HIGH_A * (l - upperL);
            upperR += HIGH_A * (r - upperR);

            accumulate(0, lowL, lowR);

            accumulate(
                    1,
                    upperL - lowL,
                    upperR - lowR);

            accumulate(
                    2,
                    l - upperL,
                    r - upperR);
        }

        double low =
                powerL[0] + powerR[0];

        double mid =
                powerL[1] + powerR[1];

        double high =
                powerL[2] + powerR[2];

        double total = low + mid + high;

        double rms = Math.sqrt(
                total /
                Math.max(1, frames * 2));

        float active =
                sat((float)((rms - .0002) / .001));

        float midWeight = (float)(
                mid / (total + 1e-12));

        float center =
                sat((correlation(1) - .65f) / .30f)
                * sat((balance(1) - .55f) / .40f)
                * sat(midWeight / .35f)
                * active;

        float diffuseEnergy = (float)(
                (
                    .12 * low * diffuse(0)
                    + .48 * mid * diffuse(1)
                    + .40 * high * diffuse(2)
                ) /
                (
                    .12 * low
                    + .48 * mid
                    + .40 * high
                    + 1e-12
                )
        );

        float dt = frames / (float)RATE;

        float centerA = (float)(
                1.0 - Math.exp(-dt /
                (center > centerConfidence
                ? .18 : .45)));

        centerConfidence +=
                centerA * (center - centerConfidence);

        spatialTarget = 0f;

        if (s.spatial && ambienceEnabled) {

            spatialTarget =
                    (
                        .90f * diffuseEnergy
                        - .65f * centerConfidence
                    )
                    * s.spatialStrength
                    * active;

            spatialTarget =
                    clip(spatialTarget, -.65f, .90f);
        }

        float spatialA = (float)(
                1.0 - Math.exp(-dt / .35));

        float change =
                (spatialTarget-spatialDb)
                * spatialA;

        spatialDb += clip(
                change,
                -2f * dt,
                2f * dt);

        // P5: conservative scene-dependent leveling.
        // No positive gain and no vocal isolation.
        float desiredDialogue = 0f;

        if (s.dialogue) {

            desiredDialogue =
                    -2.0f
                    * (1f - centerConfidence)
                    * s.dialogueStrength
                    * active;
        }

        float dialogueA = (float)(
                1.0 - Math.exp(-dt /
                (desiredDialogue < dialogueDb
                ? .45 : .18)));

        dialogueDb += dialogueA *
                (desiredDialogue - dialogueDb);

        if (!s.spatial || !ambienceEnabled)
            return originalDb;

        return clip(
                originalDb + spatialDb,
                -2f,
                3f);
    }

    // --------------------------------------------
    // P7: five-band parametric EQ
    // --------------------------------------------

    private static final float[] FREQUENCIES = {
        90f, 280f, 1100f, 3200f, 8500f
    };

    private static final float[] Q = {
        .75f, .95f, .90f, 1.10f, 1.00f
    };

    private static final class Biquad {

        double b0 = 1;
        double b1;
        double b2;
        double a1;
        double a2;

        double z1;
        double z2;

        void configure(
                float frequency,
                float q,
                float gain) {

            double A =
                    Math.pow(10.0, gain / 40.0);

            double w =
                    2.0 * Math.PI
                    * frequency / RATE;

            double c = Math.cos(w);

            double alpha =
                    Math.sin(w) / (2.0 * q);

            double a0 =
                    1.0 + alpha / A;

            b0 = (1.0 + alpha * A) / a0;
            b1 = (-2.0 * c) / a0;
            b2 = (1.0 - alpha * A) / a0;

            a1 = (-2.0 * c) / a0;
            a2 = (1.0 - alpha / A) / a0;
        }

        float run(float x) {

            double y = b0 * x + z1;

            z1 = b1 * x - a1 * y + z2;

            z2 = b2 * x - a2 * y;

            if (!Double.isFinite(y)) {

                clear();

                return 0f;
            }

            return finite((float)y);
        }

        void clear() {

            z1 = 0;
            z2 = 0;
        }
    }

    private final Biquad[] eqL = new Biquad[5];
    private final Biquad[] eqR = new Biquad[5];

    private final float[] currentEq = new float[5];

    private float eqPreamp = 1f;

    // --------------------------------------------
    // P8: early reflections
    // --------------------------------------------

    private static final int ROOM_BUFFER = 4096;
    private static final int ROOM_MASK = ROOM_BUFFER - 1;

    private final float[] delayL =
            new float[ROOM_BUFFER];

    private final float[] delayR =
            new float[ROOM_BUFFER];

    private int roomPosition;

    private float roomLowL;
    private float roomLowR;

    private float roomMix;

    private float outputDialogueGain = 1f;

    // Virtual room dimensions in metres:
    // width 5.2, length 6.4, height 2.7.
    //
    // Approximate image-source excess paths,
    // relative to the 1.5 m direct distance.
    //
    // This is a short stereo reflection model,
    // not a measured binaural room impulse response.

    private static int pathDelay(
            double imageDistance) {

        return Math.max(
                1,
                Math.min(
                        ROOM_BUFFER - 1,
                        (int)Math.round(
                            (imageDistance - 1.5)
                            * RATE / 343.0)
                )
        );
    }

    private static final int SIDE_DELAY =
            pathDelay(Math.hypot(5.2, 1.5));

    private static final int REAR_DELAY =
            pathDelay(7.9);

    private static final int CEILING_DELAY =
            pathDelay(Math.hypot(3.0, 1.5));

    private static final int FLOOR_DELAY =
            pathDelay(Math.hypot(2.4, 1.5));

    public UltraDSP() {

        for (int i = 0; i < 5; i++) {

            eqL[i] = new Biquad();
            eqR[i] = new Biquad();
        }
    }

    private boolean updateEq(Options s) {

        boolean active = false;

        float positive = 0f;

        for (int i = 0; i < 5; i++) {

            float target =
                    s.eq ? s.bands[i] : 0f;

            float delta =
                    target - currentEq[i];

            if (Math.abs(delta) > .0001f) {

                currentEq[i] +=
                        clip(delta, -.12f, .12f);

                if (Math.abs(
                        target-currentEq[i]) < .0001f)
                    currentEq[i] = target;

                eqL[i].configure(
                        FREQUENCIES[i],
                        Q[i],
                        currentEq[i]);

                eqR[i].configure(
                        FREQUENCIES[i],
                        Q[i],
                        currentEq[i]);
            }

            if (Math.abs(currentEq[i]) > .0001f)
                active = true;

            positive += Math.max(0f, currentEq[i]);
        }

        // Conservative headroom budget.
        eqPreamp = dbGain(-positive);

        if (!active) {

            eqPreamp = 1f;

            for (int i = 0; i < 5; i++) {

                eqL[i].clear();
                eqR[i].clear();
            }
        }

        return active;
    }

    /**
     * Called after binaural rendering and before
     * MasterDynamics and the P2 limiter.
     */
    public float[] finish(float[] audio) {

        Options s = blockOptions;

        boolean eqActive = updateEq(s);

        float desiredRoom =
                s.room ? s.roomAmount : 0f;

        float desiredDialogueGain =
                s.dialogue
                ? dbGain(dialogueDb)
                : 1f;

        boolean roomActive =
                desiredRoom > .00001f ||
                roomMix > .00001f;

        boolean dialogueActive =
                desiredDialogueGain != 1f ||
                Math.abs(outputDialogueGain-1f)
                > .00001f;

        if (!eqActive &&
            !roomActive &&
            !dialogueActive) {

            outputDialogueGain = 1f;

            return audio;
        }

        int frames = audio.length / 2;

        for (int n = 0; n < frames; n++) {

            int i = n * 2;

            float l = finite(audio[i]);
            float r = finite(audio[i + 1]);

            outputDialogueGain +=
                    .003f *
                    (desiredDialogueGain
                    - outputDialogueGain);

            l *= outputDialogueGain;
            r *= outputDialogueGain;

            if (roomActive) {

                roomMix +=
                        .0015f *
                        (desiredRoom - roomMix);

                int a =
                        (roomPosition-SIDE_DELAY)
                        & ROOM_MASK;

                int b =
                        (roomPosition-REAR_DELAY)
                        & ROOM_MASK;

                int c =
                        (roomPosition-CEILING_DELAY)
                        & ROOM_MASK;

                int d =
                        (roomPosition-FLOOR_DELAY)
                        & ROOM_MASK;

                float reflectionL =
                        .065f * delayL[a]
                        + .025f * delayR[a]
                        + .045f * delayR[b]
                        + .035f * delayL[c]
                        + .020f * delayL[d];

                float reflectionR =
                        .065f * delayR[a]
                        + .025f * delayL[a]
                        + .045f * delayL[b]
                        + .035f * delayR[c]
                        + .020f * delayR[d];

                roomLowL +=
                        .42f * (reflectionL-roomLowL);

                roomLowR +=
                        .42f * (reflectionR-roomLowR);

                delayL[roomPosition] = l;
                delayR[roomPosition] = r;

                roomPosition =
                        (roomPosition+1) & ROOM_MASK;

                float compensation =
                        1f / (1f + roomMix * .19f);

                l = (l + roomLowL*roomMix)
                        * compensation;

                r = (r + roomLowR*roomMix)
                        * compensation;
            }

            if (eqActive) {

                l *= eqPreamp;
                r *= eqPreamp;

                for (int band=0; band<5; band++) {

                    l = eqL[band].run(l);
                    r = eqR[band].run(r);
                }
            }

            audio[i] = finite(l);
            audio[i+1] = finite(r);
        }

        if (!s.room && roomMix < .00001f) {

            roomMix = 0f;

            clearRoom();
        }

        return audio;
    }

    private void clearRoom() {

        java.util.Arrays.fill(delayL, 0f);
        java.util.Arrays.fill(delayR, 0f);

        roomPosition = 0;

        roomLowL = 0f;
        roomLowR = 0f;
    }

    public void reset() {

        lowL = lowR = 0f;
        upperL = upperR = 0f;

        spatialDb = 0f;
        spatialTarget = 0f;

        centerConfidence = 0f;
        dialogueDb = 0f;

        outputDialogueGain = 1f;

        roomMix = 0f;

        clearRoom();

        for (int i=0; i<5; i++) {

            eqL[i].clear();
            eqR[i].clear();
        }
    }

    public float spatialAdjustmentDb() {

        return spatialDb;
    }

    public float centerConfidence() {

        return centerConfidence;
    }

    public float dialogueAdjustmentDb() {

        return dialogueDb;
    }
}
