package ba.kisobran.app;

/** Teme: za svaku temu i odgovor (NO, MAYBE, YES) gornja i donja boja gradijenta. */
final class Palette {
    static final Text.K[] NAMES = {Text.K.SKY, Text.K.SUNSET, Text.K.NATURE, Text.K.MIDNIGHT};

    static final int[][][] COLORS = {
        {{0xFF9A3412, 0xFFC2570C}, {0xFF38435C, 0xFF66748A}, {0xFF0F2A5C, 0xFF2A6DB8}},
        {{0xFF6D1B5A, 0xFFC44A2C}, {0xFF43395F, 0xFF7A6388}, {0xFF1B1F5E, 0xFF5B4BB5}},
        {{0xFF0B5F8A, 0xFF2B7A4B}, {0xFF36474F, 0xFF62716A}, {0xFF12324A, 0xFF1C6C75}},
        {{0xFF1F0B05, 0xFFC2410C}, {0xFF0F1218, 0xFF4B5563}, {0xFF080D26, 0xFF1D4ED8}}
    };

    /** Redoslijed u izboru. Broj teme se cuva u postavkama, zato se gornji nizovi ne premjestaju. */
    static final int[] ORDER = {1, 0, 2, 3};
    static final int DEFAULT = ORDER[0];

    static int valid(int theme) { return theme >= 0 && theme < COLORS.length ? theme : DEFAULT; }
}
