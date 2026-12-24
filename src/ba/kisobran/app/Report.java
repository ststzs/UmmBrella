package ba.kisobran.app;

import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * Prijava problema iz aplikacije u Google obrazac. Bez Android zavisnosti.
 * Dok adresa nije upisana, prijava se umjesto toga dijeli kroz bilo koju aplikaciju na telefonu.
 */
final class Report {
    /** https://docs.google.com/forms/d/e/.../formResponse */
    static String form = "";
    /** Polja obrasca (entry.123...): vrsta, poruka, podaci. */
    static String[] entries = {"", "", ""};

    static boolean direct() { return !form.isEmpty(); }

    static String body(String[] values) throws IOException {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) s.append('&');
            s.append(URLEncoder.encode(entries[i], "UTF-8")).append('=').append(URLEncoder.encode(values[i], "UTF-8"));
        }
        return s.toString();
    }

    /** Mrezni poziv, ne smije na glavnu nit. */
    static boolean send(String kind, String message, String data) {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(form).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(10000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream out = c.getOutputStream()) {
                out.write(body(new String[]{kind, message, data}).getBytes("UTF-8"));
            }
            int code = c.getResponseCode();
            c.disconnect();
            return code == 200;
        } catch (IOException e) {
            return false;
        }
    }
}
