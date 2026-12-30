package com.rahull57.boost;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private static final int BG = 0xFF0B1220, CARD = 0xFF162033, GREEN = 0xFF10B981,
            RED = 0xFF374151, WHITE = 0xFFF9FAFB, GREY = 0xFF9CA3AF;
    private final Set<String> selected = new HashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Spinner time;
    private EditText custom;
    private TextView status, count;
    private Button start;

    private final Runnable watch = new Runnable() {
        @Override
        public void run() {
            status.setText(BoostService.running ? "\u25CF Boost is ON" : "\u25CB Boost is OFF");
            status.setTextColor(BoostService.running ? GREEN : GREY);
            start.setText(BoostService.running ? "Restart Boost" : "Start Boost");
            handler.postDelayed(this, 700);
        }
    };

    @Override
    protected void onCreate(Bundle state) {
        setTheme(android.R.style.Theme_Material_NoActionBar);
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

        LinearLayout box = column();
        box.setBackgroundColor(BG);
        box.setFitsSystemWindows(true);

        LinearLayout page = column();
        page.setPadding(dp(16), dp(16), dp(16), dp(12));
        box.addView(page, new LinearLayout.LayoutParams(-1, -1));

        TextView title = text("\u26A1 SafarNet", 30, WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        page.addView(title);
        page.addView(text("Internet only for the apps you choose", 14, GREY));
        status = text("", 16, GREY);
        status.setPadding(0, dp(8), 0, 0);
        page.addView(status);

        LinearLayout timer = card();
        timer.addView(text("Timer", 13, GREY));
        time = new Spinner(this);
        time.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"30 minutes", "1 hour", "2 hours", "3 hours", "4 hours", "Unlimited"}));
        timer.addView(time, new LinearLayout.LayoutParams(-1, dp(48)));
        custom = new EditText(this);
        custom.setHint("Or enter custom minutes");
        custom.setInputType(InputType.TYPE_CLASS_NUMBER);
        custom.setSingleLine(true);
        timer.addView(custom);
        page.addView(timer, spaced());

        LinearLayout buttons = new LinearLayout(this);
        start = button("Start Boost", GREEN);
        Button stop = button("Stop", RED);
        buttons.addView(start, new LinearLayout.LayoutParams(0, dp(52), 2));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, dp(52), 1);
        right.leftMargin = dp(10);
        buttons.addView(stop, right);
        page.addView(buttons, spaced());

        LinearLayout apps = card();
        count = text("", 13, GREY);
        apps.addView(count);
        EditText search = new EditText(this);
        search.setHint("Search apps");
        search.setSingleLine(true);
        apps.addView(search);
        ListView list = new ListView(this);
        list.setChoiceMode(ListView.CHOICE_MODE_MULTIPLE);
        List<String> shown = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_multiple_choice, new ArrayList<>());
        list.setAdapter(adapter);
        apps.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout.LayoutParams rest = new LinearLayout.LayoutParams(-1, 0, 1);
        rest.topMargin = dp(12);
        page.addView(apps, rest);
        setContentView(box);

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
            count.setText("Apps selected: " + selected.size());
        };
        list.setOnItemClickListener((p, v, n, id) -> {
            if (list.isItemChecked(n)) selected.add(shown.get(n));
            else selected.remove(shown.get(n));
            getPreferences(0).edit().putStringSet("apps", new HashSet<>(selected)).apply();
            count.setText("Apps selected: " + selected.size());
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) { refresh.run(); }
            public void afterTextChanged(Editable e) {}
        });
        refresh.run();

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
    protected void onResume() {
        super.onResume();
        handler.post(watch);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(watch);
        super.onPause();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private GradientDrawable round(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(16));
        return g;
    }

    private LinearLayout card() {
        LinearLayout l = column();
        l.setBackground(round(CARD));
        l.setPadding(dp(14), dp(12), dp(14), dp(8));
        return l;
    }

    private LinearLayout.LayoutParams spaced() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(12);
        return p;
    }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private Button button(String s, int color) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextColor(WHITE);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setBackground(round(color));
        return b;
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request == 1 && result == RESULT_OK && !selected.isEmpty()) startBoost();
    }

    private int minutes() {
        String t = custom.getText().toString();
        if (t.matches("[0-9]{1,4}")) return Integer.parseInt(t);
        return new int[]{30, 60, 120, 180, 240, 0}[time.getSelectedItemPosition()];
    }

    private void startBoost() {
        getPreferences(0).edit().putStringSet("apps", new HashSet<>(selected))
                .putInt("minutes", minutes()).apply();
        startForegroundService(new Intent(this, BoostService.class)
                .putStringArrayListExtra("apps", new ArrayList<>(selected))
                .putExtra("minutes", minutes()));
    }
}
