package com.rahull57.boost;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private String selected;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);

        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps = pm.queryIntentActivities(main, 0);
        apps.sort(Comparator.comparing(a -> a.loadLabel(pm).toString().toLowerCase()));
        List<String> names = new ArrayList<>();
        for (ResolveInfo a : apps) names.add(a.loadLabel(pm).toString());

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setFitsSystemWindows(true);
        Button start = new Button(this);
        start.setText("Start Boost");
        Button stop = new Button(this);
        stop.setText("Stop Boost");
        ListView list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        list.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_single_choice, names));
        list.setOnItemClickListener((p, v, i, id) ->
                selected = apps.get(i).activityInfo.packageName);
        box.addView(start);
        box.addView(stop);
        box.addView(list);
        setContentView(box);
        String saved = getPreferences(0).getString("app", null);
        for (int n = 0; n < apps.size(); n++)
            if (apps.get(n).activityInfo.packageName.equals(saved)) {
                selected = saved;
                list.setItemChecked(n, true);
                list.setSelection(n);
            }

        start.setOnClickListener(v -> {
            if (selected == null) {
                Toast.makeText(this, "पहले एक ऐप चुनें", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent ask = VpnService.prepare(this);
            if (ask != null) startActivityForResult(ask, 1);
            else startBoost();
        });
        stop.setOnClickListener(v ->
                startService(new Intent(this, BoostService.class).setAction("STOP")));
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request == 1 && result == RESULT_OK && selected != null) startBoost();
    }

    private void startBoost() {
        getPreferences(0).edit().putString("app", selected).apply();
        startForegroundService(new Intent(this, BoostService.class).putExtra("app", selected));
    }
}
