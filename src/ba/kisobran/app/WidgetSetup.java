package ba.kisobran.app;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Pri dodavanju widgeta, i poslije dugim pritiskom, bira se njegovo mjesto. */
public class WidgetSetup extends Activity {
    private int id;
    private String lang;
    private LinearLayout list;
    private TextView done;
    /** Izabrana mjesta redom kojim su pritisnuta, najvise dva. */
    private final List<String> picked = new ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED); // odustajanje ne dodaje widget
        id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id);
        if (info == null || !info.provider.getPackageName().equals(getPackageName())) {
            finish();
            return;
        }
        lang = Reminder.lang(this);
        SharedPreferences p = Reminder.prefs(this);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(20), dp(28), dp(20), dp(8));
        TextView title = text(Text.get(lang, Text.K.WIDGET_PLACE), 24, true);
        title.setPadding(dp(4), 0, dp(4), dp(4));
        list.addView(title);
        TextView hint = text(Text.get(lang, Text.K.WIDGET_INFO), 15, false);
        hint.setAlpha(0.8f);
        hint.setPadding(dp(4), 0, dp(4), dp(18));
        list.addView(hint);
        if (Widget.known(this, id)) picked.addAll(Widget.places(this, id));
        row(R.drawable.ic_place, Text.get(lang, Text.K.MY_LOCATION), null);
        JSONArray places = Reminder.places(this);
        for (int i = 0; i < places.length(); i++) {
            row(R.drawable.ic_umbrella, places.optJSONObject(i).optString("name"), places.optJSONObject(i));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        done = text(Text.get(lang, Text.K.DONE), 17, true);
        done.setGravity(Gravity.CENTER);
        done.setPadding(dp(16), dp(14), dp(16), dp(14));
        done.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { save(); }
        });
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(20), dp(8), dp(20), dp(20));
        root.addView(done, lp);
        root.setBackground(MainActivity.gradient(MainActivity.chosen(p, null, "theme"), Forecast.YES));
        mark();
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                        in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
                return in;
            }
        });
        setContentView(root);
    }

    private static GradientDrawable glass(int radius, int stroke, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(radius);
        g.setColor(on ? 0x4DFFFFFF : 0x24FFFFFF);
        g.setStroke(stroke, on ? 0xB3FFFFFF : 0x40FFFFFF);
        return g;
    }

    /** Red pamti svoje mjesto u oznaci (tag). */
    private void row(int icon, String name, JSONObject place) {
        final String mine = place == null ? Widget.HERE : place.toString();
        LinearLayout row = new LinearLayout(this);
        row.setTag(mine);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(15), dp(16), dp(15));
        ImageView i = new ImageView(this);
        i.setImageResource(icon);
        row.addView(i, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView t = text(name, 17, false);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPaddingRelative(dp(14), 0, dp(8), 0);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView check = new ImageView(this);
        check.setImageResource(R.drawable.ic_check);
        row.addView(check, new LinearLayout.LayoutParams(dp(24), dp(24)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        list.addView(row, lp);
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int at = index(mine);
                if (at >= 0) picked.remove(at);
                else {
                    if (picked.size() == 2) picked.remove(0); // trece mijenja ono koje je prvo izabrano
                    picked.add(mine);
                }
                mark();
            }
        });
    }

    /** Po koordinatama, jer se uz mjesto u aplikaciji mogla promijeniti tema. */
    private int index(String place) {
        for (int i = 0; i < picked.size(); i++) if (Widget.name(picked.get(i)).equals(Widget.name(place))) return i;
        return -1;
    }

    private void mark() {
        for (int i = 0; i < list.getChildCount(); i++) {
            View v = list.getChildAt(i);
            if (v.getTag() == null) continue;
            boolean on = index((String) v.getTag()) >= 0;
            v.setBackground(glass(dp(18), dp(1), on));
            v.setSelected(on);
            ((LinearLayout) v).getChildAt(2).setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        }
        done.setEnabled(!picked.isEmpty());
        done.setAlpha(picked.isEmpty() ? 0.45f : 1);
        done.setBackground(glass(dp(24), dp(1), true));
    }

    private void save() {
        final Context c = getApplicationContext();
        Widget.put(c, id, picked);
        Widget.drawAll(c);
        Widget.refreshLater(c); // ako ucitavanje odmah ne uspije
        new Thread(new Runnable() {
            @Override public void run() { Widget.refresh(c); }
        }).start();
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        finish();
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.WHITE);
        t.setTypeface(Font.get(getAssets(), Font.valid(Reminder.prefs(this).getInt("font", 0), lang), bold));
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
