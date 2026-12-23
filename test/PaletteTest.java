package ba.kisobran.app;
public class PaletteTest {
    static double c(int v) { double x = v / 255.0; return x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); }
    public static void main(String[] a) {
        if (Palette.NAMES.length != Palette.COLORS.length) throw new AssertionError("imena");
        for (int[][] theme : Palette.COLORS) {
            if (theme.length != 3) throw new AssertionError("odgovori");
            for (int[] g : theme) for (int x : g) {
                double k = 1.05 / (0.2126 * c(x >> 16 & 255) + 0.7152 * c(x >> 8 & 255) + 0.0722 * c(x & 255) + 0.05);
                if (g.length != 2 || k < 4.5) throw new AssertionError(Integer.toHexString(x) + " kontrast " + k);
            }
        }
        int seen = 0;
        for (int i : Palette.ORDER) seen |= 1 << i;
        if (Palette.ORDER.length != Palette.COLORS.length || seen != (1 << Palette.COLORS.length) - 1
                || Palette.NAMES[Palette.DEFAULT] != Text.K.SUNSET || Palette.valid(9) != Palette.DEFAULT) throw new AssertionError("redoslijed");
        System.out.println("ok  Zalazak je prvi i podrazumijevan");
        System.out.println("ok  bijeli tekst citljiv na svim temama");
    }
}
