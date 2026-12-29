package com.rahull57.boost;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.pm.ResolveInfo;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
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
        Map<String, String> labels = new HashMap<>();
        for (ResolveInfo r : pm.queryIntentActivities(main, 0))
            if (!r.activityInfo.packageName.equals(getPackageName()))
                labels.put(r.activityInfo.packageName, r.loadLabel(pm).toString());
        selected.addAll(getPreferences(0).getStringSet("apps", new HashSet<>()));
        selected.retainAll(labels.keySet());

        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setFitsSystemWindows(true);
        box.setPadding(pad, pad, pad, 0);
        TextView title = new TextView(this);
        title.setText("\u26A1 MyBoost");
        title.setTextSize(28);
        title.setTextColor(0xFF22D3A6);
        time = new Spinner(this);
        time.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"30 minutes", "1 hour", "No limit"}));
        custom = new EditText(this);
        custom.setHint("Or enter your own time (minutes)");
        custom.setInputType(InputType.TYPE_CLASS_NUMBER);
        Button start = button("Start Boost", 0xFF0F9D75);
        Button stop = button("Stop Boost", 0xFF6B7280);
        EditText search = new EditText(this);
        search.setHint("Search apps");
        search.setSingleLine(true);
        ListView list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        List<String> shown = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_multiple_choice, new ArrayList<>());
        list.setAdapter(adapter);
        Runnable refresh = () -> {
            String q = search.getText().toString().trim().toLowerCase();
            shown.clear();
            for (String p : labels.keySet())
                if (labels.get(p).toLowerCase().contains(q)) shown.add(p);
            shown.sort(Comparator.<String, Boolean>comparing(p -> !selected.contains(p))
                    .thenComparing(p -> labels.get(p).toLowerCase()));
            adapter.clear();
            for (String p : shown) adapter.add(labels.get(p));
            list.clearChoices();
            for (int n = 0; n < shown.size(); n++)
                list.setItemChecked(n, selected.contains(shown.get(n)));
        };
        list.setOnItemClickListener((p, v, n, id) -> {
            if (list.isItemChecked(n)) selected.add(shown.get(n));
            else selected.remove(shown.get(n));
            getPreferences(0).edit().putStringSet("apps", new HashSet<>(selected)).apply();
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) { refresh.run(); }
            public void afterTextChanged(Editable e) {}
        });
        for (View v : new View[]{title, time, custom, start, stop, search}) box.addView(v);
        box.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(box);
        refresh.run();

        start.setOnClickListener(v -> {
            if (selected.isEmpty()) {
                Toast.makeText(this, "Select an app first", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent ask = VpnService.prepare(this);
            if (ask != null) startActivityForResult(ask, 1);
            else startBoost();
        });
        stop.setOnClickListener(v ->
                startService(new Intent(this, BoostService.class).setAction("STOP")));
    }

    private Button button(String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(0xFFFFFFFF);
        b.setBackgroundTintList(ColorStateList.valueOf(color));
        return b;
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
        getPreferences(0).edit().putStringSet("apps", new HashSet<>(selected)).putInt("minutes", minutes()).apply();
        startForegroundService(new Intent(this, BoostService.class)
                .putStringArrayListExtra("apps", new ArrayList<>(selected)).putExtra("minutes", minutes()));
    }
}
