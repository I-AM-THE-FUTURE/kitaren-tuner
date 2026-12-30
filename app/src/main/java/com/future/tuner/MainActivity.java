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
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.MotionEvent;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Random;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    // colors
    static int BG = 0xFF0B0D10, CARD = 0xFF181C23, ACC = 0xFFD4A94E, TXT = 0xFFF2EAD8,
            MUT = 0xFF9AA0A6, GREEN = 0xFF2ECC8F, RED = 0xFFF87171, AMBER = 0xFFE8A33D;
    static int LAYER = 0xFF12151A, LINE = 0xFF262C36, BRASS = 0xFFC9A227, CREAM = 0xFFE8DCC0;
    static String themeName = "black";
    static void applyTheme(String t) {
        themeName = t;
        if (t.equals("cream")) { BG=0xFFE9DFC8; CARD=0xFFF4ECDA; LAYER=0xFFDFD2B4; LINE=0xFFC4B28A; TXT=0xFF2A2114; MUT=0xFF6E6046; }
        else if (t.equals("brown")) { BG=0xFF1D130C; CARD=0xFF2E1F14; LAYER=0xFF261910; LINE=0xFF4A3420; TXT=0xFFF2E4CC; MUT=0xFFB89B78; }
        else { BG=0xFF0B0D10; CARD=0xFF181C23; LAYER=0xFF12151A; LINE=0xFF262C36; TXT=0xFFF2EAD8; MUT=0xFF9AA0A6; }
    }
    final Handler ui = new Handler(Looper.getMainLooper());

    TextView status, err, noteBig, centsTxt, hzTxt, targetTxt, a4Txt;
    PitchGraphView graph;
    HeadstockView headstock;
    LinearLayout tunerSec, metroSec, chordSec, exSec, setSec, presetRow, leftCol, rightCol, headRow;
    Button tuningBtn, autoBtn, micBtn, hapBtn;
    boolean autoMode = true;
    int activeString = -1;
    final ArrayDeque<Double> trace = new ArrayDeque<>();
    boolean leftHanded = false, useCustom = false;
    boolean adaptiveLoudness = true;
    volatile int knobInput = Studio.KNOB_DEFAULT_INPUT, knobVolume = Studio.KNOB_DEFAULT_VOLUME, knobTone = Studio.KNOB_DEFAULT_TONE;
    final List<EqView> eqViews = new ArrayList<>();
    final int[] eqSliders = {Studio.EQ_DEFAULT,Studio.EQ_DEFAULT,Studio.EQ_DEFAULT,Studio.EQ_DEFAULT,Studio.EQ_DEFAULT};
    int[] customMidi = {40,45,50,55,59,64};
    TextView customTxt, exTxt, scoreTxt, trainerTxt;
    int exAnswer = -1, exScore = 0, exTotal = 0;
    boolean trainerOn = false;
    final Random rnd = new Random();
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
            new Preset("Drop D", new int[]{26,33,38,43}),
            new Preset("5 струни", new int[]{23,28,33,38,43}),
            new Preset("Половин тон надолу", new int[]{27,32,37,42})};
        if (mode.equals("ukulele")) return new Preset[]{
            new Preset("Стандарт GCEA", new int[]{67,60,64,69}),
            new Preset("D настройка", new int[]{69,62,66,71}),
            new Preset("Баритон DGBE", new int[]{50,55,59,64})};
        if (mode.equals("violin")) return new Preset[]{
            new Preset("Стандарт GDAE", new int[]{55,62,69,76})};
        if (mode.equals("mandolin")) return new Preset[]{
            new Preset("Стандарт GDAE", new int[]{55,62,69,76}),
            new Preset("Open G", new int[]{55,62,67,74})};
        if (mode.equals("chromatic")) return new Preset[]{new Preset("Всички ноти", new int[0])};
        return new Preset[]{
            new Preset("Стандарт", new int[]{40,45,50,55,59,64}),
            new Preset("Drop D", new int[]{38,45,50,55,59,64}),
            new Preset("Половин тон надолу", new int[]{39,44,49,54,58,63}),
            new Preset("DADGAD", new int[]{38,45,50,55,57,62}),
            new Preset("Open G", new int[]{38,43,50,55,59,62}),
            new Preset("Open D", new int[]{38,45,50,54,57,62}),
            new Preset("Open E", new int[]{40,47,52,56,59,64}),
            new Preset("Open A", new int[]{40,45,52,57,61,64}),
            new Preset("Drop C", new int[]{36,43,48,53,57,62}),
            new Preset("Цял тон надолу", new int[]{38,43,48,53,57,62}),
            new Preset("7 струни", new int[]{35,40,45,50,55,59,64})};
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
    GradientDrawable panelBg(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(10)); g.setStroke(1, stroke);
        return g;
    }
    View separator() { View v = new View(this); v.setBackgroundColor(LINE);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 1);
        p.setMargins(0, dp(8), 0, dp(8)); v.setLayoutParams(p); return v; }

    Button btn(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text); b.setTextColor(TXT); b.setTextSize(15);
        b.setBackground(panelBg(CARD, LINE)); b.setAllCaps(false);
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
        b.setBackground(panelBg(on ? 0xFF3A2E14 : CARD, on ? BRASS : LINE));
        b.setTextColor(on ? AMBER : TXT);
    }

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        applyTheme(getSharedPreferences("tuner", MODE_PRIVATE).getString("theme", "black"));
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(BG);
        shell.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(0, in.getInsets(WindowInsets.Type.systemBars()).top,
                    0, in.getInsets(WindowInsets.Type.systemBars()).bottom);
            return in;
        });
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(6), dp(12), dp(12));
        scroll.addView(root);
        shell.addView(scroll);
        setContentView(shell);

        // Studio header: compact title, pilot jewel, thin brass line, grille strip
        LinearLayout hdr = row(); root.addView(hdr);
        PilotView pilot = new PilotView();
        pilot.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
        hdr.addView(pilot);
        TextView title = tv("Китарен тунер", 24, ACC); title.setTypeface(android.graphics.Typeface.create("cursive", android.graphics.Typeface.BOLD)); title.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, dp(34), 1)); hdr.addView(title);
        TextView ver = tv("СТУДИО 2.0", 12, ACC); ver.setLayoutParams(new LinearLayout.LayoutParams(dp(96), dp(34)));
        hdr.addView(ver);
        View brassLine = new View(this); brassLine.setBackgroundColor(BRASS);
        brassLine.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(2))); root.addView(brassLine);
        GrilleView grille = new GrilleView();
        grille.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(26))); root.addView(grille);
        StitchView stitch = new StitchView();
        stitch.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(14))); root.addView(stitch);
        status = tv("Готово", 13, MUT); root.addView(status);
        err = tv("", 13, RED); root.addView(err);

        buildTuner(root);
        buildMetro(root);
        buildChords(root);
        buildExercises(root);
        buildSettings(root);

        LinearLayout tabs = row();
        tabs.setBackgroundColor(LAYER);
        tabs.setPadding(dp(4), dp(4), dp(4), dp(6));
        shell.addView(tabs);
        String[] tabNames = {"🥁\nМетроном", "🎼\nАкорди", "🎯\nТунер", "🎮\nИгри", "⚙\nНастройки"};
        int[] tabOrder = {1, 2, 0, 3, 4};
        for (int i = 0; i < tabNames.length; i++) {
            final int idx = tabOrder[i];
            Button b = btn(tabNames[i], v -> showTab(idx));
            b.setTextSize(12);
            b.setMinHeight(dp(60)); b.setMinimumHeight(dp(60));
            b.getLayoutParams().height = dp(60);
            tabBtns.add(b); tabs.addView(b);
        }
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
        exSec.setVisibility(idx == 3 ? View.VISIBLE : View.GONE);
        setSec.setVisibility(idx == 4 ? View.VISIBLE : View.GONE);
        int[] tabOrder = {1, 2, 0, 3, 4};
        for (int i = 0; i < tabBtns.size() && i < tabOrder.length; i++) {
            boolean on = tabOrder[i] == idx;
            tabBtns.get(i).setBackground(panelBg(on ? 0xFF123528 : LAYER, on ? GREEN : LINE));
            tabBtns.get(i).setTextColor(on ? GREEN : MUT);
        }
    }

    // ---------- Tuner UI (visual layout drawn in own code) ----------
    void buildTuner(LinearLayout root) {
        tunerSec = new LinearLayout(this);
        tunerSec.setOrientation(LinearLayout.VERTICAL);
        root.addView(tunerSec);

        // top: tuning name + AUTO toggle
        LinearLayout top = row(); tunerSec.addView(top);
        tuningBtn = btn("Стандартна ▾", v -> {
            Preset[] ps = presetsFor(mode);
            presetIdx = (presetIdx + 1) % ps.length;
            selectedString = -1; autoMode = true; useCustom = false;
            applyPreset();
            setStatus("Настройка: " + ps[presetIdx].name);
        });
        tuningBtn.setTextSize(17); tuningBtn.setBackground(panelBg(LAYER, BRASS)); tuningBtn.setTextColor(ACC);
        top.addView(tuningBtn);
        autoBtn = btn("AUTO ●", v -> {
            autoMode = !autoMode;
            if (autoMode) selectedString = -1;
            refreshAuto(); refreshStringBtns(autoMode ? activeString : selectedString);
            setStatus(autoMode ? "AUTO: струната се хваща сама" : "Ръчен режим: избери струна отстрани");
        });
        autoBtn.setTextSize(16);
        top.addView(autoBtn);

        LinearLayout modes = row(); tunerSec.addView(modes);
        String[][] md = {{"Китара","guitar"},{"Бас","bass"},{"Укулеле","ukulele"},{"Цигулка","violin"},{"Мандолина","mandolin"},{"Хром.","chromatic"}};
        for (String[] m : md) {
            Button b = btn(m[0], v -> { mode = m[1]; presetIdx = 0; selectedString = -1; autoMode = true; useCustom = false; applyPreset(); });
            b.setTextSize(13);
            modeBtns.add(b); modes.addView(b);
        }
        presetRow = row(); tunerSec.addView(presetRow);

        // pitch graph with cents bubble
        graph = new PitchGraphView();
        graph.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(215)));
        tunerSec.addView(graph);
        centsTxt = tv("Изсвири струна", 17, MUT); tunerSec.addView(centsTxt);
        hzTxt = tv("", 14, MUT); tunerSec.addView(hzTxt);
        targetTxt = tv("", 13, ACC); tunerSec.addView(targetTxt);
        noteBig = tv("—", 1, BG); noteBig.setVisibility(View.GONE); tunerSec.addView(noteBig);

        // headstock with side string buttons
        headRow = row(); tunerSec.addView(headRow);
        leftCol = new LinearLayout(this); leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setLayoutParams(new LinearLayout.LayoutParams(dp(72), -2));
        headRow.addView(leftCol);
        headstock = new HeadstockView();
        headstock.setLayoutParams(new LinearLayout.LayoutParams(0, dp(330), 1));
        headRow.addView(headstock);
        rightCol = new LinearLayout(this); rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setLayoutParams(new LinearLayout.LayoutParams(dp(72), -2));
        headRow.addView(rightCol);
        tunerSec.addView(tv("Цъкни струна отстрани за референтен тон. AUTO хваща най-близката.", 12, MUT));
        tunerSec.addView(separator());
        // Brass control panel (inspired by amp panels, own drawing): ВХОД / СИЛА / ТОН
        LinearLayout brass = row();
        GradientDrawable brassBg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF8A6D1F, 0xFFD9B45B, 0xFFB08D2E});
        brassBg.setCornerRadius(dp(12)); brassBg.setStroke(1, 0xFF6E5514);
        brass.setBackground(brassBg); brass.setPadding(dp(8), dp(8), dp(8), dp(8));
        tunerSec.addView(brass);
        LinearLayout jackCol = new LinearLayout(this); jackCol.setOrientation(LinearLayout.VERTICAL);
        jackCol.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 0.7f));
        JackView jack = new JackView();
        jack.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(76)));
        jack.setOnClickListener(v -> {
            if (recording) { stopMic(); setStatus("Входът е изключен (микрофон пауза)"); }
            else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                startMic(); setStatus("Входът е включен — слушам");
            } else requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
            jack.invalidate();
        });
        jackCol.addView(jack);
        jackCol.addView(tv("INPUT", 12, 0xFF2A1F08));
        brass.addView(jackCol);
        String[] knobNames = {"ВХОД", "СИЛА", "ТОН"};
        int[] knobDefs = {Studio.KNOB_DEFAULT_INPUT, Studio.KNOB_DEFAULT_VOLUME, Studio.KNOB_DEFAULT_TONE};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            KnobView knob = new KnobView(knobDefs[i], v -> {
                if (idx == 0) { knobInput = v; setStatus("ВХОД " + v + " — чувствителност на микрофона"); }
                else if (idx == 1) { knobVolume = v; setStatus("СИЛА " + v + " — сила на референтния тон"); }
                else { knobTone = v; setStatus("ТОН " + v + " — яркост на референтния тон"); }
            });
            knob.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(76)));
            col.addView(knob);
            TextView lab = tv(knobNames[i], 13, 0xFF2A1F08); col.addView(lab);
            brass.addView(col);
        }
        tunerSec.addView(tv("Копчетата: влачи нагоре/надолу · двоен клик = базова стойност", 12, MUT));
        refreshAuto();
    }

    void refreshAuto() {
        if (autoBtn == null) return;
        autoBtn.setText(autoMode ? "AUTO ●" : "AUTO ○");
        autoBtn.setBackground(panelBg(autoMode ? 0xFF123528 : CARD, autoMode ? GREEN : LINE));
        autoBtn.setTextColor(autoMode ? GREEN : MUT);
    }

    void updateA4() { a4Txt.setText(String.format(Locale.US, "A4 = %.0f Hz", a4)); }

    void applyPreset() {
        Preset[] ps = presetsFor(mode);
        if (presetIdx >= ps.length) presetIdx = 0;
        strings = useCustom ? customMidi.clone() : ps[presetIdx].midi;
        String[] md = {"guitar","bass","ukulele","violin","mandolin","chromatic"};
        for (int i = 0; i < modeBtns.size(); i++) styleToggle(modeBtns.get(i), md[i].equals(mode));
        presetRow.removeAllViews(); presetBtns.clear();
        for (int i = 0; i < ps.length; i++) {
            final int idx = i;
            Button b = btn(ps[i].name, v -> { presetIdx = idx; selectedString = -1; useCustom = false; applyPreset(); });
            styleToggle(b, i == presetIdx);
            presetBtns.add(b); presetRow.addView(b);
        }
        // side string buttons around the headstock (own layout)
        leftCol.removeAllViews(); rightCol.removeAllViews(); stringBtns.clear();
        for (int i = 0; i < strings.length; i++) stringBtns.add(null);
        int[][] layout = Pitch.sideLayout(strings.length);
        for (int side = 0; side < 2; side++) {
            LinearLayout col = side == 0 ? leftCol : rightCol;
            for (int idx : layout[side]) {
                Button b = btn(Pitch.noteName(strings[idx]).replaceAll("[0-9]", ""), v -> {
                    autoMode = false; selectedString = idx; activeString = idx;
                    refreshAuto(); refreshStringBtns(idx);
                    headstock.active = idx; headstock.invalidate();
                    playTone(Pitch.hzOfMidi(strings[idx], a4));
                    setStatus("Ръчно: струна " + Pitch.noteName(strings[idx]) + " · референтен тон");
                });
                b.setTextSize(20);
                b.setMinHeight(dp(64)); b.setMinimumHeight(dp(64));
                b.getLayoutParams().height = dp(64);
                b.getLayoutParams().width = -1;
                stringBtns.set(idx, b);
                col.addView(b);
                View spacer = new View(this);
                spacer.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(28)));
                col.addView(spacer);
            }
        }
        headRow.setVisibility(strings.length == 0 ? View.GONE : View.VISIBLE);
        headstock.strings = strings;
        headstock.leftHanded = leftHanded;
        headstock.active = -1;
        headstock.invalidate();
        activeString = -1;
        trace.clear();
        graph.cents = 0; graph.active = false; graph.note = "—"; graph.trace = trace; graph.invalidate();
        if (tuningBtn != null) tuningBtn.setText((useCustom ? "Своя настройка" : ps[presetIdx].name) + " ▾");
        refreshAuto();
        if (strings.length == 0) targetTxt.setText("Хроматичен режим — всяка нота");
        else targetTxt.setText("Настройка: " + (useCustom ? "Своя" : ps[presetIdx].name) + (leftHanded ? " · лява ръка" : ""));
    }

    void refreshStringBtns(int active) {
        for (int i = 0; i < stringBtns.size(); i++) {
            Button b = stringBtns.get(i);
            if (b == null) continue;
            boolean on = i == active;
            b.setBackground(panelBg(on ? CREAM : CARD, on ? BRASS : LINE));
            b.setTextColor(on ? 0xFF1A1408 : TXT);
        }
    }


    // ---------- Exercises / games (own, free) ----------
    void buildExercises(LinearLayout root) {
        exSec = new LinearLayout(this);
        exSec.setOrientation(LinearLayout.VERTICAL);
        root.addView(exSec);
        exSec.addView(tv("🎮 Упражнения за слух", 24, TXT));
        exSec.addView(tv("Чуй акорда и познай кой е. Всичко е безплатно, без акаунт.", 13, MUT));
        exTxt = tv("Натисни „Нов въпрос“", 20, ACC); exSec.addView(exTxt);
        scoreTxt = tv("Резултат: 0 / 0", 16, MUT); exSec.addView(scoreTxt);
        LinearLayout r = row(); exSec.addView(r);
        r.addView(btn("▶ Нов въпрос", v -> newEarQuestion()));
        r.addView(btn("🔁 Чуй пак", v -> {
            if (exAnswer >= 0) playChord(CHORD_FRETS[exAnswer]);
            else setError("Първо натисни „Нов въпрос“.");
        }));
        String[] roots = {"A","B","C","D","E","F","G"};
        for (int i = 0; i < roots.length; i++) {
            LinearLayout rowv = row(); exSec.addView(rowv);
            for (int k = 0; k < 3; k++) {
                final int idx = i * 3 + k;
                rowv.addView(btn(CHORD_NAMES[idx], v -> answerEar(idx)));
            }
        }
        exSec.addView(tv("🎸 Треньор за смяна на акорди", 20, TXT));
        exSec.addView(tv("Акордът се сменя на всеки 4 секунди — свири го, преди да се смени.", 13, MUT));
        trainerTxt = tv("—", 64, GREEN); exSec.addView(trainerTxt);
        LinearLayout tr = row(); exSec.addView(tr);
        tr.addView(btn("▶ Старт треньор", v -> {
            trainerOn = !trainerOn;
            ((Button) v).setText(trainerOn ? "⏸ Стоп треньор" : "▶ Старт треньор");
            if (trainerOn) ui.post(trainerTick);
        }));
        tr.addView(btn("♪ Чуй акорда", v -> {
            String t = trainerTxt.getText().toString();
            for (int i = 0; i < CHORD_NAMES.length; i++)
                if (CHORD_NAMES[i].equals(t)) { playChord(CHORD_FRETS[i]); return; }
            setError("Първо пусни треньора.");
        }));
    }
    final Runnable trainerTick = new Runnable() {
        @Override public void run() {
            if (!trainerOn) return;
            trainerTxt.setText(CHORD_NAMES[rnd.nextInt(CHORD_NAMES.length)]);
            ui.postDelayed(this, 4000);
        }
    };
    void newEarQuestion() {
        exAnswer = rnd.nextInt(CHORD_NAMES.length);
        exTxt.setText("Кой акорд чу?");
        playChord(CHORD_FRETS[exAnswer]);
    }
    void answerEar(int idx) {
        if (exAnswer < 0) { setError("Първо натисни „Нов въпрос“."); return; }
        exTotal++;
        if (idx == exAnswer) { exScore++; exTxt.setText("✓ Браво! Беше " + CHORD_NAMES[exAnswer]); }
        else exTxt.setText("✕ Не — беше " + CHORD_NAMES[exAnswer] + ", ти каза " + CHORD_NAMES[idx]);
        scoreTxt.setText("Резултат: " + exScore + " / " + exTotal);
        exAnswer = -1;
    }

    // ---------- Settings ----------
    void buildSettings(LinearLayout root) {
        setSec = new LinearLayout(this);
        setSec.setOrientation(LinearLayout.VERTICAL);
        root.addView(setSec);
        setSec.addView(tv("⚙ Настройки", 24, TXT));
        setSec.addView(tv("Всичко е безплатно и отключено. Без реклами, без акаунт, офлайн.", 13, MUT));

        LinearLayout a4row = row(); setSec.addView(a4row);
        a4row.addView(btn("A4 −", v -> { a4 = Math.max(430, a4 - 1); updateA4(); }));
        a4Txt = tv("A4 = 440 Hz", 16, TXT);
        a4Txt.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1));
        a4Txt.setGravity(Gravity.CENTER);
        a4row.addView(a4Txt);
        a4row.addView(btn("A4 +", v -> { a4 = Math.min(450, a4 + 1); updateA4(); }));

        LinearLayout ctl = row(); setSec.addView(ctl);
        micBtn = btn("⏸ Пауза на микрофона", v -> {
            if (recording) { stopMic(); ((Button) v).setText("▶ Старт на микрофона"); }
            else if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                startMic(); ((Button) v).setText("⏸ Пауза на микрофона");
            } else requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7);
        });
        ctl.addView(micBtn);
        hapBtn = btn("Вибрация: ВКЛ", v -> {
            hapticOn = !hapticOn;
            ((Button) v).setText("Вибрация: " + (hapticOn ? "ВКЛ" : "ИЗКЛ"));
        });
        ctl.addView(hapBtn);

        LinearLayout lh = row(); setSec.addView(lh);
        lh.addView(btn("✋ Лява ръка: ИЗКЛ", v -> {
            leftHanded = !leftHanded;
            ((Button) v).setText("✋ Лява ръка: " + (leftHanded ? "ВКЛ" : "ИЗКЛ"));
            // flip side columns around headstock
            headRow.removeAllViews();
            if (leftHanded) { headRow.addView(rightCol); headRow.addView(headstock); headRow.addView(leftCol); }
            else { headRow.addView(leftCol); headRow.addView(headstock); headRow.addView(rightCol); }
            applyPreset();
            setStatus(leftHanded ? "Режим за лява ръка" : "Режим за дясна ръка");
        }));
        lh.addView(btn("🎯 Към тунера", v -> showTab(0)));

        setSec.addView(tv("✎ Своя настройка (6 струни)", 18, TXT));
        setSec.addView(tv("Промени всяка струна с −/+ полутон и приложи. Безплатно, както всичко тук.", 13, MUT));
        customTxt = tv("", 16, ACC); setSec.addView(customTxt);
        for (int i = 0; i < 6; i++) {
            final int idx = i;
            LinearLayout r = row(); setSec.addView(r);
            r.addView(btn("Струна " + (6 - i) + " −", v -> { customMidi[idx]--; drawCustom(); }));
            r.addView(btn("Струна " + (6 - i) + " +", v -> { customMidi[idx]++; drawCustom(); }));
        }
        LinearLayout cr = row(); setSec.addView(cr);
        cr.addView(btn("✓ Приложи своята настройка", v -> {
            mode = "guitar"; useCustom = true; selectedString = -1; autoMode = true;
            applyPreset(); showTab(0);
            setStatus("Своя настройка е приложена");
        }));
        cr.addView(btn("⟲ Стандартна", v -> {
            customMidi = new int[]{40,45,50,55,59,64}; drawCustom();
        }));
        drawCustom();
        setSec.addView(separator());
        setSec.addView(tv("Цвят на корпуса", 18, TXT));
        LinearLayout themes = row(); setSec.addView(themes);
        String[][] th = {{"⬛ Черно","black"},{"⬜ Крем","cream"},{"🟫 Кафяво","brown"}};
        for (String[] t : th) {
            Button b = btn(t[0], v -> {
                getSharedPreferences("tuner", MODE_PRIVATE).edit().putString("theme", t[1]).apply();
                applyTheme(t[1]); recreate();
            });
            styleToggle(b, themeName.equals(t[1]));
            themes.addView(b);
        }
        LinearLayout adRow = row(); setSec.addView(adRow);
        ToggleView adToggle = new ToggleView(adaptiveLoudness, on -> {
            adaptiveLoudness = on == 1;
            setStatus("Адаптивна сила: " + (adaptiveLoudness ? "ВКЛ" : "ИЗКЛ"));
        });
        adToggle.setLayoutParams(new LinearLayout.LayoutParams(dp(84), dp(52)));
        adRow.addView(adToggle);
        TextView adLab = tv("Адаптивна сила на тона", 15, TXT);
        adLab.setLayoutParams(new LinearLayout.LayoutParams(0, dp(52), 1));
        adRow.addView(adLab);
        setSec.addView(separator());
        setSec.addView(tv("Еквалайзер на тона", 18, TXT));
        setSec.addView(tv("Златните плъзгачи оформят референтния тон и метронома.", 13, MUT));
        LinearLayout eqRow = row();
        eqRow.setBackground(panelBg(LAYER, LINE)); eqRow.setPadding(dp(8), dp(8), dp(8), dp(8));
        setSec.addView(eqRow);
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            EqView eq = new EqView(eqSliders[i], v -> {
                eqSliders[idx] = v;
                setStatus("EQ " + Studio.EQ_FREQS[idx] + " Hz = " + v);
            });
            eq.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(170))); eqViews.add(eq);
            col.addView(eq);
            String fl = Studio.EQ_FREQS[i] >= 1000
                    ? String.format(Locale.US, "%.2g kHz", Studio.EQ_FREQS[i] / 1000.0)
                    : Studio.EQ_FREQS[i] + " Hz";
            col.addView(tv(fl, 12, MUT));
            eqRow.addView(col);
        }
        LinearLayout eqBtns = row(); setSec.addView(eqBtns);
        eqBtns.addView(btn("⟲ EQ равно", v -> {
            for (int i = 0; i < 5; i++) { eqSliders[i] = Studio.EQ_DEFAULT; eqViews.get(i).value = Studio.EQ_DEFAULT; eqViews.get(i).invalidate(); }
            setStatus("Еквалайзерът е изравнен");
        }));
        eqBtns.addView(btn("♪ Пробвай тон", v -> playTone(Pitch.hzOfMidi(69, a4))));
        setSec.addView(tv("Език: български · Версия 2.0 Студио · GPL-3.0 отворен код", 13, MUT));
    }
    void drawCustom() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < customMidi.length; i++) {
            if (i > 0) sb.append(" · ");
            sb.append(Pitch.noteName(customMidi[i]));
        }
        if (customTxt != null) customTxt.setText(sb.toString());
    }

    // ---------- Metronome UI ----------
    void buildMetro(LinearLayout root) {
        metroSec = new LinearLayout(this);
        metroSec.setOrientation(LinearLayout.VERTICAL);
        root.addView(metroSec);
        flash = new View(this);
        flash.setBackground(panelBg(CARD, LINE));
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
                        ui.postDelayed(() -> flash.setBackground(panelBg(CARD, LINE)), 110);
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
        flash.setBackground(panelBg(CARD, LINE));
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
                        double bright = Studio.toneBrightness(knobTone);
                        double v = Math.sin(2 * Math.PI * freqs[k] * t)
                                + (0.08 + 0.55 * bright) * Math.sin(4 * Math.PI * freqs[k] * t)
                                + (0.02 + 0.30 * bright * bright) * Math.sin(6 * Math.PI * freqs[k] * t);
                        double gain = Studio.toneGain(freqs[k], knobVolume, eqSliders) * (adaptiveLoudness ? 1.6 / Math.sqrt(freqs.length) : 1.0);
                        double mixed = buf[i] / 32768.0 + v * env * 0.35 * gain;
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
                buf[i] = (short) (Math.sin(2 * Math.PI * freq * t) * Math.exp(-60 * t) * 26000 * Math.min(1.2, Studio.toneGain(freq, knobVolume, eqSliders)));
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
                    double hz = Pitch.yin(x, sr, 55, 1400, Studio.noiseGate(knobInput));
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
            graph.cents = 0; graph.active = false; graph.note = "—"; trace.clear(); graph.invalidate();
            headstock.active = -1; headstock.invalidate();
            activeString = -1;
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
        graph.cents = Pitch.clampCents(cents);
        graph.active = true;
        graph.note = targetName.replaceAll("[0-9]", "");
        trace.addLast(Pitch.clampCents(cents));
        while (trace.size() > 60) trace.removeFirst();
        graph.trace = trace;
        graph.invalidate();
        this.activeString = activeString;
        headstock.active = activeString;
        headstock.invalidate();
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
    /** Pitch graph: grid, flat/sharp sides, trace, cents bubble. Own drawing. */
    class PitchGraphView extends View {
        double cents = 0; boolean active = false; String note = "—";
        ArrayDeque<Double> trace = new ArrayDeque<>();
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        PitchGraphView() { super(MainActivity.this); }
        int bubbleColor() {
            switch (Pitch.bubbleState(cents, active)) {
                case 1: return GREEN;
                case 2: return AMBER;
                case 3: return RED;
                default: return MUT;
            }
        }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            float left = dp(18), right = w - dp(18), top = dp(46), bottom = h - dp(34);
            float cx = w / 2f;
            // panel
            p.setStyle(Paint.Style.FILL); p.setColor(LAYER);
            c.drawRoundRect(new RectF(0, 0, w, h), dp(14), dp(14), p);
            // grid
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(LINE);
            for (int i = 0; i <= 10; i++) {
                float x = left + (right - left) * i / 10f;
                c.drawLine(x, top, x, bottom, p);
            }
            for (int i = 0; i <= 4; i++) {
                float y = top + (bottom - top) * i / 4f;
                c.drawLine(left, y, right, y, p);
            }
            // green side bars
            p.setStyle(Paint.Style.FILL); p.setColor(GREEN);
            c.drawRect(left - dp(8), top + dp(18), left - dp(2), bottom - dp(18), p);
            c.drawRect(right + dp(2), top + dp(18), right + dp(8), bottom - dp(18), p);
            // flat / sharp
            p.setColor(MUT); p.setTextSize(dp(20)); p.setTextAlign(Paint.Align.CENTER);
            c.drawText("♭", left + dp(16), bottom - dp(8), p);
            c.drawText("♯", right - dp(16), bottom - dp(8), p);
            // center line
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(0xFFF87171);
            c.drawLine(cx, top, cx, bottom, p);
            // trace
            if (trace.size() > 1) {
                p.setStrokeWidth(dp(3)); p.setColor(ACC);
                Path path = new Path();
                int i = 0;
                for (double v : trace) {
                    float x = cx + (float) (v / 50.0) * (right - cx);
                    float y = bottom - (bottom - top) * i / Math.max(1, trace.size() - 1);
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                    i++;
                }
                c.drawPath(path, p);
            }
            // bubble
            float bx = cx + (float) (Pitch.clampCents(cents) / 50.0) * (right - cx) * 0.82f;
            float by = dp(34), br = dp(27);
            p.setStyle(Paint.Style.FILL); p.setColor(bubbleColor());
            c.drawCircle(bx, by, br, p);
            Path tail = new Path();
            tail.moveTo(bx - dp(8), by + br - dp(4));
            tail.lineTo(bx + dp(8), by + br - dp(4));
            tail.lineTo(bx, by + br + dp(14));
            tail.close();
            c.drawPath(tail, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setColor(Color.WHITE);
            c.drawCircle(bx, by, br, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF111827);
            p.setTextSize(dp(19)); p.setFakeBoldText(true);
            String label = active ? String.format(Locale.US, "%+.0f", cents) : "—";
            c.drawText(label, bx, by + dp(7), p);
            p.setFakeBoldText(false);
            // note under bubble
            p.setColor(active ? TXT : MUT); p.setTextSize(dp(26)); p.setFakeBoldText(true);
            c.drawText(note, cx, h - dp(6), p);
            p.setFakeBoldText(false);
        }
    }

    /** Guitar headstock drawn in code: wood shape, pegs, strings, active pin. */
    class HeadstockView extends View {
        int[] strings = new int[0];
        int active = -1;
        boolean leftHanded = false;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        HeadstockView() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (strings.length == 0) return;
            float cx = w / 2f;
            float topY = dp(18), nutY = h - dp(58);
            float headW = Math.min(w * 0.72f, dp(190));
            // headstock wood shape (own stylised drawing)
            Path head = new Path();
            head.moveTo(cx - headW * 0.34f, nutY);
            head.lineTo(cx - headW * 0.5f, topY + dp(46));
            head.quadTo(cx - headW * 0.5f, topY, cx, topY);
            head.quadTo(cx + headW * 0.5f, topY, cx + headW * 0.5f, topY + dp(46));
            head.lineTo(cx + headW * 0.34f, nutY);
            head.close();
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF241A12);
            c.drawPath(head, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(CREAM);
            c.drawPath(head, p);
            // wood grain
            p.setStrokeWidth(1); p.setColor(0xFF3A2A1A);
            for (int i = -2; i <= 2; i++)
                c.drawLine(cx + i * dp(18), topY + dp(16), cx + i * dp(13), nutY - dp(8), p);
            // fretboard below nut
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF2A1A12);
            c.drawRect(cx - headW * 0.34f, nutY, cx + headW * 0.34f, h, p);
            p.setColor(0xFFF5EFE6);
            c.drawRect(cx - headW * 0.36f, nutY - dp(4), cx + headW * 0.36f, nutY + dp(3), p);

            int n = strings.length;
            int[][] layout = Pitch.sideLayout(n);
            // peg positions: left column top->bottom, right column top->bottom
            float[] pegX = new float[n], pegY = new float[n];
            float[] nutX = new float[n];
            for (int i = 0; i < n; i++)
                nutX[i] = cx - headW * 0.28f + headW * 0.56f * (n == 1 ? 0.5f : (float) i / (n - 1));
            if (leftHanded) for (int i = 0; i < n; i++) nutX[i] = 2 * cx - nutX[i];
            for (int side = 0; side < 2; side++) {
                int[] col = layout[side];
                for (int r = 0; r < col.length; r++) {
                    int idx = col[r];
                    float x = cx + (side == 0 ? -1 : 1) * headW * 0.30f;
                    if (leftHanded) x = 2 * cx - x;
                    pegX[idx] = x;
                    pegY[idx] = topY + dp(52) + r * ((nutY - topY - dp(90)) / Math.max(1, col.length - 1 == 0 ? 1 : col.length - 1));
                    if (col.length == 1) pegY[idx] = (topY + nutY) / 2f;
                }
            }
            // strings peg -> nut -> bottom
            for (int i = 0; i < n; i++) {
                boolean on = i == active;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(on ? dp(4) : dp(2));
                p.setColor(on ? GREEN : 0xFFD8CDB2);
                c.drawLine(pegX[i], pegY[i], nutX[i], nutY, p);
                c.drawLine(nutX[i], nutY, nutX[i], h, p);
            }
            // pegs
            for (int i = 0; i < n; i++) {
                boolean on = i == active;
                p.setStyle(Paint.Style.FILL);
                p.setColor(on ? GREEN : BRASS);
                c.drawCircle(pegX[i], pegY[i], dp(on ? 13 : 11), p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(0xFF5B6472);
                c.drawCircle(pegX[i], pegY[i], dp(on ? 13 : 11), p);
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF374151);
                c.drawCircle(pegX[i], pegY[i], dp(4), p);
            }
            // active note pin at nut
            if (active >= 0 && active < n) {
                float px = nutX[active], py = nutY + dp(26);
                p.setStyle(Paint.Style.FILL); p.setColor(GREEN);
                c.drawCircle(px, py, dp(17), p);
                Path tail = new Path();
                tail.moveTo(px - dp(7), py - dp(12));
                tail.lineTo(px + dp(7), py - dp(12));
                tail.lineTo(px, py - dp(26));
                tail.close(); c.drawPath(tail, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(Color.WHITE);
                c.drawCircle(px, py, dp(17), p);
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF111827);
                p.setTextSize(dp(16)); p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
                c.drawText(Pitch.noteName(strings[active]).replaceAll("[0-9]", ""), px, py + dp(6), p);
                p.setFakeBoldText(false);
            }
        }
    }


    interface ValueListener { void onValue(int v); }

    /** Pilot jewel light. */
    class PilotView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        PilotView() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth()/2f, cy = getHeight()/2f;
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF3A2E14);
            c.drawCircle(cx, cy, dp(11), p);
            p.setColor(0xFFD92323); c.drawCircle(cx, cy, dp(7), p);
            p.setColor(0xFFFFB3A7); c.drawCircle(cx-dp(2), cy-dp(2), dp(2), p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(BRASS);
            c.drawCircle(cx, cy, dp(11), p);
        }
    }
    /** Grille-cloth texture strip, drawn in code. */
    class GrilleView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        GrilleView() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas c) {
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF17130E);
            c.drawRect(0, 0, getWidth(), getHeight(), p);
            p.setStrokeWidth(1);
            for (int x = 0; x < getWidth(); x += dp(5)) {
                p.setColor((x / dp(5)) % 2 == 0 ? 0xFF2E2618 : 0xFF211B11);
                c.drawLine(x, 0, x + dp(6), getHeight(), p);
            }
            p.setColor(CREAM); c.drawRect(0, getHeight()-dp(2), getWidth(), getHeight(), p);
        }
    }
    /** Round gold knob: drag vertically, double-tap resets. */
    class KnobView extends View {
        int value; final int defValue; final ValueListener listener;
        float downY; int downValue; long lastTap = 0;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        KnobView(int def, ValueListener l) { super(MainActivity.this); value = def; defValue = def; listener = l; }
        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN: {
                    long now = System.currentTimeMillis();
                    if (now - lastTap < 350) { value = defValue; listener.onValue(value); invalidate(); }
                    lastTap = now; downY = e.getY(); downValue = value;
                    return true;
                }
                case MotionEvent.ACTION_MOVE:
                    value = Studio.knobFromDrag(downValue, e.getY() - downY, getResources().getDisplayMetrics().density);
                    listener.onValue(value); invalidate(); return true;
                default: return true;
            }
        }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth()/2f, cy = getHeight()/2f - dp(6), r = dp(27);
            // tick arc
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2));
            for (int i = 0; i <= 10; i++) {
                double a = Math.toRadians(-135 + i * 27 - 90);
                p.setColor(i * 10 <= value ? 0xFF2A1F08 : 0xFF7A621F);
                c.drawLine(cx + (float)Math.cos(a)*(r+dp(4)), cy + (float)Math.sin(a)*(r+dp(4)),
                           cx + (float)Math.cos(a)*(r+dp(9)), cy + (float)Math.sin(a)*(r+dp(9)), p);
            }
            // numbered scale 0..10
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF2A1F08);
            p.setTextSize(dp(9)); p.setTextAlign(Paint.Align.CENTER);
            for (int i = 0; i <= 10; i += 2) {
                double a2 = Math.toRadians(-135 + i * 27 - 90);
                c.drawText(String.valueOf(i), cx + (float)Math.cos(a2)*(r+dp(16)), cy + (float)Math.sin(a2)*(r+dp(16)) + dp(3), p);
            }
            p.setColor(0xFF1C1C1E);
            c.drawCircle(cx, cy, r, p);
            // knurling
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(0xFF8A6D1F);
            for (int i = 0; i < 36; i++) {
                double a2 = Math.toRadians(i * 10);
                c.drawLine(cx + (float)Math.cos(a2)*(r-dp(6)), cy + (float)Math.sin(a2)*(r-dp(6)),
                           cx + (float)Math.cos(a2)*r, cy + (float)Math.sin(a2)*r, p);
            }
            p.setColor(0xFFD9B45B); c.drawCircle(cx, cy, r - dp(7), p);
            p.setColor(0xFFB08D2E); c.drawCircle(cx, cy, r - dp(13), p);
            double a = Math.toRadians(Studio.knobAngle(value) - 90);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setColor(0xFF1A1408);
            c.drawLine(cx, cy, cx + (float)Math.cos(a)*(r-dp(9)), cy + (float)Math.sin(a)*(r-dp(9)), p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF2A1F08);
            p.setTextSize(dp(13)); p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
            c.drawText(String.valueOf(value), cx, getHeight() - dp(2), p);
            p.setFakeBoldText(false);
        }
    }
    /** Gold vertical EQ slider. */
    class EqView extends View {
        int value; final ValueListener listener;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        EqView(int def, ValueListener l) { super(MainActivity.this); value = def; listener = l; }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE) {
                value = Studio.eqFromY(e.getY(), dp(14), getHeight() - dp(22));
                listener.onValue(value); invalidate(); return true;
            }
            return true;
        }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth()/2f, top = dp(14), bottom = getHeight() - dp(22);
            float y = bottom - (bottom - top) * value / 100f;
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(0xFF3A414D);
            c.drawLine(cx, top, cx, bottom, p);
            p.setStrokeWidth(dp(3)); p.setColor(BRASS);
            c.drawLine(cx, y, cx, bottom, p);
            p.setStyle(Paint.Style.FILL); p.setColor(CREAM);
            c.drawRoundRect(new RectF(cx-dp(15), y-dp(5), cx+dp(15), y+dp(5)), dp(3), dp(3), p);
            p.setColor(MUT); p.setTextSize(dp(12)); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(String.valueOf(value), cx, getHeight() - dp(4), p);
        }
    }


    /** Stitched leather divider. */
    class StitchView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        StitchView() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas c) {
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF241A12);
            c.drawRect(0, dp(2), getWidth(), getHeight()-dp(2), p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(CREAM);
            p.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(7), dp(5)}, 0));
            c.drawLine(dp(6), getHeight()/2f, getWidth()-dp(6), getHeight()/2f, p);
            p.setPathEffect(null);
            // brass rivets
            p.setStyle(Paint.Style.FILL); p.setColor(BRASS);
            c.drawCircle(dp(10), getHeight()/2f, dp(3), p);
            c.drawCircle(getWidth()-dp(10), getHeight()/2f, dp(3), p);
        }
    }
    /** Metal toggle switch. */
    class ToggleView extends View {
        boolean on; final ValueListener listener;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        ToggleView(boolean def, ValueListener l) { super(MainActivity.this); on = def; listener = l; }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                on = !on; listener.onValue(on ? 1 : 0); invalidate(); return true;
            }
            return true;
        }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth()/2f, cy = getHeight()/2f;
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF111214);
            c.drawRoundRect(new RectF(cx-dp(30), cy-dp(15), cx+dp(30), cy+dp(15)), dp(15), dp(15), p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1); p.setColor(BRASS);
            c.drawRoundRect(new RectF(cx-dp(30), cy-dp(15), cx+dp(30), cy+dp(15)), dp(15), dp(15), p);
            p.setStyle(Paint.Style.FILL); p.setColor(on ? GREEN : 0xFF6B7280);
            c.drawCircle(cx + (on ? dp(15) : -dp(15)), cy, dp(12), p);
            p.setColor(0xFF111214); p.setTextSize(dp(10)); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(on ? "I" : "O", cx + (on ? dp(15) : -dp(15)), cy + dp(4), p);
        }
    }
    /** Input jack ring; tap toggles microphone input. */
    class JackView extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        JackView() { super(MainActivity.this); }
        @Override protected void onDraw(Canvas c) {
            float cx = getWidth()/2f, cy = getHeight()/2f - dp(6);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFF111214);
            c.drawCircle(cx, cy, dp(24), p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setColor(0xFFD9D9D9);
            c.drawCircle(cx, cy, dp(20), p);
            p.setStrokeWidth(dp(2)); p.setColor(BRASS);
            c.drawCircle(cx, cy, dp(14), p);
            p.setStyle(Paint.Style.FILL); p.setColor(recording ? GREEN : 0xFF374151);
            c.drawCircle(cx, cy, dp(7), p);
            p.setColor(0xFF2A1F08); p.setTextSize(dp(11)); p.setTextAlign(Paint.Align.CENTER);
            c.drawText(recording ? "ON" : "OFF", cx, getHeight() - dp(2), p);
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
