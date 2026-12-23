package ba.kisobran.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

/** Ikonica aplikacije na pocetnom ekranu telefona. */
final class AppIcon {
    /** Ulazi iz manifesta; prvi je pocetni. */
    private static final String[] ENTRIES = {"MainActivity", "IconSunset", "IconNight", "IconSun", "IconStorm", "IconLine"};
    static final int[] IMAGES = {R.mipmap.ic_launcher, R.mipmap.ic_app_sunset, R.mipmap.ic_app_night,
            R.mipmap.ic_app_sun, R.mipmap.ic_app_storm, R.mipmap.ic_app_line};

    static int valid(int icon) { return icon >= 0 && icon < IMAGES.length ? icon : 0; }

    /** Prvo ukljuci izabrani ulaz pa ugasi ostale, da aplikacija nijednog trenutka ne ostane bez ikonice. */
    static void apply(Context c, int icon) {
        set(c, icon, true);
        for (int i = 0; i < ENTRIES.length; i++) if (i != icon) set(c, i, false);
    }

    private static void set(Context c, int i, boolean on) {
        PackageManager pm = c.getPackageManager();
        ComponentName name = new ComponentName(c.getPackageName(), "ba.kisobran.app." + ENTRIES[i]);
        int now = pm.getComponentEnabledSetting(name);
        boolean isOn = now == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT ? i == 0
                : now == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        if (isOn == on) return;
        pm.setComponentEnabledSetting(name, on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
    }

    private AppIcon() { }
}
