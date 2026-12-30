package com.rahull57.boost;

import android.app.*;
import android.content.Intent;
import android.net.VpnService;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;

public class BoostService extends VpnService {
    private ParcelFileDescriptor tun;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable end = this::finish;

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (i == null || "STOP".equals(i.getAction())) {
            finish();
            return START_NOT_STICKY;
        }
        int minutes = i.getIntExtra("minutes", 0);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "boost", "Boost", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "boost")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle("Boost is on")
                .setWhen(System.currentTimeMillis() + minutes * 60000L)
                .setShowWhen(minutes > 0)
                .setUsesChronometer(minutes > 0)
                .setChronometerCountDown(true)
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .build());
        try {
            Builder b = new Builder()
                    .setSession("SafarNet")
                    .addAddress("10.0.0.2", 32)
                    .addAddress("fd00::2", 128)
                    .addRoute("0.0.0.0", 0)
                    .addRoute("::", 0);
            for (String app : i.getStringArrayListExtra("apps"))
                b.addDisallowedApplication(app);
            ParcelFileDescriptor old = tun;
            tun = b.establish();
            if (old != null) old.close();
            if (tun == null) finish();
            else timer(minutes);
        } catch (Exception e) {
            finish();
        }
        return START_NOT_STICKY;
    }

    private void timer(int minutes) {
        AlarmManager am = getSystemService(AlarmManager.class);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, BoostService.class).setAction("STOP"),
                PendingIntent.FLAG_IMMUTABLE);
        handler.removeCallbacks(end);
        am.cancel(stop);
        if (minutes <= 0) return;
        long ms = minutes * 60000L;
        handler.postDelayed(end, ms);
        am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + ms, stop);
    }

    private void close() {
        timer(0);
        try { if (tun != null) tun.close(); } catch (Exception ignored) {}
        tun = null;
    }

    private void finish() {
        close();
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onRevoke() { finish(); }

    @Override
    public void onDestroy() { close(); super.onDestroy(); }
}
