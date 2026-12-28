package com.rxz.record;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

// Pola GERAKAN lampu tambahan di luar warna solid yang sudah ada di Vx (RGB/Biru/Merah/dst).
// Kalau warna yang sedang dipilih bukan RGB, pola ini memakai warna itu sebagai dasar
// (terang/redupnya saja yang berubah, bukan huenya), jadi "pure" sesuai warna pilihan.
public class Gerak {
    static final String[] NAME = {"TANPA GERAKAN", "GELOMBANG", "NAPAS", "RIAK"};

    static int mode(Context c) {
        return c.getSharedPreferences("rxz_vx", 0).getInt("gerak", 0);
    }

    // Kembalikan -1 kalau tidak ada pola aktif (Vx dipersilakan pakai warna biasa).
    static int color(Context c, float keyX, float boardW, boolean down) {
        int m = mode(c);
        if (m == 0) return -1;
        int glowIdx = c.getSharedPreferences("rxz_vx", 0).getInt("glow", 0);
        boolean rainbow = glowIdx == 0;
        int base = rainbow ? 0 : Vx.GLOW[glowIdx];
        long t = android.os.SystemClock.uptimeMillis();
        switch (m) {
            case 1: { // GELOMBANG: terang/warna berjalan dari kiri ke kanan
                float phase = (float) ((keyX / Math.max(1f, boardW)) * 360f - (t / 8.0 % 360));
                float wave = (float) (0.5 + 0.5 * Math.sin(Math.toRadians(phase)));
                return rainbow ? hsv(((phase % 360) + 360) % 360) : shade(base, .5f + .5f * wave);
            }
            case 2: { // NAPAS: seluruh papan meredup-terang pelan bersamaan
                float b = (float) (0.35 + 0.65 * (0.5 + 0.5 * Math.sin(t / 900.0)));
                return rainbow ? hsv((t / 20) % 360) : shade(base, b);
            }
            case 3: { // RIAK: terang saat ditekan, meredup pelan sesudahnya
                float b = down ? 1f : .3f;
                return rainbow ? hsv((t / 20) % 360) : shade(base, b);
            }
            default: return -1;
        }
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

        LinearLayout grid = new LinearLayout(c);
        TextView[] b = new TextView[NAME.length];
        for (int i = 0; i < NAME.length; i++) {
            final int n = i;
            b[i] = new TextView(c);
            b[i].setText(NAME[i]);
            b[i].setTextSize(11);
            b[i].setTypeface(null, Typeface.BOLD);
            b[i].setGravity(Gravity.CENTER);
            b[i].setPadding(Vx.dp(4), Vx.dp(10), Vx.dp(4), Vx.dp(10));
            b[i].setOnClickListener(v -> {
                c.getSharedPreferences("rxz_vx", 0).edit().putInt("gerak", n).apply();
                paint(b, c);
                Vx.ensureGlowTick();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(Vx.dp(3), 0, Vx.dp(3), Vx.dp(6));
            grid.addView(b[i], p);
        }
        paint(b, c);
        parent.addView(grid, new LinearLayout.LayoutParams(-1, -2));
    }

    static void paint(TextView[] b, Context c) {
        int on = mode(c);
        for (int i = 0; i < b.length; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(Vx.dp(14));
            g.setColor(i == on ? 0xffffffff : 0x33ffffff);
            g.setStroke(Vx.dp(1), 0xffffffff);
            b[i].setBackground(g);
            b[i].setTextColor(i == on ? 0xff4745c8 : 0xffffffff);
        }
    }
}
