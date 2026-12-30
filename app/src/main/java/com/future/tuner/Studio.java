/*
 * Китарен тунер (Guitar Tuner) - studio control mapping, own code.
 * Copyright (C) 2026 I-AM-THE-FUTURE
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.future.tuner;

/** Pure mapping logic for studio knobs and EQ sliders. No Android deps. */
public final class Studio {
    private Studio() {}
    public static final int[] EQ_FREQS = {160, 400, 1000, 2500, 6250};
    public static final int KNOB_DEFAULT_INPUT = 65;
    public static final int KNOB_DEFAULT_VOLUME = 70;
    public static final int KNOB_DEFAULT_TONE = 55;
    public static final int EQ_DEFAULT = 60;

    public static int clampKnob(int v) { return Math.max(0, Math.min(100, v)); }

    /** Input knob 0..100 -> RMS noise gate: high input = more sensitive (lower gate). */
    public static double noiseGate(int inputKnob) {
        double t = clampKnob(inputKnob) / 100.0;
        return 0.030 - t * 0.026; // 0.030 .. 0.004
    }
    /** Volume knob 0..100 -> linear amplitude 0..1 (perceptual-ish square curve). */
    public static double volumeGain(int volumeKnob) {
        double t = clampKnob(volumeKnob) / 100.0;
        return t * t;
    }
    /** Tone knob 0..100 -> harmonic brightness 0..1. */
    public static double toneBrightness(int toneKnob) {
        return clampKnob(toneKnob) / 100.0;
    }
    /** EQ slider 0..100 -> gain multiplier for that band (0.25 .. 1.75, 60 = ~1.0). */
    public static double eqGain(int slider) {
        return 0.25 + clampKnob(slider) / 100.0 * 1.5;
    }
    /** Nearest EQ band index for a frequency (log distance). */
    public static int eqBandFor(double freq) {
        int best = 0; double bestD = Double.MAX_VALUE;
        for (int i = 0; i < EQ_FREQS.length; i++) {
            double d = Math.abs(Math.log(freq / EQ_FREQS[i]));
            if (d < bestD) { bestD = d; best = i; }
        }
        return best;
    }
    /** Combined reference-tone gain: volume x EQ band of fundamental. */
    public static double toneGain(double freq, int volumeKnob, int[] eq) {
        int band = eqBandFor(freq);
        int slider = (eq != null && band < eq.length) ? eq[band] : EQ_DEFAULT;
        return volumeGain(volumeKnob) * eqGain(slider);
    }
    /** Knob drag: vertical pixels -> value change (up = increase). */
    public static int knobFromDrag(int startValue, float dyPixels, float density) {
        int delta = Math.round(-dyPixels / (density * 1.6f));
        return clampKnob(startValue + delta);
    }
    /** EQ slider touch Y within height -> value 0..100 (top = 100). */
    public static int eqFromY(float y, float top, float bottom) {
        if (bottom <= top) return EQ_DEFAULT;
        double t = 1.0 - (y - top) / (bottom - top);
        return clampKnob((int) Math.round(t * 100));
    }
    /** Knob indicator angle degrees for value: -135 .. +135. */
    public static float knobAngle(int value) {
        return -135f + clampKnob(value) * 2.7f;
    }
}
