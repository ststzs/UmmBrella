package ba.kisobran.app;

import android.animation.ValueAnimator;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Obavjestenja sa likovima: tekst, slika i dugmad. Kad i o cemu se javlja odlucuje Reminder. */
final class Notices {
    /** Dugmad i ono sto pokrecu; oznaka obavjestenja je u adresi, da se ne mijesaju. */
    static final String GOT = "ba.kisobran.app.GOT", LATER = "ba.kisobran.app.LATER", AGAIN = "ba.kisobran.app.AGAIN",
            STARTED = "ba.kisobran.app.STARTED";
    static final String FORGET = "forget", DAY = "day";
    private static final long HOUR = 3600_000L;
    /** Duze odbrojavanje nikome ne treba. */
    private static final long COUNT = 3 * HOUR;

    /** Sta se javlja: mjesto, njegova prognoza i izgled. */
    static final class Item {
        /** Kao u Widget.PLACE. */
        final String key;
        final Card.Spot spot;

        Item(String key, Card.Spot spot) {
            this.key = key;
            this.spot = spot;
        }
    }

    static boolean fancy(Context c) { return Reminder.prefs(c).getBoolean("fancy", true); }

    private static String tr(Context c, Text.K k, Object... args) { return Text.get(Reminder.lang(c), k, args); }

    // ---- Sest vrsta ----

    /** Danas ili sutra; vise mjesta ide u jedno obavjestenje. */
    static void day(Context c, List<Item> items, boolean tomorrow) {
        if (items.size() > 1) {
            places(c, items, tomorrow);
            return;
        }
        Item i = items.get(0);
        Forecast f = i.spot.f;
        String lang = Reminder.lang(c), title, text = i.spot.name + " · " + hours(f, lang), more = i.spot.name + " · " + f.weather(lang);
        if (f.raincoat) {
            title = tr(c, Text.K.WEAR_RAINCOAT);
            more = text + " · " + f.subtitle(lang);
        } else if (f.blizzard()) {
            title = tr(c, Text.K.BLIZZARD);
            more = i.spot.name + " · " + f.subtitle(lang);
        } else if (tomorrow && f.answer == Forecast.YES) {
            title = tr(c, Text.K.TOMORROW_NEED);
        } else {
            title = Text.join(lang, f.answerText(lang), f.subtitle(lang));
        }
        if (tomorrow && (f.longTitle() || f.answer != Forecast.YES)) title = tr(c, Text.K.TOMORROW) + ": " + title;
        Notification.Builder b = start(c, title, text, i.key, tomorrow ? "tomorrow" : null);
        b.addAction(open(c, Text.K.HOURS, i.key, tomorrow ? "tomorrow" : "hours"));
        if (f.longTitle() && !tomorrow) b.addAction(open(c, Text.K.SHARE, i.key, "share"));
        else b.addAction(tomorrow ? send(c, Text.K.OKAY, GOT, "next" + i.key, "", "") : send(c, Text.K.IN_HOUR, LATER, i.key, DAY, i.key));
        Card.Kind kind = f.longTitle() ? Card.Kind.WIND : tomorrow ? Card.Kind.EVENING : Card.Kind.DAY;
        post(c, tomorrow ? "next" + i.key : i.key, b, new Card(c, kind, Collections.singletonList(i.spot), ""), more);
    }

    private static void places(Context c, List<Item> items, boolean tomorrow) {
        List<Item> all = new ArrayList<>(items);
        Collections.sort(all, new Comparator<Item>() { // prvo gdje treba; inace redom kao u aplikaciji
            @Override public int compare(Item a, Item b) { return b.spot.f.answer - a.spot.f.answer; }
        });
        String lang = Reminder.lang(c), title = all.get(0).spot.name + ": " + all.get(0).spot.f.title(lang);
        if (tomorrow) title = tr(c, Text.K.TOMORROW_AT, title);
        StringBuilder rest = new StringBuilder();
        List<Card.Spot> spots = new ArrayList<>();
        for (Item i : all) {
            if (spots.size() > 0) rest.append(rest.length() > 0 ? " · " : "").append(i.spot.name).append(": ").append(i.spot.f.title(lang));
            spots.add(i.spot);
        }
        String key = all.get(0).key, tag = tomorrow ? "next" : "places";
        Notification.Builder b = start(c, title, rest.toString(), key, tomorrow ? "tomorrow" : null);
        b.addAction(open(c, Text.K.HOURS, key, tomorrow ? "tomorrow" : "hours"));
        b.addAction(tomorrow ? send(c, Text.K.OKAY, GOT, tag, "", "") : send(c, Text.K.IN_HOUR, LATER, tag, DAY, ""));
        post(c, tag, b, new Card(c, Card.Kind.PLACES, spots, ""), rest.toString());
    }

    /** Prognoza se pogorsala. Ako kisa tek stize, obavjestenje odbrojava do nje. */
    static void change(Context c, Item i) {
        Forecast f = i.spot.f;
        String lang = Reminder.lang(c), changed = tr(c, Text.K.WEATHER_CHANGED, i.spot.name);
        long now = System.currentTimeMillis(), at = f.starts() * 1000;
        boolean ahead = f.hours != null && at > now;
        String title = f.longTitle() ? changed : ahead
                ? tr(c, Text.K.ARRIVES, tr(c, f.state.text()), String.format(Locale.ROOT, "%02d:00", f.fromHour)) : changed;
        String text = f.longTitle() ? f.subtitle(lang) : ahead ? changed : f.weather(lang);
        Notification.Builder b = start(c, title, text, i.key, null);
        b.addAction(open(c, Text.K.HOURS, i.key, "hours")).addAction(send(c, Text.K.OKAY, GOT, i.key, "", ""));
        if (ahead && at - now <= COUNT) {
            b.setUsesChronometer(true).setChronometerCountDown(true).setWhen(at);
            // Kad kisa pocne, brojac bi isao u minus, pa se tada skloni.
            alarm(c, STARTED, i.key, "", "", at);
        }
        String clock = "";
        if (ahead) {
            long local = now / 1000 + f.hours.offset;
            clock = String.format(Locale.ROOT, "%02d:%02d", local / 3600 % 24, local / 60 % 60);
        }
        Card.Kind kind = f.longTitle() ? Card.Kind.WIND : ahead ? Card.Kind.CHANGE : Card.Kind.DAY;
        post(c, i.key, b, new Card(c, kind, Collections.singletonList(i.spot), clock), f.longTitle() || !ahead ? i.spot.name + " · " + f.weather(lang) : text);
    }

    static void forget(Context c, Item i) {
        String text = tr(c, Text.K.FORGET_TEXT);
        Notification.Builder b = start(c, tr(c, Text.K.FORGET), text, i.key, null)
                .addAction(send(c, Text.K.HAVE_IT, GOT, FORGET, "", ""))
                .addAction(send(c, Text.K.IN_HOUR, LATER, FORGET, FORGET, i.key));
        post(c, FORGET, b, new Card(c, Card.Kind.FORGET, Collections.singletonList(i.spot), ""), text);
    }

    private static String hours(Forecast f, String lang) {
        String[] parts = f.weather(lang).split(" · ", 2);
        return parts[parts.length - 1];
    }

    // ---- Dugmad ----

    /** Obrada dodira na dugme i onoga sto je ono zakazalo. Vraca false ako treba ucitati prognozu. */
    static boolean handled(Context c, Intent intent) {
        String action = intent.getAction(), tag = tag(intent), what = intent.getStringExtra("what"), key = intent.getStringExtra("key");
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (GOT.equals(action)) {
            nm.cancel(tag, 1);
            return true;
        }
        if (LATER.equals(action)) {
            nm.cancel(tag, 1);
            alarm(c, AGAIN, tag, what, key, System.currentTimeMillis() + HOUR);
            return true;
        }
        if (STARTED.equals(action)) {
            for (StatusBarNotification s : nm.getActiveNotifications()) {
                if (!tag.equals(s.getTag()) || !s.getNotification().extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
                        || s.getNotification().when > System.currentTimeMillis() + 60_000L) continue;
                nm.notify(tag, s.getId(), Notification.Builder.recoverBuilder(c, s.getNotification())
                        .setUsesChronometer(false).setOnlyAlertOnce(true).build());
            }
            return true;
        }
        return false;
    }

    static boolean mine(Intent i) {
        String a = i.getAction();
        return GOT.equals(a) || LATER.equals(a) || AGAIN.equals(a) || STARTED.equals(a);
    }

    private static String tag(Intent i) { return i.getData() == null ? "" : i.getData().getSchemeSpecificPart(); }

    private static PendingIntent broadcast(Context c, String action, String tag, String what, String key) {
        return PendingIntent.getBroadcast(c, 6, new Intent(c, Reminder.class).setAction(action)
                .setData(Uri.fromParts("umbrella", tag, null)).putExtra("what", what).putExtra("key", key),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void alarm(Context c, String action, String tag, String what, String key, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = broadcast(c, action, tag, what, key);
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } catch (SecurityException e) { // bez dozvole za tacan alarm moze malo kasniti
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private static Notification.Action send(Context c, Text.K name, String action, String tag, String what, String key) {
        return new Notification.Action.Builder((Icon) null, tr(c, name), broadcast(c, action, tag, what, key)).build();
    }

    private static Notification.Action open(Context c, Text.K name, String key, String todo) {
        return new Notification.Action.Builder((Icon) null, tr(c, name), screen(c, key, todo)).build();
    }

    /** Otvara aplikaciju na tom mjestu, a uz todo i odgovarajuci prozor. */
    private static PendingIntent screen(Context c, String key, String todo) {
        Intent i = new Intent(c, Screen.class).setAction(Widget.PLACE + "/" + key + "/" + todo).putExtra(Widget.PLACE, key)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (todo != null) i.putExtra(MainActivity.TODO, todo);
        return PendingIntent.getActivity(c, 2, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    // ---- Slanje ----

    private static Notification.Builder start(Context c, String title, String text, String key, String todo) {
        return new Notification.Builder(c, Reminder.CHANNEL).setSmallIcon(R.drawable.ic_notify).setColor(0xFF1E5AA8)
                .setContentTitle(title).setContentText(text).setContentIntent(screen(c, key, todo))
                .setShowWhen(true).setAutoCancel(true);
    }

    private static void post(Context c, String tag, Notification.Builder b, Card card, String more) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        Reminder.channel(c, nm);
        try {
            float dp = Math.min(3, Math.max(2, c.getResources().getDisplayMetrics().density));
            Notification.BigPictureStyle style = new Notification.BigPictureStyle().setSummaryText(more)
                    .bigLargeIcon((Icon) null).bigPicture(card.still(dp));
            b.setLargeIcon(card.thumb(Math.round(48 * dp)));
            if (Build.VERSION.SDK_INT >= 31) {
                style.setContentDescription(more);
                Icon moving = ValueAnimator.areAnimatorsEnabled() ? moving(c, tag, card) : null;
                if (moving != null) style.bigPicture(moving);
            }
            b.setStyle(style);
        } catch (RuntimeException | OutOfMemoryError e) { // bolje bez slike nego bez obavjestenja
            b.setLargeIcon((Icon) null).setStyle(new Notification.BigTextStyle().bigText(more));
        }
        nm.notify(tag, 1, b.build());
    }

    /** Pokretne slike u obavjestenju postoje od Androida 12, i to samo preko adrese. */
    private static Icon moving(Context c, String tag, Card card) {
        File dir = Shared.notices(c);
        dir.mkdirs();
        long now = System.currentTimeMillis();
        File[] old = dir.listFiles();
        // Slika se cita dok god je obavjestenje na telefonu, pa se brise tek kad je zamijenjena ili stara.
        String mark = Integer.toHexString(tag.hashCode()) + "-";
        if (old != null) for (File f : old) {
            if (f.getName().startsWith(mark) || now - f.lastModified() > 72 * HOUR) f.delete();
        }
        File f = new File(dir, mark + now + ".webp");
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(card.moving(2.5f));
        } catch (IOException | IllegalArgumentException e) {
            f.delete();
            return null; // ostaje mirna slika
        }
        return Icon.createWithContentUri(Shared.notice(f));
    }

    private Notices() { }
}
