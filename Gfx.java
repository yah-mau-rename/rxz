package com.rxz.record;

public class Gfx {
    // Grafik hanya untuk Free Fire dan FF MAX (perintah asli tidak diubah).
    // Saat reset, sisa pemantau resolusi versi lama ikut dibersihkan.
    static final String CLEAN = "; p=$(cat /data/local/tmp/rxz_wm 2>/dev/null); "
        + "[ -n \"$p\" ] && grep -q rxz_wm /proc/$p/cmdline 2>/dev/null && kill $p; rm -f /data/local/tmp/rxz_wm; "
        + "if [ -f /data/local/tmp/rxz_asli ]; then sh /data/local/tmp/rxz_asli; rm -f /data/local/tmp/rxz_asli; fi";

    public static String fix(String cmd) {
        return cmd.contains("cmd game reset") ? cmd + CLEAN : cmd;
    }
}
