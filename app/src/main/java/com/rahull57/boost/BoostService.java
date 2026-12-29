package com.rahull57.boost;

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
                .setContentTitle("Boost चालू है")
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
        } catch (Exception e) {
            close();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void close() {
        try { if (tun != null) tun.close(); } catch (Exception ignored) {}
        tun = null;
    }

    @Override
    public void onRevoke() { close(); stopSelf(); }

    @Override
    public void onDestroy() { close(); super.onDestroy(); }
}
