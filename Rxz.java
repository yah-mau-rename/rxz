package com.rxz.record;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Point;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;

public class Rxz {
    static volatile boolean running;
    static TextView button;

    static void label() {
        if (button != null) button.post(() -> button.setText(running ? "■ STOP RXZ RECORD" : "● RXZ RECORD"));
    }
    static void toast(Context c, String s) { Toast.makeText(c, s, Toast.LENGTH_LONG).show(); }
    static AlertDialog.Builder dialog(Context c) {
        return new AlertDialog.Builder(c, android.R.style.Theme_DeviceDefault_Dialog_Alert);
    }

    static void glass(Activity a, String title, String[] names, Runnable[] actions, boolean cancel) {
        float dp = a.getResources().getDisplayMetrics().density;
        Dialog d = new Dialog(a, android.R.style.Theme_DeviceDefault_Dialog_NoActionBar);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * dp);
        box.setPadding(pad, pad, pad, pad);
        TextView head = new TextView(a);
        head.setText(title);
        head.setTextColor(0xffffffff);
        head.setTextSize(18);
        head.setGravity(Gravity.CENTER);
        box.addView(head);
        for (int i = 0; i < names.length; i++) {
            final Runnable r = actions[i];
            TextView t = new TextView(a);
            t.setText(names[i]);
            t.setTextColor(0xffffffff);
            t.setTextSize(15);
            t.setGravity(Gravity.CENTER);
            t.setPadding(pad, (int) (11 * dp), pad, (int) (11 * dp));
            t.setBackground(shape(0x33ffffff, 24 * dp, dp));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = (int) (10 * dp);
            box.addView(t, lp);
            t.setOnClickListener(v -> { if (cancel) d.dismiss(); r.run(); });
        }
        ScrollView scroll = new ScrollView(a);
        scroll.addView(box);
        d.setContentView(scroll);
        d.setCancelable(cancel);
        d.setOnCancelListener(x -> a.finish());
        Window w = d.getWindow();
        w.setBackgroundDrawable(shape(0x66202a38, 28 * dp, dp));
        w.setDimAmount(0.25f);
        if (Build.VERSION.SDK_INT >= 31) {
            w.setBackgroundBlurRadius((int) (30 * dp));
            w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
            WindowManager.LayoutParams p = w.getAttributes();
            p.setBlurBehindRadius((int) (8 * dp));
            w.setAttributes(p);
        }
        d.show();
        w.setLayout((int) (280 * dp), -2);
    }
    static GradientDrawable shape(int color, float radius, float dp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{color + 0x22000000, color});
        g.setCornerRadius(radius);
        g.setStroke((int) Math.max(1, dp), 0x66ffffff);
        return g;
    }

    public static void addMenu(Context c, LinearLayout parent) {
        button = new TextView(c);
        button.setTextColor(0xffffffff);
        button.setBackgroundColor(0xffb71c1c);
        button.setGravity(Gravity.CENTER);
        button.setPadding(20, 24, 20, 24);
        label();
        button.setOnClickListener(v -> {
            if (running) c.startService(new Intent(c, Rec.class).setAction("stop"));
            else c.startActivity(new Intent(c, Ask.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        parent.addView(button);
    }

    public static class Ask extends Activity {
        int res = 1080;
        protected void onCreate(Bundle b) {
            super.onCreate(b);
            if (b != null) { res = b.getInt("res", 1080); return; }
            if (Build.VERSION.SDK_INT < 29) {
                dialog(this).setMessage("PERANGKAT ANDA TIDAK KOMPATIBEL DENGAN FITUR INI PAKAI FITUR LAIN")
                    .setPositiveButton("TUTUP", null).setOnDismissListener(d -> finish()).show();
                return;
            }
            Runnable[] act = new Runnable[4];
            final int[] r = {720, 1080, 1440, 2160};
            for (int i = 0; i < 4; i++) {
                final int q = r[i];
                act[i] = () -> {
                    res = q;
                    if (checkSelfPermission("android.permission.RECORD_AUDIO") == PackageManager.PERMISSION_GRANTED) capture();
                    else requestPermissions(new String[]{"android.permission.RECORD_AUDIO"}, 1);
                };
            }
            glass(this, "RXZ RECORD", new String[]{"720p", "1080p", "2K", "4K"}, act, true);
        }
        protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("res", res); }
        void capture() {
            MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            startActivityForResult(m.createScreenCaptureIntent(), 2);
        }
        public void onRequestPermissionsResult(int q, String[] p, int[] g) {
            if (g.length > 0 && g[0] == 0) capture();
            else { toast(this, "Izin audio ditolak"); finish(); }
        }
        protected void onActivityResult(int q, int code, Intent data) {
            if (code == RESULT_OK)
                startForegroundService(new Intent(this, Rec.class).putExtra("code", code).putExtra("data", data).putExtra("res", res));
            finish();
        }
    }

    public static class Rec extends Service {
        volatile boolean stop;
        MediaProjection mp;
        MediaCodec video, audio;
        MediaMuxer muxer;
        AudioRecord rec;
        VirtualDisplay vd;
        Surface surface;
        int vTrack = -1, aTrack = -1, w, h;
        boolean muxing, wrote;
        File file;

        public IBinder onBind(Intent i) { return null; }

        public int onStartCommand(Intent in, int f, int id) {
            if (in == null || "stop".equals(in.getAction())) {
                stop = true;
                if (!running) stopSelf();
                return START_NOT_STICKY;
            }
            if (running) return START_NOT_STICKY;
            NotificationManager nm = getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("rxz", "RXZ RECORD", NotificationManager.IMPORTANCE_LOW));
            PendingIntent p = PendingIntent.getService(this, 0, new Intent(this, Rec.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
            startForeground(77, new Notification.Builder(this, "rxz").setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("RXZ RECORD merekam").setContentText("Ketuk untuk berhenti").setContentIntent(p).build(), 32);
            try {
                setup(in);
                running = true;
                label();
                new Thread(this::loop).start();
            } catch (Exception e) {
                toast(this, "Gagal merekam: " + e.getMessage());
                release();
                stopSelf();
            }
            return START_NOT_STICKY;
        }

        boolean tryVideo(int s, Point screen) {
            float ratio = (float) Math.max(screen.x, screen.y) / Math.min(screen.x, screen.y);
            h = s;
            w = Math.round(s * ratio / 16) * 16;
            try {
                video = MediaCodec.createEncoderByType("video/avc");
                MediaFormat m = MediaFormat.createVideoFormat("video/avc", w, h);
                m.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
                m.setInteger(MediaFormat.KEY_BIT_RATE, (int) Math.min(40000000L, w * (long) h * 5));
                m.setInteger(MediaFormat.KEY_FRAME_RATE, 30);
                m.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
                m.setLong(MediaFormat.KEY_REPEAT_PREVIOUS_FRAME_AFTER, 100000);
                video.configure(m, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
                surface = video.createInputSurface();
                return true;
            } catch (Exception e) {
                if (video != null) video.release();
                video = null;
                return false;
            }
        }

        void setup(Intent in) throws Exception {
            stop = muxing = wrote = false;
            vTrack = aTrack = -1;
            mp = getSystemService(MediaProjectionManager.class).getMediaProjection(in.getIntExtra("code", 0), in.getParcelableExtra("data"));
            mp.registerCallback(new MediaProjection.Callback() {
                public void onStop() { stop = true; }
            }, new Handler(Looper.getMainLooper()));

            Point screen = new Point();
            getSystemService(DisplayManager.class).getDisplay(0).getRealSize(screen);
            int res = in.getIntExtra("res", 1080);
            if (!tryVideo(res, screen)) {
                toast(this, "Resolusi tidak didukung, diturunkan");
                if (!tryVideo(1080, screen) && !tryVideo(720, screen)) throw new IOException("encoder video");
            }

            AudioFormat af = new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(44100).setChannelMask(AudioFormat.CHANNEL_IN_STEREO).build();
            rec = new AudioRecord.Builder().setAudioFormat(af).setBufferSizeInBytes(1 << 17)
                .setAudioPlaybackCaptureConfig(new AudioPlaybackCaptureConfiguration.Builder(mp)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).build())
                .build();
            MediaFormat a = MediaFormat.createAudioFormat("audio/mp4a-latm", 44100, 2);
            a.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
            a.setInteger(MediaFormat.KEY_BIT_RATE, 128000);
            a.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 8192);
            audio = MediaCodec.createEncoderByType("audio/mp4a-latm");
            audio.configure(a, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);

            File dir = new File(getExternalFilesDir(null), "tmp");
            dir.mkdirs();
            file = new File(dir, "RXZ_" + System.currentTimeMillis() + ".mp4");
            muxer = new MediaMuxer(file.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            video.start();
            audio.start();
            rec.startRecording();
            vd = mp.createVirtualDisplay("rxz", w, h, getResources().getDisplayMetrics().densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, null);
        }

        void loop() {
            byte[] pcm = new byte[4096];
            long start = System.nanoTime() / 1000, frames = 0;
            try {
                while (!stop) {
                    int n = rec.read(pcm, 0, pcm.length);
                    int i = n > 0 ? audio.dequeueInputBuffer(10000) : -1;
                    if (i >= 0) {
                        audio.getInputBuffer(i).put(pcm, 0, n);
                        audio.queueInputBuffer(i, 0, n, start + frames * 1000000 / 44100, 0);
                        frames += n / 4;
                    }
                    drain(video, true);
                    drain(audio, false);
                }
            } catch (Exception e) {
                android.util.Log.e("RXZ", "rekam", e);
            }
            boolean ok = wrote;
            ok &= release();
            running = false;
            label();
            if (ok) startActivity(new Intent(this, Done.class).putExtra("file", file.getPath()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            else file.delete();
            stopForeground(true);
            stopSelf();
        }

        void drain(MediaCodec c, boolean isVideo) {
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            while (true) {
                int i = c.dequeueOutputBuffer(info, 0);
                if (i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    if (isVideo) vTrack = muxer.addTrack(c.getOutputFormat());
                    else aTrack = muxer.addTrack(c.getOutputFormat());
                    if (vTrack >= 0 && aTrack >= 0) {
                        muxer.start();
                        muxing = true;
                        Bundle b = new Bundle();
                        b.putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0);
                        video.setParameters(b);
                    }
                } else if (i >= 0) {
                    ByteBuffer buf = c.getOutputBuffer(i);
                    if (muxing && info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        muxer.writeSampleData(isVideo ? vTrack : aTrack, buf, info);
                        if (isVideo) wrote = true;
                    }
                    c.releaseOutputBuffer(i, false);
                } else return;
            }
        }

        boolean release() {
            boolean ok = true;
            try { if (vd != null) vd.release(); } catch (Exception e) {}
            try { if (rec != null) rec.release(); } catch (Exception e) {}
            try { if (video != null) video.release(); } catch (Exception e) {}
            try { if (audio != null) audio.release(); } catch (Exception e) {}
            try { if (muxing) muxer.stop(); } catch (Exception e) { ok = false; }
            try { if (muxer != null) muxer.release(); } catch (Exception e) {}
            try { if (surface != null) surface.release(); } catch (Exception e) {}
            try { if (mp != null) mp.stop(); } catch (Exception e) {}
            vd = null; rec = null; video = null; audio = null; muxer = null; mp = null; surface = null;
            muxing = false;
            return ok;
        }
    }

    public static class Done extends Activity {
        protected void onCreate(Bundle b) {
            super.onCreate(b);
            File f = new File(getIntent().getStringExtra("file"));
            glass(this, "Rekaman selesai", new String[]{"SIMPAN KE GALLERY", "HAPUS", "TUTUP"},
                new Runnable[]{() -> gallery(f), () -> done(f.delete(), "Rekaman dihapus"), this::finish}, false);
        }
        void done(boolean ok, String message) {
            toast(this, ok ? message : "Gagal");
            if (ok) finish();
        }
        void gallery(File f) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, f.getName());
            v.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
            v.put("relative_path", "Movies/GG GAME MOUSE REXZZ");
            Uri u = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
            boolean ok = false;
            try (InputStream in = new FileInputStream(f); OutputStream out = getContentResolver().openOutputStream(u)) {
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                ok = true;
            } catch (Exception e) {
                if (u != null) getContentResolver().delete(u, null, null);
            }
            if (ok) f.delete();
            done(ok, "Tersimpan di album GG GAME MOUSE REXZZ");
        }
    }
}
