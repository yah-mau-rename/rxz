package com.rxz.record;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.display.DisplayManager;
import android.util.DisplayMetrics;
import android.view.Display;
import java.util.*;

public class Gfx {
    static Set<String> read(SharedPreferences p) {
        try { return p.getStringSet("AppList", null); } catch (Exception e) { return null; }
    }

    static List<String> apps() {
        Set<String> set = null;
        try {
            Object kv = Class.forName("com.tencent.mmkv.MMKV").getMethod("z0", String.class).invoke(null, "MainApplication");
            set = read((SharedPreferences) kv);
        } catch (Exception e) { android.util.Log.e("RXZ", "mmkv", e); }
        if (set == null) {
            try {
                Application app = (Application) Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication").invoke(null);
                set = read(app.getSharedPreferences("MainApplication", Context.MODE_PRIVATE));
            } catch (Exception e) { android.util.Log.e("RXZ", "prefs", e); }
        }
        List<String> out = new ArrayList<>();
        if (set != null)
            for (String s : set)
                if (s.matches("[A-Za-z0-9_.]+")) out.add(s);
        return out;
    }

    static Application app() throws Exception {
        return (Application) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
    }

    // Turunkan resolusi hanya selagi game terdaftar ada di depan
    static final String STOP = "; p=$(cat /data/local/tmp/rxz_wm 2>/dev/null); "
        + "[ -n \"$p\" ] && grep -q rxz_wm /proc/$p/cmdline 2>/dev/null && kill $p; "
        + "rm -f /data/local/tmp/rxz_wm; wm size reset; wm density reset";

    static String watch(String size) {
        List<String> a = apps();
        if (a.isEmpty()) { a.add("com.dts.freefireth"); a.add("com.dts.freefiremax"); }
        StringBuilder match = new StringBuilder();
        for (String p : a) match.append(match.length() > 0 ? "|" : "").append("*\\ ").append(p).append("/*");
        return STOP + "; ( on=0; while true; do "
            + "t=$(dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity'); "
            + "case \"$t\" in " + match + ") n=1;; *) n=0;; esac; "
            + "if [ $n != $on ]; then if [ $n = 1 ]; then " + size + "; else wm size reset; wm density reset; fi; on=$n; fi; "
            + "sleep 2; done ) >/dev/null 2>&1 & echo $! > /data/local/tmp/rxz_wm";
    }

    static String screen(String cmd) {
        if (cmd.contains("cmd game reset")) return STOP;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("--downscale (0\\.\\d+)").matcher(cmd);
        if (!m.find()) return "";
        float f = Math.max(0.5f, Float.parseFloat(m.group(1)));
        try {
            DisplayManager dm = (DisplayManager) app().getSystemService(Context.DISPLAY_SERVICE);
            Display.Mode mode = dm.getDisplay(0).getMode();
            int w = Math.round(mode.getPhysicalWidth() * f / 2) * 2;
            int h = Math.round(mode.getPhysicalHeight() * f / 2) * 2;
            int d = Math.round(DisplayMetrics.DENSITY_DEVICE_STABLE * f);
            return watch("wm size " + w + "x" + h + "; wm density " + d);
        } catch (Exception e) {
            android.util.Log.e("RXZ", "layar", e);
            return "";
        }
    }

    public static String fix(String cmd) {
        return packages(cmd) + screen(cmd);
    }

    static String packages(String cmd) {
        List<String> a = apps();
        android.util.Log.i("RXZ", "grafik untuk: " + a);
        if (a.isEmpty()) return cmd;
        return cmd
            .replace("com.dts.freefireth com.dts.freefiremax", String.join(" ", a))
            .replace("com.dts.freefireth,com.dts.freefiremax", String.join(",", a))
            .replace("angle,angle", String.join(",", Collections.nCopies(a.size(), "angle")));
    }
}
