package com.rahull57.boost;

import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.VpnService;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import java.util.*;

public class BoostTile extends TileService {
    @Override
    public void onStartListening() { show(BoostService.running); }

    @Override
    public void onClick() {
        Intent service = new Intent(this, BoostService.class);
        if (BoostService.running) {
            startService(service.setAction("STOP"));
            show(false);
            return;
        }
        SharedPreferences p = getSharedPreferences("MainActivity", 0);
        Set<String> apps = p.getStringSet("apps", new HashSet<>());
        if (apps.isEmpty() || VpnService.prepare(this) != null) {
            open();
            return;
        }
        startForegroundService(service
                .putStringArrayListExtra("apps", new ArrayList<>(apps))
                .putExtra("minutes", p.getInt("minutes", 30)));
        show(true);
    }

    private void open() {
        Intent i = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 34)
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE));
        else startActivityAndCollapse(i);
    }

    private void show(boolean on) {
        Tile t = getQsTile();
        if (t == null) return;
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.updateTile();
    }
}
