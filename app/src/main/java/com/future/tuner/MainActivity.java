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

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    // colors
    static final int BG = 0xFF0B1220, CARD = 0xFF16213A, ACC = 0xFF22D3EE, TXT = 0xFFE8F2FF,
            MUT = 0xFF9FB3CC, GREEN = 0xFF34D399, RED = 0xFFF87171, AMBER = 0xFFFBBF24;
    final Handler ui = new Handler(Looper.getMainLooper());

    TextView status, err, noteBig, centsTxt, hzTxt, targetTxt, a4Txt;
    MeterView meter;
    LinearLayout tunerSec, metroSec, chordSec, presetRow, stringRow;
    final List<Button> tabBtns = new ArrayList<>();
    final List<Button> modeBtns = new ArrayList<>();
    final List<Button> presetBtns = new ArrayList<>();
    final List<Button> stringBtns = new ArrayList<>();

    // tuner state
    String mode = "guitar"; // guitar bass ukulele chromatic
    int presetIdx = 0;
    int[] strings = new int[0];
    int selectedString = -1; // manual target, -1 auto
    double a4 = 440;
    boolean hapticOn = true, micOn = false, inTuneLatched = false;
    volatile boolean recording = false;
    Thread micThread;
    volatile long ignoreUntil = 0;
    final double[] hist = new double[5];
    int histCount = 0, histPos = 0;
    long lastPitchAt = 0;

    static class Preset { String name; int[] midi; Preset(String n, int[] m){name=n;midi=m;} }
    static Preset[] presetsFor(String mode) {
        if (mode.equals("bass")) return new Preset[]{
            new Preset("Стандарт", new int[]{28,33,38,43}),
            new Preset("Drop D", new int[]{26,33,38,43})};
        if (mode.equals("ukulele")) return new Preset[]{
            new Preset("Стандарт GCEA", new int[]{67,60,64,69}),
            new Preset("D настройка", new int[]{69,62,66,71})};
        if (mode.equals("chromatic")) return new Preset[]{new Preset("Всички ноти", new int[0])};
        return new Preset[]{
            new Preset("Стандарт", new int[]{40,45,50,55,59,64}),
            new Preset("Drop D", new int[]{38,45,50,55,59,64}),
            new Preset("Половин тон надолу", new int[]{39,44,49,54,58,63}),
            new Preset("DADGAD", new int[]{38,45,50,55,57,62}),
            new Preset("Open G", new int[]{38,43,50,55,59,62}),
            new Preset("Open D", new int[]{38,45,50,54,57,62})};
    }

    // chords: name, frets low->high (-1 mute)
    static final String[] CHORD_NAMES = {"A","Am","A7","B","Bm","B7","C","Cm","C7","D","Dm","D7",
        "E","Em","E7","F","Fm","F7","G","Gm","G7"};
    static final int[][] CHORD_FRETS = {
        {-1,0,2,2,2,0},{-1,0,2,2,1,0},{-1,0,2,0,2,0},
        {-1,2,4,4,4,2},{-1,2,4,4,3,2},{-1,2,1,2,0,2},
        {-1,3,2,0,1,0},{-1,3,5,5,4,3},{-1,3,2,3,1,0},
        {-1,-1,0,2,3,2},{-1,-1,0,2,3,1},{-1,-1,0,2,1,2},
        {0,2,2,1,0,0},{0,2,2,0,0,0},{0,2,0,1,0,0},
        {1,3,3,2,1,1},{1,3,3,1,1,1},{1,3,1,2,1,1},
        {3,2,0,0,0,3},{3,5,5,3,3,3},{3,2,0,0,0,1}};
    static final int[] OPEN_MIDI = {40,45,50,55,59,64};
    int chordIdx = 0, capo = 0;
    ChordView chordView; TextView chordName, capoTxt;

    // metronome
    int bpm = 100, beatsPerBar = 4, beat = 0;
    boolean metroOn = false;
    Thread metroThread;
    TextView bpmTxt, beatTxt; View flash;
    final List<Long> taps = new ArrayList<>();
    // practice timer
    boolean timerOn = false; long timerStart = 0, timerAccum = 0; TextView timerTxt; Button timerBtn;

    int dp(int v){ return (int)(v * getResources().getDisplayMetrics().density); }

    Button btn(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text); b.setTextColor(TXT); b.setTextSize(15);
        b.setBackgroundColor(CARD); b.setAllCaps(false);
        b.setMinHeight(dp(52)); b.setMinimumHeight(dp(52));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(52), 1);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        b.setLayoutParams(p);
        b.setOnClickListener(l);
        return b;
    }
    TextView tv(String text, float size, int color) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }
    LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }
    void styleToggle(Button b, boolean on) {
        b.setBackgroundColor(on ? 0xFF155E75 : CARD);
        b.setTextColor(on ? Color.WHITE : TXT);
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(10), dp(14), dp(16));
        scroll.addView(root);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(dp(14), in.getInsets(WindowInsets.Type.systemBars()).top + dp(8),
                    dp(14), in.getInsets(WindowInsets.Type.systemBars()).bottom + dp(14));
            return in;
        });
        setContentView(scroll);

        root.addView(tv("🎸 Китарен тунер", 26, TXT));
        root.addView(tv("Офлайн · без реклами · без акаунт", 13, MUT));
        status = tv("Готово", 14, MUT); root.addView(status);
        err = tv("", 14, RED); root.addView(err);

        LinearLayout tabs = row(); root.addView(tabs);
        String[] tabNames = {"🎯 Тунер", "🥁 Метроном", "🎼 Акорди"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button b = btn(tabNames[i], v -> showTab(idx));
            tabBtns.add(b); tabs.addView(b);
        }

        buildTuner(root);
        buildMetro(root);
        buildChords(root);
        showTab(0);
        applyPreset();
        updateChord();

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startMic();
        } else {
            setStatus("Тунерът слуша струната през микрофона. Разреши достъп, за да работи.");
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
        }
    }

    void showTab(int idx) {
        tunerSec.setVisibility(idx == 0 ? View.VISIBLE : View.GONE);
        metroSec.setVisibility(idx == 1 ? View.VISIBLE : View.GONE);
        chordSec.setVisibility(idx == 2 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < tabBtns.size(); i++) styleToggle(tabBtns.get(i), i == idx);
    }

    // ---------- Tuner UI ----------
    void buildTuner(LinearLayout root) {
        tunerSec = new LinearLayout(this);
        tunerSec.setOrientation(LinearLayout.VERTICAL);
        root.addView(tunerSec);

        LinearLayout modes = row(); tunerSec.addView(modes);
        String[][] md = {{"Китара","guitar"},{"Бас","bass"},{"Укулеле","ukulele"},{"Хроматичен","chromatic"}};
        for (String[] m : md) {
            Button b = btn(m[0], v -> { mode = m[1]; presetIdx = 0; selectedString = -1; applyPreset(); });
            modeBtns.add(b); modes.addView(b);
        }
        presetRow = row(); tunerSec.addView(presetRow);

        noteBig = tv("—", 72, TXT); tunerSec.addView(noteBig);
        centsTxt = tv("Изсвири струна", 20, MUT); tunerSec.addView(centsTxt);
        meter = new MeterView();
        meter.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(110)));
        tunerSec.addView(meter);
        hzTxt = tv("", 16, MUT); tunerSec.addView(hzTxt);
        targetTxt = tv("", 15, ACC); tunerSec.addView(targetTxt);

        stringRow = row(); tunerSec.addView(stringRow);
        tunerSec.addView(tv("Цъкни струна за референтен тон. Без избор се хваща най-близката.", 12, MUT));

        LinearLayout a4row = row(); tunerSec.addView(a4row);
        a4row.addView(btn("A4 −", v -> { a4 = Math.max(430, a4 - 1); updateA4(); }));
        a4Txt = tv("A4 = 440 Hz", 16, TXT);
        a4Txt.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1));
        a4Txt.setGravity(Gravity.CENTER);
        a4row.addView(a4Txt);
        a4row.addView(btn("A4 +", v -> { a4 = Math.min(450, a4 + 1); updateA4(); }));

        LinearLayout ctl = row(); tunerSec.addView(ctl);
        Button micBtn = btn("⏸ Пауза на микрофона", v -> {
            if (recording) { stopMic(); ((Button) v).setText("▶ Старт на микрофона"); }
            else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                startMic(); ((Button) v).setText("⏸ Пауза на микрофона");
            } else requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
        });
        ctl.addView(micBtn);
        Button hapBtn = btn("Вибрация: ВКЛ", v -> {
            hapticOn = !hapticOn;
            ((Button) v).setText("Вибрация: " + (hapticOn ? "ВКЛ" : "ИЗКЛ"));
        });
        ctl.addView(hapBtn);
        Button autoBtn = btn("Авто струна", v -> { selectedString = -1; refreshStringBtns(-1); setStatus("Автоматичен избор на струна"); });
        ctl.addView(autoBtn);
    }

    void updateA4() { a4Txt.setText(String.format(Locale.US, "A4 = %.0f Hz", a4)); }

    void applyPreset() {
        Preset[] ps = presetsFor(mode);
        if (presetIdx >= ps.length) presetIdx = 0;
        strings = ps[presetIdx].midi;
        String[] md = {"guitar","bass","ukulele","chromatic"};
        for (int i = 0; i < modeBtns.size(); i++) styleToggle(modeBtns.get(i), md[i].equals(mode));
        presetRow.removeAllViews(); presetBtns.clear();
        for (int i = 0; i < ps.length; i++) {
            final int idx = i;
            Button b = btn(ps[i].name, v -> { presetIdx = idx; selectedString = -1; applyPreset(); });
            styleToggle(b, i == presetIdx);
            presetBtns.add(b); presetRow.addView(b);
        }
        stringRow.removeAllViews(); stringBtns.clear();
        for (int i = 0; i < strings.length; i++) {
            final int idx = i;
            Button b = btn(Pitch.noteName(strings[i]), v -> {
                selectedString = idx;
                refreshStringBtns(idx);
                playTone(Pitch.hzOfMidi(strings[idx], a4));
                setStatus("Референтен тон " + Pitch.noteName(strings[idx]));
            });
            stringBtns.add(b); stringRow.addView(b);
        }
        if (strings.length == 0) targetTxt.setText("Хроматичен режим — всяка нота");
        else targetTxt.setText("Настройка: " + ps[presetIdx].name);
    }

    void refreshStringBtns(int active) {
        for (int i = 0; i < stringBtns.size(); i++) styleToggle(stringBtns.get(i), i == active);
    }

    // ---------- Metronome UI ----------
    void buildMetro(LinearLayout root) {
        metroSec = new LinearLayout(this);
        metroSec.setOrientation(LinearLayout.VERTICAL);
        root.addView(metroSec);
        flash = new View(this);
        flash.setBackgroundColor(CARD);
        flash.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(70)));
        metroSec.addView(flash);
        beatTxt = tv("● ○ ○ ○", 28, ACC); metroSec.addView(beatTxt);
        bpmTxt = tv("100 BPM", 44, TXT); metroSec.addView(bpmTxt);

        LinearLayout r1 = row(); metroSec.addView(r1);
        r1.addView(btn("−5", v -> setBpm(bpm - 5)));
        r1.addView(btn("−1", v -> setBpm(bpm - 1)));
        r1.addView(btn("+1", v -> setBpm(bpm + 1)));
        r1.addView(btn("+5", v -> setBpm(bpm + 5)));
        LinearLayout r2 = row(); metroSec.addView(r2);
        Button startBtn = btn("▶ Старт", v -> {
            if (metroOn) { stopMetro(); ((Button) v).setText("▶ Старт"); }
            else { startMetro(); ((Button) v).setText("⏸ Стоп"); }
        });
        r2.addView(startBtn);
        r2.addView(btn("👆 Tap tempo", v -> tapTempo()));

        metroSec.addView(tv("Размер", 15, MUT));
        LinearLayout sig = row(); metroSec.addView(sig);
        int[][] sigs = {{2,4},{3,4},{4,4},{6,8}};
        List<Button> sigBtns = new ArrayList<>();
        for (int[] sg : sigs) {
            Button b = btn(sg[0] + "/" + sg[1], v -> {
                beatsPerBar = sg[0]; beat = 0;
                for (Button x : sigBtns) styleToggle(x, x == v);
                drawBeats();
            });
            sigBtns.add(b); sig.addView(b);
        }
        styleToggle(sigBtns.get(2), true);

        metroSec.addView(tv("Таймер за упражнение", 15, MUT));
        timerTxt = tv("00:00", 36, TXT); metroSec.addView(timerTxt);
        LinearLayout tr = row(); metroSec.addView(tr);
        timerBtn = btn("▶ Таймер старт", v -> toggleTimer());
        tr.addView(timerBtn);
        tr.addView(btn("⟲ Нулирай", v -> {
            timerOn = false; timerAccum = 0; timerBtn.setText("▶ Таймер старт"); drawTimer(0);
        }));
        drawBeats();
    }

    void setBpm(int v) {
        bpm = Math.max(30, Math.min(240, v));
        bpmTxt.setText(bpm + " BPM");
    }
    void tapTempo() {
        long now = System.currentTimeMillis();
        if (!taps.isEmpty() && now - taps.get(taps.size() - 1) > 2500) taps.clear();
        taps.add(now);
        if (taps.size() > 6) taps.remove(0);
        if (taps.size() >= 2) {
            double avg = (double) (taps.get(taps.size() - 1) - taps.get(0)) / (taps.size() - 1);
            if (avg > 0) setBpm((int) Math.round(60000 / avg));
        }
        setStatus("Tap: " + taps.size() + " удара");
    }
    void drawBeats() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < beatsPerBar; i++) sb.append(i == beat ? "● " : "○ ");
        beatTxt.setText(sb.toString().trim());
    }
    void startMetro() {
        metroOn = true; beat = 0;
        metroThread = new Thread(() -> {
            try {
                while (metroOn) {
                    final int b = beat;
                    playClick(b == 0);
                    ui.post(() -> {
                        flash.setBackgroundColor(b == 0 ? GREEN : ACC);
                        beatTxt.setTextColor(b == 0 ? GREEN : ACC);
                        drawBeats();
                        ui.postDelayed(() -> flash.setBackgroundColor(CARD), 110);
                    });
                    long intervalNs = (long) (60_000_000_000.0 / bpm);
                    long end = System.nanoTime() + intervalNs;
                    beat = (beat + 1) % beatsPerBar;
                    long sleepMs = (end - System.nanoTime()) / 1_000_000;
                    if (sleepMs > 0) Thread.sleep(sleepMs);
                }
            } catch (InterruptedException e) {
                // stopped by user
            } catch (Exception e) {
                ui.post(() -> setError("Метроном грешка: " + e.getMessage()));
            }
        });
        metroThread.start();
        setStatus("Метрономът свири: " + bpm + " BPM");
    }
    void stopMetro() {
        metroOn = false;
        if (metroThread != null) metroThread.interrupt();
        flash.setBackgroundColor(CARD);
        setStatus("Метрономът е спрян");
    }
    void toggleTimer() {
        if (timerOn) {
            timerOn = false;
            timerAccum += System.currentTimeMillis() - timerStart;
            timerBtn.setText("▶ Таймер старт");
        } else {
            timerOn = true; timerStart = System.currentTimeMillis();
            timerBtn.setText("⏸ Таймер пауза");
            ui.post(timerTick);
        }
    }
    final Runnable timerTick = new Runnable() {
        @Override public void run() {
            if (!timerOn) return;
            drawTimer(timerAccum + System.currentTimeMillis() - timerStart);
            ui.postDelayed(this, 500);
        }
    };
    void drawTimer(long ms) {
        long sec = ms / 1000;
        timerTxt.setText(String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60));
    }

    // ---------- Chords UI ----------
    void buildChords(LinearLayout root) {
        chordSec = new LinearLayout(this);
        chordSec.setOrientation(LinearLayout.VERTICAL);
        root.addView(chordSec);
        chordName = tv("A", 44, TXT); chordSec.addView(chordName);
        chordView = new ChordView();
        chordView.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(300)));
        chordSec.addView(chordView);

        String[] roots = {"A","B","C","D","E","F","G"};
        for (int r = 0; r < roots.length; r++) {
            LinearLayout rowv = row(); chordSec.addView(rowv);
            for (int k = 0; k < 3; k++) {
                final int idx = r * 3 + k;
                rowv.addView(btn(CHORD_NAMES[idx], v -> { chordIdx = idx; updateChord(); }));
            }
        }
        LinearLayout play = row(); chordSec.addView(play);
        play.addView(btn("🎸 Изсвири акорда", v -> playChord(CHORD_FRETS[chordIdx])));
        play.addView(btn("♪ Струни една по една", v -> playChordSlow(CHORD_FRETS[chordIdx])));

        chordSec.addView(tv("Капо помощник", 15, MUT));
        LinearLayout cap = row(); chordSec.addView(cap);
        cap.addView(btn("Капо −", v -> { capo = Math.max(0, capo - 1); updateChord(); }));
        capoTxt = tv("", 16, TXT);
        capoTxt.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1));
        capoTxt.setGravity(Gravity.CENTER);
        cap.addView(capoTxt);
        cap.addView(btn("Капо +", v -> { capo = Math.min(7, capo + 1); updateChord(); }));
    }

    void updateChord() {
        chordName.setText(CHORD_NAMES[chordIdx]);
        chordView.frets = CHORD_FRETS[chordIdx];
        chordView.invalidate();
        // sounding chord with capo: transpose root letter by capo semitones (name only approx)
        String base = CHORD_NAMES[chordIdx];
        String rootNote = base.substring(0, 1);
        String suffix = base.substring(1);
        int rootMidi = 69; // A
        String[] letters = {"C","D","E","F","G","A","B"};
        int[] semis = {0,2,4,5,7,9,11};
        for (int i = 0; i < letters.length; i++) if (letters[i].equals(rootNote)) rootMidi = 60 + semis[i];
        String sounding = Pitch.noteName(rootMidi + capo).replaceAll("[0-9]", "") + suffix;
        capoTxt.setText(capo == 0 ? "Без капо: звучи " + base
                : "Капо " + capo + ": " + base + " звучи като " + sounding);
    }

    // ---------- Audio out ----------
    void playTone(double freq) { playNotes(new double[]{freq}, 0); }
    void playChord(int[] frets) {
        List<Double> f = new ArrayList<>();
        for (int i = 0; i < 6; i++) if (frets[i] >= 0) f.add(Pitch.hzOfMidi(OPEN_MIDI[i] + frets[i], a4));
        double[] arr = new double[f.size()];
        for (int i = 0; i < f.size(); i++) arr[i] = f.get(i);
        playNotes(arr, 70);
    }
    void playChordSlow(int[] frets) {
        List<Double> f = new ArrayList<>();
        for (int i = 0; i < 6; i++) if (frets[i] >= 0) f.add(Pitch.hzOfMidi(OPEN_MIDI[i] + frets[i], a4));
        double[] arr = new double[f.size()];
        for (int i = 0; i < f.size(); i++) arr[i] = f.get(i);
        playNotes(arr, 420);
    }
    void playNotes(double[] freqs, int staggerMs) {
        ignoreUntil = System.currentTimeMillis() + 1800 + (long) staggerMs * freqs.length;
        new Thread(() -> {
            try {
                int sr = 44100;
                int durMs = 1600 + staggerMs * freqs.length;
                int total = sr * durMs / 1000;
                short[] buf = new short[total];
                for (int k = 0; k < freqs.length; k++) {
                    int start = sr * staggerMs * k / 1000;
                    for (int i = start; i < total; i++) {
                        double t = (double) (i - start) / sr;
                        double env = Math.exp(-2.2 * t);
                        double v = Math.sin(2 * Math.PI * freqs[k] * t)
                                + 0.4 * Math.sin(4 * Math.PI * freqs[k] * t)
                                + 0.15 * Math.sin(6 * Math.PI * freqs[k] * t);
                        double mixed = buf[i] / 32768.0 + v * env * 0.35;
                        buf[i] = (short) (Math.max(-1, Math.min(1, mixed)) * 32767);
                    }
                }
                AudioTrack track = new AudioTrack.Builder()
                        .setAudioAttributes(new AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        .setAudioFormat(new AudioFormat.Builder().setSampleRate(sr)
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(buf.length * 2)
                        .setTransferMode(AudioTrack.MODE_STATIC).build();
                track.write(buf, 0, buf.length);
                track.play();
                Thread.sleep(durMs + 100);
                track.release();
            } catch (Exception e) {
                ui.post(() -> setError("Тон грешка: " + e.getMessage()));
            }
        }).start();
    }
    void playClick(boolean accent) {
        try {
            int sr = 44100, total = sr * 60 / 1000;
            short[] buf = new short[total];
            double freq = accent ? 1568 : 1046;
            for (int i = 0; i < total; i++) {
                double t = (double) i / sr;
                buf[i] = (short) (Math.sin(2 * Math.PI * freq * t) * Math.exp(-60 * t) * 26000);
            }
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(sr)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(buf.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC).build();
            track.write(buf, 0, buf.length);
            track.play();
            new Thread(() -> {
                try { Thread.sleep(150); } catch (InterruptedException ignored) {}
                track.release();
            }).start();
        } catch (Exception e) {
            ui.post(() -> setError("Клик грешка: " + e.getMessage()));
        }
    }

    // ---------- Mic ----------
    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == 7) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) startMic();
            else {
                setError("Без микрофон тунерът не може да слуша. Референтните тонове, метрономът и акордите работят.");
                setStatus("Микрофонът е отказан");
            }
        }
    }

    void startMic() {
        if (recording) return;
        recording = true; micOn = true;
        micThread = new Thread(() -> {
            AudioRecord rec = null;
            try {
                int sr = 44100;
                int minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                int bufSize = Math.max(minBuf, 8192);
                rec = new AudioRecord(MediaRecorder.AudioSource.MIC, sr,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize);
                if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
                    ui.post(() -> setError("Микрофонът не се инициализира на този телефон."));
                    recording = false; return;
                }
                rec.startRecording();
                ui.post(() -> setStatus("Слушам… изсвири струна 🎸"));
                short[] raw = new short[4096];
                float[] x = new float[4096];
                while (recording) {
                    int read = 0;
                    while (read < raw.length && recording) {
                        int r = rec.read(raw, read, raw.length - read);
                        if (r < 0) { ui.post(() -> setError("Грешка при четене от микрофона: " + r)); recording = false; break; }
                        read += r;
                    }
                    if (!recording || read < raw.length) break;
                    if (System.currentTimeMillis() < ignoreUntil) continue;
                    for (int i = 0; i < raw.length; i++) x[i] = raw[i] / 32768f;
                    double hz = Pitch.yin(x, sr, 55, 1400);
                    if (hz > 0) {
                        hist[histPos] = hz; histPos = (histPos + 1) % hist.length;
                        if (histCount < hist.length) histCount++;
                        double smooth = Pitch.median(hist, histCount);
                        ui.post(() -> showPitch(smooth));
                    } else {
                        ui.post(this::maybeClearPitch);
                    }
                }
            } catch (SecurityException e) {
                ui.post(() -> setError("Няма разрешение за микрофон."));
            } catch (Exception e) {
                ui.post(() -> setError("Микрофон грешка: " + e.getMessage()));
            } finally {
                recording = false;
                if (rec != null) {
                    try { rec.stop(); } catch (Exception ignored) {}
                    rec.release();
                }
            }
        });
        micThread.start();
    }
    void stopMic() {
        recording = false; micOn = false;
        setStatus("Микрофонът е на пауза");
    }

    void maybeClearPitch() {
        if (System.currentTimeMillis() - lastPitchAt > 1800 && lastPitchAt != 0) {
            noteBig.setText("—");
            centsTxt.setText("Изсвири струна");
            centsTxt.setTextColor(MUT);
            hzTxt.setText("");
            meter.cents = 0; meter.active = false; meter.invalidate();
            refreshStringBtns(selectedString);
            inTuneLatched = false;
            lastPitchAt = 0;
            histCount = 0; histPos = 0;
        }
    }

    void showPitch(double hz) {
        lastPitchAt = System.currentTimeMillis();
        double midi = Pitch.midiOf(hz, a4);
        int nearest = (int) Math.round(midi);
        double targetHz; String targetName; int activeString = -1;
        if (strings.length > 0) {
            if (selectedString >= 0 && selectedString < strings.length) {
                activeString = selectedString;
            } else {
                double best = Double.MAX_VALUE;
                for (int i = 0; i < strings.length; i++) {
                    double c = Math.abs(Pitch.cents(hz, Pitch.hzOfMidi(strings[i], a4)));
                    if (c < best) { best = c; activeString = i; }
                }
            }
            targetHz = Pitch.hzOfMidi(strings[activeString], a4);
            targetName = Pitch.noteName(strings[activeString]);
        } else {
            targetHz = Pitch.hzOfMidi(nearest, a4);
            targetName = Pitch.noteName(nearest);
        }
        double cents = Pitch.cents(hz, targetHz);
        noteBig.setText(targetName);
        boolean inTune = Math.abs(cents) <= 5;
        noteBig.setTextColor(inTune ? GREEN : TXT);
        String dir = inTune ? "✓ В тон!" : (cents < 0 ? "▲ Натегни струната" : "▼ Отпусни струната");
        centsTxt.setText(String.format(Locale.US, "%+.0f цента · %s", cents, dir));
        centsTxt.setTextColor(inTune ? GREEN : (Math.abs(cents) <= 15 ? AMBER : RED));
        hzTxt.setText(String.format(Locale.US, "%.1f Hz (цел %.1f Hz)", hz, targetHz));
        meter.cents = Math.max(-50, Math.min(50, cents));
        meter.active = true; meter.inTune = inTune; meter.invalidate();
        refreshStringBtns(activeString);
        if (inTune && hapticOn && !inTuneLatched) {
            noteBig.performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            inTuneLatched = true;
        }
        if (!inTune) inTuneLatched = false;
    }

    void setStatus(String s) { status.setText(s); err.setText(""); }
    void setError(String s) { err.setText("⚠ " + s); }

    @Override protected void onPause() {
        super.onPause();
        if (recording) stopMic();
        if (metroOn) stopMetro();
    }

    // ---------- Views ----------
    class MeterView extends View {
        double cents = 0; boolean active = false, inTune = false;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        MeterView() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h * 0.92f, r = Math.min(w * 0.44f, h * 1.55f);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3));
            for (int v = -50; v <= 50; v += 10) {
                double ang = Math.toRadians(-90 + v * 1.1);
                float x1 = cx + (float) (Math.cos(ang) * (r - dp(v == 0 ? 26 : 16)));
                float y1 = cy + (float) (Math.sin(ang) * (r - dp(v == 0 ? 26 : 16)));
                float x2 = cx + (float) (Math.cos(ang) * r);
                float y2 = cy + (float) (Math.sin(ang) * r);
                p.setColor(v == 0 ? GREEN : MUT);
                c.drawLine(x1, y1, x2, y2, p);
            }
            p.setStyle(Paint.Style.FILL); p.setTextSize(dp(13)); p.setColor(MUT);
            p.setTextAlign(Paint.Align.CENTER);
            c.drawText("-50", cx - r * 0.82f, cy - r * 0.42f, p);
            c.drawText("0", cx, cy - r - dp(4), p);
            c.drawText("+50", cx + r * 0.82f, cy - r * 0.42f, p);
            double ang = Math.toRadians(-90 + cents * 1.1);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(5));
            p.setColor(!active ? MUT : (inTune ? GREEN : AMBER));
            c.drawLine(cx, cy, cx + (float) (Math.cos(ang) * (r - dp(8))),
                    cy + (float) (Math.sin(ang) * (r - dp(8))), p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(cx, cy, dp(9), p);
        }
    }

    class ChordView extends View {
        int[] frets = CHORD_FRETS[0];
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ChordView() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            int minFret = 99, maxFret = 0;
            for (int f : frets) if (f > 0) { minFret = Math.min(minFret, f); maxFret = Math.max(maxFret, f); }
            int startFret = (maxFret <= 4) ? 1 : minFret;
            int rows = 4;
            float left = w * 0.18f, right = w * 0.82f, top = h * 0.14f, bottom = h * 0.92f;
            float dx = (right - left) / 5f, dy = (bottom - top) / rows;
            p.setTextAlign(Paint.Align.CENTER);
            // nut / fret number
            if (startFret > 1) {
                p.setColor(AMBER); p.setTextSize(dp(16)); p.setStyle(Paint.Style.FILL);
                c.drawText(startFret + " праг", left - dp(34), top + dy * 0.6f, p);
            }
            // frets
            p.setStyle(Paint.Style.STROKE);
            for (int r = 0; r <= rows; r++) {
                p.setStrokeWidth(r == 0 && startFret == 1 ? dp(7) : dp(2));
                p.setColor(r == 0 && startFret == 1 ? TXT : MUT);
                c.drawLine(left, top + r * dy, right, top + r * dy, p);
            }
            // strings + markers
            String[] names = {"E","A","D","G","B","E"};
            for (int s = 0; s < 6; s++) {
                float x = left + s * dx;
                p.setStrokeWidth(dp(2)); p.setColor(MUT); p.setStyle(Paint.Style.STROKE);
                c.drawLine(x, top, x, bottom, p);
                p.setStyle(Paint.Style.FILL); p.setTextSize(dp(15));
                if (frets[s] < 0) { p.setColor(RED); c.drawText("✕", x, top - dp(10), p); }
                else if (frets[s] == 0) { p.setColor(GREEN); c.drawText("○", x, top - dp(10), p); }
                p.setColor(MUT);
                c.drawText(names[s], x, bottom + dp(20), p);
                if (frets[s] > 0) {
                    int rowIdx = frets[s] - startFret;
                    if (rowIdx >= 0 && rowIdx < rows) {
                        p.setColor(ACC);
                        c.drawCircle(x, top + (rowIdx + 0.5f) * dy, dp(13), p);
                    }
                }
            }
        }
    }
}
