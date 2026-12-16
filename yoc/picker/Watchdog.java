package io.mihir.onn.formatpicker;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import java.io.FileDescriptor;
import java.io.PrintWriter;

public final class Watchdog extends Service {
    static final String ENABLED = "onn_audio_watchdog_enabled";
    static final String INTERVAL = "onn_audio_watchdog_seconds";
    static final int[] SECONDS = {2, 5, 10, 30, 60};
    private static final String CHANNEL = "passthrough_monitor";
    private static final String FORMAT = "digital_output_format";
    private static final String PREFIX = FORMAT + "=";
    // Same process and looper as the picker. A check cannot race a menu click.
    private final Handler timer = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::check;
    private int seconds;
    private long checks, corrections, failures, lastCheck;
    private String lastMode = "waiting";

    static boolean enabled(Context c) {
        return Settings.Global.getInt(c.getContentResolver(), ENABLED, 0) == 1;
    }

    static int interval(Context c) {
        int value = Settings.Global.getInt(c.getContentResolver(), INTERVAL, 10);
        for (int allowed : SECONDS) if (value == allowed) return value;
        return 10;
    }

    private static boolean armed(Context c) {
        return enabled(c)
                && Settings.Global.getInt(c.getContentResolver(), Picker.CHOICE, 0) == 1
                && c.checkSelfPermission(Picker.PERMISSION) == PackageManager.PERMISSION_GRANTED;
    }

    static void sync(Context c) {
        Intent service = new Intent(c, Watchdog.class);
        if (armed(c)) c.startForegroundService(service);
        else c.stopService(service);
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        timer.removeCallbacks(tick);
        if (!armed(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        seconds = interval(this);
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(
                CHANNEL, "Passthrough watchdog", NotificationManager.IMPORTANCE_LOW));
        Notification notification = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
                .setContentTitle("Passthrough watchdog")
                .setContentText("Checking HDMI mode every " + seconds + " seconds")
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).build();
        startForeground(106, notification);
        timer.postDelayed(tick, seconds * 1000L);
        return START_STICKY;
    }

    private void check() {
        try {
            if (!armed(this)) {
                stopSelf();
                return;
            }
            AudioManager audio = getSystemService(AudioManager.class);
            lastCheck = SystemClock.elapsedRealtime();
            checks++;
            String result = audio.getParameters(FORMAT);
            if (result == null || !result.startsWith(PREFIX) || result.length() <= PREFIX.length()) {
                failures++;
                lastMode = "unavailable";
            } else {
                lastMode = result.substring(PREFIX.length()).trim();
                if (!"bypass".equals(lastMode) && !lastMode.isEmpty() && armed(this)) {
                    audio.setParameters("onn_menu_bypass=1;hdmi_format=6");
                    if ((PREFIX + "bypass").equals(audio.getParameters(FORMAT))) corrections++;
                    else failures++;
                }
            }
        } catch (RuntimeException unavailable) {
            // Audio service may be restarting. No file writes or per-tick logging.
            failures++;
        }
        timer.postDelayed(tick, seconds * 1000L);
    }

    @Override public void onDestroy() {
        timer.removeCallbacks(tick);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override protected void dump(FileDescriptor fd, PrintWriter out, String[] args) {
        out.println("interval=" + seconds + " checks=" + checks + " corrections=" + corrections
                + " failures=" + failures + " lastMode=" + lastMode + " lastCheckMs=" + lastCheck);
    }
}
