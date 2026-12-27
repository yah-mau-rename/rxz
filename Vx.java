package com.rxz.record;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.util.Base64;
import android.view.*;
import android.widget.*;

public class Vx {
    static Context ctx;
    static SharedPreferences pref;
    static Board board;
    static WindowManager.LayoutParams lp;
    static boolean[] keys, last = new boolean[256];
    static AudioTrack[] tracks;
    static int sw = -1, next;
    static boolean edit, running;
    static final Handler h = new Handler(Looper.getMainLooper());

    static void menu(Context c, LinearLayout parent) {
        ctx = c.getApplicationContext();
        pref = ctx.getSharedPreferences("rxz_vx", 0);
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        add(c, row, "VORTEX MONO V2", 0, () -> board != null, () -> show(board == null));
        add(c, row, "EDITOR", 28, () -> edit, () -> setEdit(!edit));
        add(c, row, "HITAM", 28, () -> pref.getBoolean("black", false), () -> {
            pref.edit().putBoolean("black", !pref.getBoolean("black", false)).apply();
            if (board != null) board.invalidate();
        });
        parent.addView(row);

        TextView title = new TextView(c);
        title.setText("KEYBOARD SOUND");
        title.setTextColor(0xffffffff);
        title.setTextSize(19);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(12), 0, dp(10));
        parent.addView(title, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout keysRow = new LinearLayout(c);
        TextView[] b = new TextView[Snd.NAMES.length];
        for (int i = 0; i < b.length; i++) {
            final int n = i;
            b[i] = new TextView(c);
            b[i].setText(Snd.NAMES[i] + "\nSWITCH");
            b[i].setTextSize(13);
            b[i].setTypeface(null, Typeface.BOLD);
            b[i].setGravity(Gravity.CENTER);
            b[i].setPadding(0, dp(10), 0, dp(10));
            b[i].setOnTouchListener((v, e) -> { // efek tekan
                int act = e.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN) { v.setScaleX(.9f); v.setScaleY(.9f); v.setTranslationY(dp(3)); v.setAlpha(.75f); }
                if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) { v.setScaleX(1); v.setScaleY(1); v.setTranslationY(0); v.setAlpha(1); }
                return false;
            });
            b[i].setOnClickListener(v -> { // ketuk lagi untuk mematikan
                int pick = pref.getInt("sw", -1) == n ? -1 : n;
                pref.edit().putInt("sw", pick).apply();
                load(pick);
                if (pick >= 0) listen();
                play();
                paint(b);
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(dp(3), 0, dp(3), dp(6));
            keysRow.addView(b[i], p);
        }
        paint(b);
        parent.addView(keysRow, new LinearLayout.LayoutParams(-1, -2));
        TextView status = new TextView(c);
        status.setTextColor(0xccffffff);
        status.setTextSize(12);
        status.setGravity(Gravity.CENTER);
        parent.addView(status, new LinearLayout.LayoutParams(-1, -2));
        h.post(new Runnable() {
            public void run() {
                status.setText("Pembaca: " + readers + " | Tombol diterima: " + got);
                if (status.isAttachedToWindow()) h.postDelayed(this, 1000);
                else h.postDelayed(this, 3000);
            }
        });
        TextView kcTitle = new TextView(c);
        kcTitle.setText("KEYCAPS");
        kcTitle.setTextColor(0xffffffff);
        kcTitle.setTextSize(19);
        kcTitle.setTypeface(null, Typeface.BOLD);
        kcTitle.setGravity(Gravity.CENTER);
        kcTitle.setPadding(0, dp(14), 0, dp(10));
        parent.addView(kcTitle, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout kcRow = new LinearLayout(c);
        TextView[] kb = new TextView[THEMES.length];
        for (int i = 0; i < kb.length; i++) {
            final int n = i;
            kb[i] = new TextView(c);
            kb[i].setText(THEMES[i]);
            kb[i].setTextSize(12);
            kb[i].setTypeface(null, Typeface.BOLD);
            kb[i].setGravity(Gravity.CENTER);
            kb[i].setPadding(dp(6), dp(10), dp(6), dp(10));
            kb[i].setOnTouchListener((v, e) -> {
                int act = e.getActionMasked();
                if (act == MotionEvent.ACTION_DOWN) { v.setScaleX(.9f); v.setScaleY(.9f); v.setTranslationY(dp(3)); v.setAlpha(.75f); }
                if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) { v.setScaleX(1); v.setScaleY(1); v.setTranslationY(0); v.setAlpha(1); }
                return false;
            });
            kb[i].setOnClickListener(v -> {
                pref.edit().putInt("theme", n).apply();
                paintThemes(kb);
                if (board != null) board.invalidate();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
            p.setMargins(dp(3), 0, dp(3), dp(6));
            kcRow.addView(kb[i], p);
        }
        paintThemes(kb);
        parent.addView(kcRow, new LinearLayout.LayoutParams(-1, -2));

        load(pref.getInt("sw", -1));
        start();
    }

    interface State { boolean get(); }

    // Nama tema keycap sendiri, terinspirasi gaya komik hitam-putih, bukan nama produk pihak lain
    static final String[] THEMES = {"PUTIH", "HITAM", "MERAH", "ABU TAKTIS", "KOMIK"};

    static void paintThemes(TextView[] kb) {
        int on = pref.getInt("theme", 0);
        for (int i = 0; i < kb.length; i++) {
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setCornerRadius(dp(14));
            g.setColor(i == on ? 0xffffffff : 0x33ffffff);
            g.setStroke(dp(1), 0xffffffff);
            kb[i].setBackground(g);
            kb[i].setTextColor(i == on ? 0xff4745c8 : 0xffffffff);
        }
    }

    static int dp(int v) { return (int) (v * ctx.getResources().getDisplayMetrics().density + .5f); }

    static void paint(TextView[] b) {
        int on = pref.getInt("sw", -1);
        for (int i = 0; i < b.length; i++) {
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
            g.setCornerRadius(dp(14));
            g.setColor(i == on ? 0xffffffff : 0x33ffffff);
            g.setStroke(dp(1), 0xffffffff);
            b[i].setBackground(g);
            b[i].setTextColor(i == on ? 0xff4745c8 : 0xffffffff);
        }
    }

    // Pakai tombol bulat asli KbmUi supaya sama persis dengan DEFAULT dan BONGOCAT
    static void add(Context c, LinearLayout row, String name, int left, State state, Runnable action) {
        TextView t;
        java.lang.reflect.Method dot = null;
        try {
            Class<?> ui = Class.forName("com.zjx.gamebox.kbm.KbmUi");
            java.lang.reflect.Method make = ui.getDeclaredMethod("toggle", Context.class, String.class, boolean.class);
            dot = ui.getDeclaredMethod("setDot", TextView.class, boolean.class);
            make.setAccessible(true);
            dot.setAccessible(true);
            t = (TextView) make.invoke(null, c, name, state.get());
        } catch (Exception e) {
            android.util.Log.e("RXZ", "toggle", e);
            t = new TextView(c);
            t.setText(name);
            t.setTextColor(0xffffffff);
        }
        final java.lang.reflect.Method mark = dot;
        final TextView view = t;
        view.setOnClickListener(v -> {
            action.run();
            try { if (mark != null) mark.invoke(null, view, state.get()); } catch (Exception e) {}
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
        p.leftMargin = dp(left);
        row.addView(view, p);
    }

    static void load(int n) {
        if (n == sw) return;
        if (tracks != null) for (AudioTrack t : tracks) t.release();
        tracks = null;
        sw = n;
        if (n < 0) return;
        String[] data = Snd.get(n);
        tracks = new AudioTrack[data.length];
        for (int i = 0; i < data.length; i++) {
            byte[] pcm = Base64.decode(data[i], Base64.DEFAULT);
            tracks[i] = new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build(),
                new AudioFormat.Builder().setSampleRate(44100).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(),
                pcm.length, AudioTrack.MODE_STATIC, AudioManager.AUDIO_SESSION_ID_GENERATE);
            tracks[i].write(pcm, 0, pcm.length);
        }
    }

    static void play() {
        if (tracks == null) return;
        AudioTrack t = tracks[next++ % tracks.length];
        t.stop();
        t.reloadStaticData();
        t.play();
    }

    static void start() {
        if (running) return;
        try {
            java.lang.reflect.Field f = Class.forName("com.zjx.gamebox.kbm.Kbm").getDeclaredField("keys");
            f.setAccessible(true);
            keys = (boolean[]) f.get(null);
        } catch (Exception e) {
            android.util.Log.e("RXZ", "keys", e);
            return;
        }
        running = true;
        h.post(new Runnable() {
            public void run() {
                boolean changed = false;
                for (int i = 0; i < Math.min(keys.length, 256); i++) {
                    boolean now = keys[i] || ev[i];
                    if (now == last[i]) continue;
                    if (now) play();
                    last[i] = now;
                    changed = true;
                }
                if (changed && board != null) board.invalidate();
                h.postDelayed(this, 10);
            }
        });
    }

    // Baca keyboard fisik lewat Shizuku, termasuk saat sedang mengetik di chat.
    // Data hanya dipakai untuk menyalakan keycap; tidak disimpan atau dikirim ke luar HP.
    static final boolean[] ev = new boolean[256];
    static java.net.ServerSocket server;
    // pasangan {kode Linux, kode HID}
    static final int[] MAP = {1,41, 2,30, 3,31, 4,32, 5,33, 6,34, 7,35, 8,36, 9,37, 10,38, 11,39, 12,45, 13,46,
        14,42, 15,43, 16,20, 17,26, 18,8, 19,21, 20,23, 21,28, 22,24, 23,12, 24,18, 25,19, 26,47, 27,48, 28,40,
        29,224, 30,4, 31,22, 32,7, 33,9, 34,10, 35,11, 36,13, 37,14, 38,15, 39,51, 40,52, 41,53, 42,225, 43,49,
        44,29, 45,27, 46,6, 47,25, 48,5, 49,17, 50,16, 51,54, 52,55, 53,56, 54,229, 56,226, 57,44, 58,57,
        59,58, 60,59, 61,60, 62,61, 63,62, 64,63, 65,64, 66,65, 67,66, 68,67, 87,68, 88,69, 97,228, 100,230,
        102,74, 103,82, 104,75, 105,80, 106,79, 107,77, 108,81, 109,78, 110,73, 111,76, 125,227};

    static long asked;

    static volatile int readers, got;

    static void listen() {
        if (SystemClock.uptimeMillis() - asked < 5000) return;
        asked = SystemClock.uptimeMillis();
        try {
            if (server == null) {
                server = new java.net.ServerSocket(0, 16, java.net.InetAddress.getByName("127.0.0.1"));
                new Thread(() -> {
                    while (true) {
                        try {
                            java.net.Socket s = server.accept();
                            readers++;
                            new Thread(() -> read(s)).start();
                        } catch (Exception e) { return; }
                    }
                }).start();
            }
            int port = server.getLocalPort();
            // pemantau: menyambung juga ke keyboard yang baru muncul belakangan
            String cmd = "kill $(cat /data/local/tmp/rxz_key) 2>/dev/null; pkill -f 'cat /dev/input/event'; "
                + "( seen=' '; while true; do for f in /dev/input/event*; do "
                + "case \"$seen\" in *\" $f \"*) continue;; esac; seen=\"$seen$f \"; "
                + "getevent -p $f 2>/dev/null | grep -qw 001e && "
                + "{ setsid sh -c \"cat $f | toybox nc 127.0.0.1 " + port + "\" >/dev/null 2>&1 & }; "
                + "done; sleep 3; done ) >/dev/null 2>&1 & echo $! > /data/local/tmp/rxz_key";
            java.lang.reflect.Constructor<?> make = Class.forName("com.zjx.gamebox.GrafikPanel$Cmd")
                .getDeclaredConstructor(String.class);
            make.setAccessible(true);
            new Thread((Runnable) make.newInstance(cmd)).start();
        } catch (Exception e) {
            android.util.Log.e("RXZ", "listen", e);
        }
    }

    static void read(java.net.Socket s) {
        int size = Build.SUPPORTED_64_BIT_ABIS.length > 0 ? 24 : 16;
        byte[] b = new byte[size];
        try (java.io.DataInputStream in = new java.io.DataInputStream(s.getInputStream())) {
            while (true) {
                in.readFully(b);
                java.nio.ByteBuffer d = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                int type = d.getShort(size - 8), code = d.getShort(size - 6), value = d.getInt(size - 4);
                if (type != 1) continue;
                if (value == 1) got++;
                for (int i = 0; i < MAP.length; i += 2)
                    if (MAP[i] == code) ev[MAP[i + 1]] = value != 0;
            }
        } catch (Exception e) {
            java.util.Arrays.fill(ev, false);
        }
    }

    static void show(boolean on) {
        WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        if (!on) {
            if (board != null) wm.removeView(board);
            board = null;
            edit = false;
            return;
        }
        int w = pref.getInt("w", (int) (320 * ctx.getResources().getDisplayMetrics().density));
        lp = new WindowManager.LayoutParams(w, w * 68 / 170, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags(), -3);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.x = pref.getInt("x", 40);
        lp.y = pref.getInt("y", 40);
        lp.alpha = 1f;
        listen();
        board = new Board(ctx);
        try { wm.addView(board, lp); }
        catch (Exception e) { board = null; Toast.makeText(ctx, "Izin overlay belum aktif", Toast.LENGTH_LONG).show(); }
    }

    static int flags() {
        return WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            | (edit ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
    }

    static void setEdit(boolean on) {
        edit = on;
        if (board == null) { if (on) show(true); return; }
        lp.flags = flags();
        ((WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).updateViewLayout(board, lp);
        board.invalidate();
    }

    // {kode HID, lebar} ; kode 0 = jarak kosong. Label di NAME.
    static final float[][][] ROWS = {
        {{41,1},{0,.25f},{58,1},{59,1},{60,1},{61,1},{0,.25f},{62,1},{63,1},{64,1},{65,1},{0,.25f},{66,1},{67,1},{68,1},{69,1},{76,1},{73,1}},
        {{53,1},{30,1},{31,1},{32,1},{33,1},{34,1},{35,1},{36,1},{37,1},{38,1},{39,1},{45,1},{46,1},{42,2},{74,1}},
        {{43,1.5f},{20,1},{26,1},{8,1},{21,1},{23,1},{28,1},{24,1},{12,1},{18,1},{19,1},{47,1},{48,1},{49,1.5f},{75,1}},
        {{57,1.75f},{4,1},{22,1},{7,1},{9,1},{10,1},{11,1},{13,1},{14,1},{15,1},{51,1},{52,1},{40,2.25f},{78,1}},
        {{225,2.25f},{29,1},{27,1},{6,1},{25,1},{5,1},{17,1},{16,1},{54,1},{55,1},{56,1},{229,1.75f},{82,1},{77,1}},
        {{224,1.25f},{227,1.25f},{226,1.25f},{44,6.25f},{230,1},{255,1},{228,1},{80,1},{81,1},{79,1}}
    };
    static final String[] NAME = {
        "Esc F1 F2 F3 F4 F5 F6 F7 F8 F9 F10 F11 F12 Del Ins",
        "` 1 2 3 4 5 6 7 8 9 0 - = Backspace Home",
        "Tab Q W E R T Y U I O P [ ] \\ PgUp",
        "Caps A S D F G H J K L ; ' Enter PgDn",
        "Shift Z X C V B N M , . / Shift ↑ End",
        "Ctrl Win Alt _ Alt Fn Ctrl ← ↓ →"
    };

    static class Board extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float downX, downY, startX, startY, dist;
        int startW;
        Board(Context c) { super(c); }

        // {bg, keyLight, keyDark, textLight, textDark, accent, strokeComic}
        static final int[][] PAL = {
            {0xffe9e9e7, 0xfffafaf8, 0xff232428, 0xff222222, 0xffeeeeee, 0xff3d8bff, 0},
            {0xff0e0f11, 0xff242529, 0xfff5f5f3, 0xffeeeeee, 0xff222222, 0xff3d8bff, 0},
            {0xff120a0a, 0xff7a1414, 0xff1a0b0b, 0xfff0e2e2, 0xfff0e2e2, 0xfff2b84d, 0},
            {0xff1c1e1f, 0xff3a3d40, 0xff101112, 0xffd8dadb, 0xffd8dadb, 0xffbfc3c6, 0},
            {0xfff2f2ef, 0xffffffff, 0xff1a1a1a, 0xff111111, 0xffeeeeee, 0xff3d8bff, 1},
        };

        protected void onDraw(Canvas cv) {
            int th = pref.getInt("theme", 0);
            int[] pal = PAL[th];
            boolean black = pref.getBoolean("black", false);
            float u = getWidth() / 17f;
            p.setStyle(Paint.Style.FILL);
            p.setColor(th == 0 ? (black ? 0xff17181a : 0xffdfe0de) : pal[0]);
            cv.drawRoundRect(0, 0, getWidth(), getHeight(), u * .4f, u * .4f, p);
            p.setTextAlign(Paint.Align.CENTER);
            float y = u * .4f;
            for (int r = 0; r < ROWS.length; r++) {
                float x = u * .5f;
                String[] names = NAME[r].split(" ");
                int n = 0;
                for (float[] k : ROWS[r]) {
                    int code = (int) k[0];
                    float w = k[1] * u;
                    if (code != 0) {
                        boolean down = code < 256 && last[code];
                        boolean accent = code == 41 || code == 40 || code == 44;
                        boolean dark = black != accent;
                        float d = down ? u * .10f : 0;
                        int keyLight = th == 0 ? 0xfff7f7f5 : pal[1];
                        int keyDark = th == 0 ? 0xff2a2b2e : pal[2];
                        int accentColor = th == 0 ? 0xff4da3ff : pal[5];
                        if (!down) { // sisi bawah keycap (kedalaman)
                            p.setColor(th == 0 ? (dark ? 0xff000000 : 0xff9a9c9a) : keyDark);
                            cv.drawRoundRect(x + u * .04f, y + u * .14f, x + w - u * .04f, y + u * 1.06f, u * .14f, u * .14f, p);
                        }
                        p.setColor(down ? accentColor : dark ? keyDark : keyLight);
                        cv.drawRoundRect(x + u * .04f, y + u * .04f + d, x + w - u * .04f, y + u * .96f + d, u * .14f, u * .14f, p);
                        if (pal[6] == 1) { // garis tepi gaya komik
                            p.setStyle(Paint.Style.STROKE);
                            p.setStrokeWidth(Math.max(1.5f, u * .025f));
                            p.setColor(0xff161616);
                            cv.drawRoundRect(x + u * .04f, y + u * .04f + d, x + w - u * .04f, y + u * .96f + d, u * .14f, u * .14f, p);
                            p.setStyle(Paint.Style.FILL);
                        }
                        String s = names[n++];
                        p.setColor(down ? 0xff000000 : dark ? (th == 0 ? 0xffeeeeee : pal[4]) : (th == 0 ? 0xff333333 : pal[3]));
                        p.setTextSize(u * (s.length() > 1 ? .26f : .38f));
                        if (!s.equals("_")) cv.drawText(s, x + w / 2, y + u * .62f + d, p);
                    }
                    x += w;
                }
                y += u * (r == 0 ? 1.15f : 1f);
            }
            if (edit) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(4);
                p.setColor(0xff3d8bff);
                cv.drawRect(2, 2, getWidth() - 2, getHeight() - 2, p);
            }
        }

        static boolean[] keys() { return Vx.keys == null ? new boolean[0] : Vx.keys; }

        public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                downX = e.getRawX(); downY = e.getRawY(); startX = lp.x; startY = lp.y; dist = 0;
            } else if (a == MotionEvent.ACTION_POINTER_DOWN) {
                dist = (float) Math.hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0));
                startW = lp.width;
            } else if (a == MotionEvent.ACTION_MOVE) {
                if (e.getPointerCount() > 1 && dist > 0) {
                    float now = (float) Math.hypot(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0));
                    lp.width = Math.max(300, (int) (startW * now / dist));
                    lp.height = lp.width * 68 / 170;
                } else if (dist == 0) {
                    lp.x = (int) (startX + e.getRawX() - downX);
                    lp.y = (int) (startY + e.getRawY() - downY);
                }
                ((WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE)).updateViewLayout(this, lp);
            } else if (a == MotionEvent.ACTION_UP) {
                pref.edit().putInt("x", lp.x).putInt("y", lp.y).putInt("w", lp.width).apply();
            }
            return true;
        }
    }
}
