package com.rahull57.boost;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final Set<String> selected = new HashSet<>();
    private Spinner time;
    private EditText custom;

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
        time = new Spinner(this);
        time.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"30 minutes", "1 hour", "No limit"}));
        custom = new EditText(this);
        custom.setHint("Or enter your own time (minutes)");
        custom.setInputType(InputType.TYPE_CLASS_NUMBER);
        Button start = new Button(this);
        start.setText("Start Boost");
        Button stop = new Button(this);
        stop.setText("Stop Boost");
        ListView list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        list.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_multiple_choice, names));
        list.setOnItemClickListener((p, v, i, id) -> {
            String name = apps.get(i).activityInfo.packageName;
            if (list.isItemChecked(i)) selected.add(name);
            else selected.remove(name);
        });
        box.addView(time);
        box.addView(custom);
        box.addView(start);
        box.addView(stop);
        box.addView(list);
        setContentView(box);

        Set<String> saved = getPreferences(0).getStringSet("apps", new HashSet<>());
        for (int n = 0; n < apps.size(); n++)
            if (saved.contains(apps.get(n).activityInfo.packageName)) {
                selected.add(apps.get(n).activityInfo.packageName);
                list.setItemChecked(n, true);
            }

        start.setOnClickListener(v -> {
            if (selected.isEmpty()) {
                Toast.makeText(this, "Select at least one app", Toast.LENGTH_SHORT).show();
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
        if (request == 1 && result == RESULT_OK && !selected.isEmpty()) startBoost();
    }

    private int minutes() {
        String t = custom.getText().toString();
        if (t.matches("[0-9]{1,4}")) return Integer.parseInt(t);
        return new int[]{30, 60, 0}[time.getSelectedItemPosition()];
    }

    private void startBoost() {
        getPreferences(0).edit().putStringSet("apps", new HashSet<>(selected)).apply();
        startForegroundService(new Intent(this, BoostService.class)
                .putStringArrayListExtra("apps", new ArrayList<>(selected)).putExtra("minutes", minutes()));
    }
}
