package com.rxz.record;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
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

    public static String fix(String cmd) {
        List<String> a = apps();
        android.util.Log.i("RXZ", "grafik untuk: " + a);
        if (a.isEmpty()) return cmd;
        return cmd
            .replace("com.dts.freefireth com.dts.freefiremax", String.join(" ", a))
            .replace("com.dts.freefireth,com.dts.freefiremax", String.join(",", a))
            .replace("angle,angle", String.join(",", Collections.nCopies(a.size(), "angle")));
    }
}
