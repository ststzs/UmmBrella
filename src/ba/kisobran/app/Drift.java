package ba.kisobran.app;

/**
 * Kretanje mjesta pod prstom i poslije njega. Bez Android zavisnosti.
 * at je polozaj izabranog mjesta u sirinama ekrana: 0 je sredina, a negativno znaci pomjereno ulijevo.
 */
final class Drift {
    /** Koliko vjetar nagne ikonicu: predznak je strana na koju se krece, a oko 1 je jak vjetar. */
    static final class Lean {
        float bend, flip;
        private float bendSpeed, flipSpeed;

        private void step(float to, float dt) {
            bendSpeed += (230 * (to - bend) - 13 * bendSpeed) * dt;
            bend += bendSpeed * dt;
            // Izvrne se na jakom vjetru, a vrati tek kad dovoljno oslabi.
            float over = Math.abs(bend) > (flip > 0.5f ? 0.55f : 0.9f) ? 1 : 0;
            flipSpeed += (420 * (over - flip) - 20 * flipSpeed) * dt;
            flip += flipSpeed * dt;
        }

        private boolean calm() {
            return Math.abs(bend) < 0.01f && Math.abs(bendSpeed) < 0.1f && Math.abs(flip) < 0.01f && Math.abs(flipSpeed) < 0.1f;
        }
    }

    private static final float STEP = 1 / 240f;
    /** Dio ekrana, odnosno brzina u ekranima u sekundi, dovoljni za prelazak. */
    private static final float FAR = 0.35f, FAST = 0.9f;

    float at, speed;
    Lean main = new Lean(), other = new Lean();
    boolean held;
    private float base, finger, moved;
    private boolean left, right;

    /** left i right: da li na toj strani postoji susjedno mjesto. */
    void grab(boolean left, boolean right) {
        this.left = left;
        this.right = right;
        held = true;
        base = finger = at;
        moved = 0;
    }

    /** moved je put prsta u sirinama ekrana. */
    void drag(float moved) {
        this.moved = moved;
        finger = base + moved;
        if (finger > 0 ? !left : !right) finger *= 0.35f; // nema dalje, pa se opire
        finger = Math.max(-1, Math.min(1, finger));
    }

    /** Vraca +1 za sljedece mjesto, -1 za prethodno ili 0 kad se ostaje. */
    int release(float fingerSpeed) {
        held = false;
        float way = finger;
        if (Math.abs(fingerSpeed) > FAST) {
            // Brz potez vazi kuda je povucen, i kad mjesto od proslog poteza jos nije stiglo do sredine.
            if (fingerSpeed * moved <= 0) return 0;
            way = moved;
        } else if (Math.abs(finger) < FAR) return 0;
        return !(way > 0 ? left : right) ? 0 : way < 0 ? 1 : -1;
    }

    /** Prst je prekinut (npr. poziv), pa se sve vraca. */
    void drop() { held = false; }

    /** Susjed postaje izabran: ostaje gdje jeste, samo se racuna od njega. */
    void turn(int step) {
        at += step;
        Lean l = main;
        main = other;
        other = l;
    }

    /** Polozaj susjeda koji se vidi. */
    float beside() { return at > 0 ? at - 1 : at + 1; }

    void step(float seconds) {
        for (float t = Math.min(seconds, 0.1f); t > 0; t -= STEP) step1(Math.min(t, STEP));
    }

    private void step1(float dt) {
        if (held) {
            float old = at;
            at += (finger - at) * Math.min(1, dt * 38);
            speed += ((at - old) / dt - speed) * Math.min(1, dt * 85);
        } else {
            speed += (-150 * at - 21 * speed) * dt;
            at += speed * dt;
        }
        main.step(wind(at), dt);
        other.step(wind(beside()), dt);
    }

    private float wind(float where) {
        float pull = held ? limit(where * 1.9f, 1.25f) : 0;
        return limit(pull + speed * 0.2f, 1.35f);
    }

    private static float limit(float x, float most) { return Math.max(-most, Math.min(most, x)); }

    boolean calm() {
        return !held && Math.abs(at) < 0.002f && Math.abs(speed) < 0.02f && main.calm();
    }
}
