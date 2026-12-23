package ba.kisobran.app;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Ponudi novu verziju, preuzme je u aplikaciji i preda sistemu na instalaciju. */
final class Updater {
    private static final int OFFER = 0, LOADING = 1, READY = 2, FAILED = 3;
    /** Kome javiti ishod instalacije. */
    private static Updater current;

    private final MainActivity a;
    private final SharedPreferences prefs;
    /** Poznata novija verzija: tag, url, size, sha; null ako je nema. */
    private JSONObject update;
    private AlertDialog dialog;
    private TextView message, amount;
    private ProgressBar bar;
    private int state;
    /** Mijenja se kad se preuzimanje prekine. */
    private volatile int job;
    private boolean waiting, closed;
    private int session = -1;

    Updater(MainActivity a) {
        this.a = a;
        prefs = Reminder.prefs(a);
        clean(a);
        update = saved(a);
        current = this;
    }

    // ---- Sta je zapamceno ----

    boolean loading() { return state == LOADING; }

    static String installed(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    private static JSONObject saved(Context c) {
        try {
            JSONObject o = new JSONObject(Reminder.prefs(c).getString("update", ""));
            return Update.newer(o.getString("tag"), installed(c)) ? o : null;
        } catch (JSONException e) {
            return null;
        }
    }

    private static File folder(Context c) { return new File(c.getCacheDir(), "update"); }

    private static File file(Context c, JSONObject u) {
        return new File(folder(c), "UmmBrella-" + Update.version(u.optString("tag")) + ".apk");
    }

    /** Brise sve osim preuzete verzije koja jos ceka; poslije azuriranja to je i stari APK. */
    static void clean(Context c) {
        JSONObject u = saved(c);
        if (u == null) Reminder.prefs(c).edit().remove("update").apply();
        File keep = u == null ? null : file(c, u);
        File[] all = folder(c).listFiles();
        if (all == null) return;
        for (File f : all) {
            // Nedovrseno preuzimanje mozda jos traje u pozadini.
            boolean running = f.getName().endsWith(".part") && u != null
                    && System.currentTimeMillis() - f.lastModified() < Update.HOUR;
            if (!f.equals(keep) && !running) f.delete();
        }
    }

    boolean available() { return update != null; }

    String title() { return a.tr(Text.K.UPDATE, Update.version(update.optString("tag"))); }

    /** Cijeli, ispravan APK je vec na telefonu. */
    boolean downloaded() { return update != null && valid(file(a, update), update); }

    private static boolean valid(File f, JSONObject u) {
        long size = u.optLong("size");
        if (!f.isFile() || f.length() == 0 || (size > 0 && f.length() != size)) return false;
        String sha = u.optString("sha");
        if (sha.isEmpty()) return true;
        try (InputStream in = new FileInputStream(f)) {
            return sha.equals(Update.sha256(in));
        } catch (IOException e) {
            return false;
        }
    }

    private boolean snoozed(long now) {
        return update.optString("tag").equals(prefs.getString("updateLater", ""))
                && !Update.due(prefs.getLong("updateLaterAt", 0), now, Update.REMIND_MS);
    }

    // ---- Pozivi iz aplikacije ----

    /** Odgovor GitHuba o zadnjem releasu; false ako nije razumljiv. */
    boolean found(String json) {
        JSONObject u = null;
        try {
            JSONObject release = new JSONObject(json);
            String tag = release.getString("tag_name");
            JSONArray files = release.getJSONArray("assets");
            for (int i = 0; i < files.length(); i++) {
                JSONObject f = files.getJSONObject(i);
                String url = f.getString("browser_download_url");
                if (Update.trusted(url)) {
                    u = new JSONObject().put("tag", tag).put("url", url).put("size", f.optLong("size"))
                            .put("sha", Update.digest(f.optString("digest")));
                }
            }
            if (u == null || !Update.newer(tag, installed(a))) u = null; // release bez APK-a se ne nudi
        } catch (JSONException e) {
            return false;
        }
        if (dialog != null) return true; // korisnik je vec u ovom prozoru
        update = u;
        prefs.edit().putString("update", u == null ? "" : u.toString()).commit();
        clean(a);
        a.updateIcon();
        if (u != null && !a.occupied() && !snoozed(System.currentTimeMillis())) open();
        return true;
    }

    /** Pri otvaranju aplikacije: ako je APK vec preuzet, ponudi instalaciju. */
    void opened() {
        if (dialog == null && downloaded() && !snoozed(System.currentTimeMillis())) open();
    }

    void resumed() {
        current = this;
        if (!waiting) return; // povratak iz postavki
        waiting = false;
        if (dialog == null) return;
        if (allowed()) install();
        else set(READY);
    }

    void close() {
        closed = true;
        if (current == this) current = null;
        if (dialog != null) dialog.dismiss(); // zapoceto preuzimanje se zavrsi i zapamti
        dialog = null;
    }

    // ---- Prozor ----

    void open() {
        if (update == null || dialog != null || a.isFinishing()) return;
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(a.dp(24), a.dp(12), a.dp(24), a.dp(4));
        message = a.text(box, 16, false, 0);
        message.setGravity(Gravity.START); // prati smjer teksta, kao i naslov
        bar = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(ColorStateList.valueOf(Color.WHITE));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0x80FFFFFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, a.dp(20));
        lp.topMargin = a.dp(12);
        box.addView(bar, lp);
        amount = a.text(box, 13, false, 2);
        amount.setGravity(Gravity.CENTER);
        dialog = new AlertDialog.Builder(a).setTitle(title()).setView(box)
                .setPositiveButton(" ", null).setNegativeButton(" ", null)
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override public void onCancel(DialogInterface d) { later(); }
                }).show();
        a.dress(dialog);
        // Sopstveni klikovi, da se prozor ne zatvori sam.
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (state == READY) install();
                else download();
            }
        });
        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (state == LOADING) {
                    job++;
                    set(OFFER);
                } else {
                    dialog.cancel();
                }
            }
        });
        set(downloaded() ? READY : OFFER);
    }

    /** Ne pita opet tri dana, ali ikonica dolje ostaje. */
    private void later() {
        job++;
        dialog = null;
        waiting = false;
        prefs.edit().putString("updateLater", update.optString("tag"))
                .putLong("updateLaterAt", System.currentTimeMillis()).apply();
        a.updateIcon();
    }

    private void set(int state) {
        this.state = state;
        a.updateIcon();
        if (dialog == null) return;
        message.setText(a.tr(state == OFFER ? Text.K.UPDATE_HOW : state == LOADING ? Text.K.DOWNLOADING
                : state == FAILED ? Text.K.UPDATE_FAILED : allowed() ? Text.K.UPDATE_READY : Text.K.UPDATE_ALLOW));
        int shown = state == LOADING || state == READY ? View.VISIBLE : View.GONE;
        bar.setVisibility(shown);
        amount.setVisibility(shown);
        if (state == LOADING) progress(0);
        if (state == READY) progress(file(a, update).length());
        Button yes = dialog.getButton(DialogInterface.BUTTON_POSITIVE), no = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
        yes.setVisibility(state == LOADING ? View.GONE : View.VISIBLE);
        yes.setText(a.tr(state == READY ? Text.K.INSTALL : state == FAILED ? Text.K.TRY_AGAIN : Text.K.DOWNLOAD));
        no.setText(a.tr(state == LOADING ? Text.K.CANCEL : Text.K.LATER));
        dialog.setCanceledOnTouchOutside(state == OFFER);
    }

    private void progress(long done) {
        long size = update.optLong("size");
        if (state == READY) size = done;
        int percent = Update.percent(done, size);
        bar.setIndeterminate(size <= 0);
        bar.setProgress(percent);
        amount.setText("\u2066" + (size <= 0 ? done / 1024 + " KB"
                : percent + "%  ·  " + done / 1024 + " / " + size / 1024 + " KB") + "\u2069");
    }

    // ---- Preuzimanje ----

    private void download() {
        final int id = ++job;
        final JSONObject u = update;
        set(LOADING);
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok;
                try {
                    fetch(id, u);
                    ok = true;
                } catch (Exception e) {
                    ok = false;
                }
                final boolean done = ok;
                a.runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (id == job && !closed) set(done ? READY : FAILED);
                    }
                });
            }
        }).start();
    }

    private void fetch(final int id, JSONObject u) throws IOException {
        File dir = folder(a), target = file(a, u);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("mkdir");
        File part = File.createTempFile("apk", ".part", dir);
        HttpURLConnection c = (HttpURLConnection) new URL(u.optString("url")).openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(15000);
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            long done = 0, size = u.optLong("size"), shown = 0;
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(part)) {
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) {
                    if (id != job) throw new IOException("prekinuto");
                    out.write(b, 0, n);
                    done += n;
                    if (size > 0 && done > size) throw new IOException("prevelik fajl");
                    long now = System.currentTimeMillis();
                    if (now - shown < 50 && done != size) continue;
                    shown = now;
                    final long sofar = done;
                    a.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (id == job && dialog != null && state == LOADING) progress(sofar);
                        }
                    });
                }
            }
            if (!valid(part, u)) throw new IOException("ostecen fajl");
            if (!part.renameTo(target)) throw new IOException("rename");
        } finally {
            part.delete();
            c.disconnect();
        }
    }

    // ---- Instalacija ----

    private boolean allowed() { return a.getPackageManager().canRequestPackageInstalls(); }

    private void install() {
        if (!downloaded()) { // sistem je u medjuvremenu ispraznio kes
            set(FAILED);
            return;
        }
        if (!allowed()) {
            waiting = true;
            try {
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + a.getPackageName())));
            } catch (ActivityNotFoundException e) {
                a.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
            }
            return;
        }
        set(READY);
        PackageInstaller pi = a.getPackageManager().getPackageInstaller();
        try {
            if (session >= 0) pi.abandonSession(session); // prosli put nije potvrdjeno
        } catch (RuntimeException ignored) { }
        session = -1;
        try {
            File apk = file(a, update);
            PackageInstaller.SessionParams p =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setAppPackageName(a.getPackageName()); // samo ova aplikacija, potpis provjerava sistem
            p.setSize(apk.length());
            session = pi.createSession(p);
            try (PackageInstaller.Session s = pi.openSession(session)) {
                try (InputStream in = new FileInputStream(apk);
                     OutputStream out = s.openWrite("apk", 0, apk.length())) {
                    byte[] b = new byte[8192];
                    for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                    s.fsync(out);
                }
                // Sistem upisuje ishod u Intent, zato mora biti promjenljiv.
                s.commit(PendingIntent.getBroadcast(a, 4, new Intent(a, Result.class),
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
            }
        } catch (IOException | RuntimeException e) {
            set(FAILED);
        }
    }

    /** Ishod instalacije; nije dostupan drugim aplikacijama. */
    public static final class Result extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            Updater u = current;
            if (u == null || i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) != u.session) return;
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) u.a.startActivity(confirm);
            } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
                u.session = -1; // korisnik je odustao; dugme Instaliraj ostaje
                u.set(READY);
            } else if (status != PackageInstaller.STATUS_SUCCESS) {
                u.session = -1;
                file(c, u.update).delete();
                u.set(FAILED);
            }
        }
    }
}
