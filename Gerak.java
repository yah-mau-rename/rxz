package com.rxz.record;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

// 13 pola GERAKAN lampu + "TANPA GERAKAN" (14 total). Kalau warna yang sedang dipilih di Vx
// bukan RGB, pola ini memakai warna itu sebagai dasar (cuma terang/redupnya yang berubah,
// bukan huenya) supaya tetap "pure" sesuai warna pilihan; kalau RGB, pola ikut berputar warna.
public class Gerak {
    static final String[] NAME = {
        "TANPA GERAKAN",
        "GELOMBANG 1", "GELOMBANG 2", "GELOMBANG 3",
        "GELOMBANG BALIK 1", "GELOMBANG BALIK 2", "GELOMBANG BALIK 3",
        "NAPAS 1", "NAPAS 2", "NAPAS 3",
        "RIAK 1", "RIAK 2", "RIAK 3",
        "KEDIP ACAK"
    };

    static int mode(Context c) {
        return c.getSharedPreferences("rxz_vx", 0).getInt("gerak", 0);
    }

    // Kembalikan -1 kalau tidak ada pola aktif (Vx dipersilakan pakai warna biasa).
    // SEMUA tombol (dan ketiga keyboard sekaligus) menyala SAMA PERSIS di saat yang sama,
    // seperti video referensi -- kecuali KEDIP ACAK yang memang per-tombol.
    static int color(Context c, int code, float keyX, float boardW, boolean down) {
        int m = mode(c);
        if (m == 0) return -1;
        int glowIdx = c.getSharedPreferences("rxz_vx", 0).getInt("glow", 0);
        boolean rainbow = glowIdx == 0;
        int base = rainbow ? 0 : Vx.GLOW[glowIdx];
        long t = android.os.SystemClock.uptimeMillis();

        if (m >= 1 && m <= 6) { // GELOMBANG/BALIK 1-3: seluruh papan berdenyut bareng, beda kecepatan
            int speed = ((m - 1) % 3 + 1) * 500; // makin besar nomor, makin cepat
            boolean reverse = m > 3;
            double ang = (t % speed) / (double) speed * 2 * Math.PI * (reverse ? -1 : 1);
            float wave = (float) (0.5 + 0.5 * Math.sin(ang));
            return rainbow ? hsv((t / (speed / 360.0)) % 360) : shade(base, .4f + .6f * wave);
        }
        if (m >= 7 && m <= 9) { // NAPAS 1-3, makin besar nomor makin cepat
            int speed = (int) (1400 / ((m - 7) + 1));
            float b = (float) (0.3 + 0.7 * (0.5 + 0.5 * Math.sin(t / (double) speed * Math.PI)));
            return rainbow ? hsv((t / 20) % 360) : shade(base, b);
        }
        if (m >= 10 && m <= 12) { // RIAK 1-3: seluruh papan terang bareng saat ADA tombol ditekan
            float idle = 0.45f - (m - 10) * 0.15f; // RIAK 1 paling terang saat idle, RIAK 3 paling gelap
            boolean anyDown = false;
            for (boolean k : Vx.last) if (k) { anyDown = true; break; }
            float b = anyDown ? 1f : idle;
            return rainbow ? hsv((t / 20) % 360) : shade(base, b);
        }
        if (m == 13) { // KEDIP ACAK: satu-satunya mode yang beda tiap tombol
            long seed = code * 2654435761L;
            float phase = ((seed + t) % 1000) / 1000f;
            float b = phase < .5f ? phase * 2f : (1f - phase) * 2f;
            return rainbow ? hsv((seed + t / 10) % 360) : shade(base, .25f + .75f * b);
        }
        return -1;
    }

    static int hsv(float hue) { return Color.HSVToColor(new float[]{((hue % 360) + 360) % 360, .85f, 1f}); }

    static int shade(int color, float v) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hsv[2] = Math.max(0f, Math.min(1f, v));
        hsv[1] = Math.max(hsv[1], .6f);
        return Color.HSVToColor(hsv);
    }

    static void menu(Context c, LinearLayout parent) {
        TextView title = new TextView(c);
        title.setText("GERAKAN LAMPU");
        title.setTextColor(0xffffffff);
        title.setTextSize(19);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, Vx.dp(14), 0, Vx.dp(10));
        parent.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView[] b = new TextView[NAME.length];
        LinearLayout row = null;
        for (int i = 0; i < NAME.length; i++) {
            if (i % 4 == 0) {
                row = new LinearLayout(c);
                parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            final int n = i;
            b[i] = new TextView(c);
            b[i].setText(NAME[i]);
            b[i].setTextSize(10);
            b[i].setTypeface(null, Typeface.BOLD);
            b[i].setGravity(Gravity.CENTER);
            b[i].setPadding(Vx.dp(3), Vx.dp(9), Vx.dp(3), Vx.dp(9));
            b[i].setOnClickListener(v -> {
                c.getSharedPreferences("rxz_vx", 0).edit().putInt("gerak", n).apply();
                paint(b, c);
                Vx.ensureGlowTick();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(Vx.dp(3), 0, Vx.dp(3), Vx.dp(6));
            row.addView(b[i], p);
        }
        paint(b, c);
    }

    static void paint(TextView[] b, Context c) {
        int on = mode(c);
        for (int i = 0; i < b.length; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(Vx.dp(12));
            g.setColor(i == on ? 0xffffffff : 0x33ffffff);
            g.setStroke(Vx.dp(1), 0xffffffff);
            b[i].setBackground(g);
            b[i].setTextColor(i == on ? 0xff4745c8 : 0xffffffff);
        }
    }
}
