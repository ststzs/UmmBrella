package ba.kisobran.app;
public class DriftTest {
    static void ok(String what, boolean x) { if (!x) throw new AssertionError(what); System.out.println("ok  " + what); }
    static void run(Drift d, float s) { for (float t = 0; t < s; t += 1 / 60f) d.step(1 / 60f); }
    static Drift pull(float to, boolean l, boolean r) { Drift d = new Drift(); d.grab(l, r); for (int i = 1; i <= 20; i++) { d.drag(to * i / 20); d.step(1 / 60f); } return d; }
    public static void main(String[] a) {
        Drift d = pull(-0.2f, true, true); ok("prati prst ulijevo", d.at < -0.15f && d.main.bend < -0.2f && d.main.flip < 0.1f);
        ok("mali povlak se vraca", d.release(0) == 0); run(d, 3); ok("smiri se u sredini", d.calm());
        d = pull(0.2f, true, true); ok("isto udesno", d.at > 0.15f && d.main.bend > 0.2f);
        d = pull(-0.6f, true, true); run(d, 0.4f); ok("jak vjetar izvrne kisobran", d.main.flip > 0.8f && d.main.flip < 1.3f);
        float before = d.beside(); ok("dalek povlak ide na sljedece", d.release(0) == 1); d.turn(1); ok("bez skoka pri prelasku", Math.abs(d.at - before) < 1e-5f);
        run(d, 3); ok("i sljedece se smiri", d.calm() && Math.abs(d.at) < 0.01f);
        ok("prethodno", pull(0.5f, true, true).release(0) == -1);
        ok("brz kratak potez prelazi", pull(-0.15f, true, true).release(-2) == 1); ok("trzaj nazad ostaje", pull(-0.5f, true, true).release(2) == 0);
        d = pull(-0.8f, true, false); ok("na kraju se opire", d.at > -0.3f && d.release(-3) == 0); ok("na pocetku se opire", pull(0.8f, false, true).release(3) == 0);
        d = pull(-0.5f, true, true); d.release(0); d.turn(1); run(d, 0.1f); float at = d.at; d.grab(true, true); d.step(1 / 60f); ok("hvatanje usred kretanja ne skace", Math.abs(d.at - at) < 0.05f);
        d = pull(-0.3f, true, true); d.release(-2); d.turn(1); d.grab(true, true); for (int i = 1; i <= 5; i++) { d.drag(-0.06f * i); d.step(1 / 60f); } ok("dva brza poteza zaredom", d.at > 0 && d.release(-3) == 1); d.turn(1); run(d, 3); ok("i poslije toga miran", d.calm());
        d = pull(-5, true, true); run(d, 1); ok("nikad dalje od jednog mjesta", d.at >= -1.01f);
        for (float hz : new float[]{30, 60, 120}) { d = pull(-0.6f, true, true); d.release(0); d.turn(1); float top = 0; for (int i = 0; i < hz * 2; i++) { d.step(1 / hz); top = Math.max(top, Math.abs(d.main.bend)); } ok("stabilno na " + (int) hz + " Hz", top < 2 && Math.abs(d.at) < 0.01f); }
    }
}
