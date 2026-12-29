package com.rahull57.boost;
import android.app.AlarmManager;
import android.app.PendingIntent;

import android.app.*;
import android.content.Intent;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;

public class BoostService extends VpnService {
    private ParcelFileDescriptor tun;

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        if (i == null || "STOP".equals(i.getAction())) {
            close();
            stopSelf();
            return START_NOT_STICKY;
        }
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "boost", "Boost", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "boost")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentTitle("Boost is ON")
                .setWhen(System.currentTimeMillis() + i.getIntExtra("minutes", 0) * 60000L)
                .setShowWhen(i.getIntExtra("minutes", 0) > 0)
                .setUsesChronometer(i.getIntExtra("minutes", 0) > 0)
                .setChronometerCountDown(true)
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .build());
        try {
            Builder b = new Builder()
                    .setSession("MyBoost")
                    .addAddress("10.0.0.2", 32)
                    .addAddress("fd00::2", 128)
                    .addRoute("0.0.0.0", 0)
                    .addRoute("::", 0);
            b.addDisallowedApplication(i.getStringExtra("app"));
            ParcelFileDescriptor old = tun;
            tun = b.establish();
            if (old != null) old.close();
            if (tun == null) stopSelf();
            else timer(i.getIntExtra("minutes", 0));
        } catch (Exception e) {
            close();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private final android.os.Handler handler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable end = () -> { close(); stopForeground(true); stopSelf(); };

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
                android.os.SystemClock.elapsedRealtime() + ms, stop);
    }

    private void close() {
        timer(0);
        try { if (tun != null) tun.close(); } catch (Exception ignored) {}
        tun = null;
    }

    @Override
    public void onRevoke() { close(); stopSelf(); }

    @Override
    public void onDestroy() { close(); super.onDestroy(); }
}
