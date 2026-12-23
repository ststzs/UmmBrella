package ba.kisobran.app;

import android.content.res.AssetManager;
import android.graphics.Typeface;

/** Slova u aplikaciji. Sto font nema (arapski, hindi, kineski), telefon dopuni svojim slovima. */
final class Font {
    /** Imena se ne prevode; prvi je font telefona. */
    static final String[] NAMES = {"", "Nunito", "Montserrat", "Literata", "Caveat", "Pixelify"};
    private static final int PIXEL = 5;
    private static final Typeface[][] LOADED = new Typeface[NAMES.length][2];

    /** Pixelify nema sva ruska i kazaska slova, pa bi rijeci bile od dva fonta. */
    static boolean fits(int font, String lang) { return font != PIXEL || !(lang.equals("kk") || lang.equals("ru")); }

    static int valid(int font, String lang) {
        return font >= 0 && font < NAMES.length && fits(font, lang) ? font : 0;
    }

    static Typeface get(AssetManager assets, int font, boolean bold) {
        Typeface plain = bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT;
        if (font == 0) return plain;
        int b = bold ? 1 : 0;
        if (LOADED[font][b] == null) {
            Typeface t = new Typeface.Builder(assets, "fonts/" + NAMES[font].toLowerCase(java.util.Locale.ROOT)
                    + (bold ? "-bold.ttf" : "-regular.ttf")).setWeight(bold ? 700 : 400).setItalic(false).build();
            LOADED[font][b] = t == null ? plain : t;
        }
        return LOADED[font][b];
    }

    private Font() { }
}
