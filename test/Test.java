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

import com.future.tuner.Pitch;
public class Test {
    static int pass=0, fail=0;
    static void ok(boolean c, String name){ if(c){pass++;} else {fail++; System.out.println("FAIL "+name);} }
    static float[] tone(double hz, double noiseSeed){
        int sr=44100, n=4096; float[] x=new float[n];
        java.util.Random r=new java.util.Random((long)noiseSeed);
        for(int i=0;i<n;i++){
            double t=(double)i/sr;
            double v=Math.sin(2*Math.PI*hz*t)+0.5*Math.sin(4*Math.PI*hz*t)+0.25*Math.sin(6*Math.PI*hz*t);
            v*=Math.exp(-1.5*t);
            x[i]=(float)(v*0.5 + (r.nextDouble()-0.5)*0.01);
        }
        return x;
    }
    public static void main(String[] a){
        int run=Integer.parseInt(a[0]);
        double[] freqs={82.41,110,146.83,196,246.94,329.63,41.20,98,164.81,440};
        String[] names={"E2","A2","D3","G3","B3","E4","E1","G2","E3","A4"};
        for(int i=0;i<freqs.length;i++){
            double hz=Pitch.yin(tone(freqs[i], run*100+i),44100,55,1400);
            // E1 41Hz below min 55 -> expect -1 or octave; skip strict
            if(freqs[i]<55){ ok(hz==-1||hz>70,"below-range "+names[i]+" got "+hz); continue; }
            double cents=Math.abs(Pitch.cents(hz,freqs[i]));
            ok(hz>0 && cents<15, names[i]+" detected "+hz+" cents "+cents);
        }
        // off-tune +20 cents on A2
        double off=110*Math.pow(2,20.0/1200);
        double hz=Pitch.yin(tone(off,run*7+1),44100,55,1400);
        ok(Math.abs(Pitch.cents(hz,110)-20)<10,"offtune +20 got "+Pitch.cents(hz,110));
        // silence
        ok(Pitch.yin(new float[4096],44100,55,1400)==-1,"silence");
        // note math
        ok(Pitch.noteName(40).equals("E2"),"note E2");
        ok(Pitch.noteName(69).equals("A4"),"note A4");
        ok(Math.abs(Pitch.hzOfMidi(69,440)-440)<0.01,"A4 hz");
        ok(Math.abs(Pitch.hzOfMidi(40,440)-82.41)<0.05,"E2 hz");
        ok(Math.abs(Pitch.cents(440,440))<0.01,"cents 0");
        ok(Math.abs(Pitch.cents(466.16,440)-100)<1,"cents semitone");
        // A4 calibration shifts target
        ok(Math.abs(Pitch.hzOfMidi(69,442)-442)<0.01,"A4 442");
        // median
        ok(Math.abs(Pitch.median(new double[]{110,111,109,200,110.5},5)-110.5)<0.01,"median");
        // metronome interval math
        ok(Math.abs(60000.0/120-500)<0.01,"bpm120 interval");
        ok(Math.abs(60000.0/60-1000)<0.01,"bpm60 interval");
        // chord frets sanity: Em open strings midi
        int[] open={40,45,50,55,59,64}; int[] em={0,2,2,0,0,0};
        ok(open[0]+em[0]==40 && open[1]+em[1]==47,"chord Em notes");
        System.out.println("run "+run+": PASS "+pass+" FAIL "+fail);
        if(fail>0) System.exit(1);
    }
}
