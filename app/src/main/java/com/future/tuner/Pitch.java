/*
 * Китарен тунер (Guitar Tuner) - light offline guitar/bass/ukulele tuner.
 * Copyright (C) 2026 I-AM-THE-FUTURE
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.future.tuner;

/** Pure pitch logic: YIN detection + note math. No Android deps, own code. */
public final class Pitch {
    private Pitch() {}

    public static final String[] NOTE_NAMES = {"C","C#","D","D#","E","F","F#","G","G#","A","A#","B"};

    /** YIN pitch detection. Returns Hz or -1 if no reliable pitch. */
    public static double yin(float[] x, int sampleRate, double minHz, double maxHz) {
        int n = x.length;
        if (n < 1024) return -1;
        // RMS noise gate
        double sum = 0;
        for (float v : x) sum += (double) v * v;
        double rms = Math.sqrt(sum / n);
        if (rms < 0.008) return -1;

        int maxTau = Math.min(n / 2, (int) (sampleRate / minHz));
        int minTau = Math.max(2, (int) (sampleRate / maxHz));
        double[] d = new double[maxTau + 1];
        for (int tau = 1; tau <= maxTau; tau++) {
            double s = 0;
            int limit = n - tau;
            for (int i = 0; i < limit; i++) {
                double diff = x[i] - x[i + tau];
                s += diff * diff;
            }
            d[tau] = s;
        }
        // cumulative mean normalized difference
        double[] cmnd = new double[maxTau + 1];
        cmnd[0] = 1;
        double running = 0;
        for (int tau = 1; tau <= maxTau; tau++) {
            running += d[tau];
            cmnd[tau] = running == 0 ? 1 : d[tau] * tau / running;
        }
        int tauEst = -1;
        double threshold = 0.15;
        for (int tau = minTau; tau <= maxTau; tau++) {
            if (cmnd[tau] < threshold) {
                while (tau + 1 <= maxTau && cmnd[tau + 1] < cmnd[tau]) tau++;
                tauEst = tau;
                break;
            }
        }
        if (tauEst < 0) {
            // fall back to global minimum if reasonably periodic
            double best = Double.MAX_VALUE;
            for (int tau = minTau; tau <= maxTau; tau++) {
                if (cmnd[tau] < best) { best = cmnd[tau]; tauEst = tau; }
            }
            if (best > 0.35) return -1;
        }
        // parabolic interpolation
        double betterTau = tauEst;
        if (tauEst > 1 && tauEst < maxTau) {
            double a = cmnd[tauEst - 1], b = cmnd[tauEst], c = cmnd[tauEst + 1];
            double denom = a - 2 * b + c;
            if (denom != 0) betterTau = tauEst + (a - c) / (2 * denom);
        }
        double hz = sampleRate / betterTau;
        if (hz < minHz || hz > maxHz) return -1;
        return hz;
    }

    public static double midiOf(double hz, double a4) {
        return 69 + 12 * (Math.log(hz / a4) / Math.log(2));
    }
    public static double hzOfMidi(double midi, double a4) {
        return a4 * Math.pow(2, (midi - 69) / 12.0);
    }
    public static String noteName(int midi) {
        int m = ((midi % 12) + 12) % 12;
        int octave = midi / 12 - 1;
        return NOTE_NAMES[m] + octave;
    }
    /** cents from hz to targetHz (positive = sharp) */
    public static double cents(double hz, double targetHz) {
        return 1200 * (Math.log(hz / targetHz) / Math.log(2));
    }
    public static double median(double[] v, int count) {
        if (count <= 0) return -1;
        double[] c = new double[count];
        System.arraycopy(v, 0, c, 0, count);
        java.util.Arrays.sort(c);
        return count % 2 == 1 ? c[count / 2] : (c[count / 2 - 1] + c[count / 2]) / 2;
    }
}
