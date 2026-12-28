package de.lademod;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Liest aus genau einem Repo. Braucht keine Anmeldung und keinen Schluessel, weil das Repo oeffentlich ist. */
public final class GitHub {
    public static final String REPO = "wasd123musik-sys/grau-mod";
    /** Zweig mit den fertig gebauten Modulen (nur fuer Tests umstellbar). */
    public static final String ZWEIG = System.getProperty("lademod.zweig", "module");
    private static final int MAX_INDEX = 1 << 20;
    private static final int MAX_JAR = 8 << 20;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private GitHub() {
    }

    private static byte[] holen(String url, int max) throws IOException, InterruptedException {
        HttpRequest anfrage = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "Lade-Mod (Minecraft)")
                .GET().build();
        HttpResponse<InputStream> antwort = HTTP.send(anfrage, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = antwort.body()) {
            if (antwort.statusCode() != 200) {
                throw new IOException("GitHub antwortet mit " + antwort.statusCode());
            }
            byte[] daten = in.readNBytes(max + 1);
            if (daten.length > max) {
                throw new IOException("Datei ist zu gross");
            }
            return daten;
        }
    }

    /** Kennung des neuesten Standes im Modul-Zweig. Zaehlt nicht zum API-Limit von GitHub. */
    public static String neuesterStand() throws IOException, InterruptedException {
        String text = new String(holen("https://github.com/" + REPO + ".git/info/refs?service=git-upload-pack",
                MAX_INDEX), StandardCharsets.ISO_8859_1);
        Matcher m = Pattern.compile("([0-9a-f]{40}) refs/heads/" + Pattern.quote(ZWEIG) + "\n").matcher(text);
        if (!m.find()) {
            throw new IOException("Zweig \"" + ZWEIG + "\" gibt es nicht");
        }
        return m.group(1);
    }

    private static String datei(String stand, String name) {
        return "https://raw.githubusercontent.com/" + REPO + "/" + stand + "/" + name;
    }

    public static List<Info> index(String stand) throws IOException, InterruptedException {
        JsonObject o = JsonParser.parseString(new String(holen(datei(stand, "index.json"), MAX_INDEX),
                StandardCharsets.UTF_8)).getAsJsonObject();
        List<Info> liste = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("module")) {
            try {
                liste.add(Info.lesen(e.getAsJsonObject()));
            } catch (RuntimeException ex) {
                LadeModClient.LOG.warn("Modul-Eintrag uebersprungen: {}", ex.toString());
            }
        }
        return liste;
    }

    /** Laedt ein Modul und prueft, dass es genau die Datei aus dem Index ist. */
    public static byte[] modul(String stand, Info info) throws IOException, InterruptedException {
        byte[] daten = holen(datei(stand, info.id() + ".jar"), MAX_JAR);
        if (!sha256(daten).equals(info.sha256())) {
            throw new IOException("Datei ist beschaedigt (Pruefsumme falsch)");
        }
        return daten;
    }

    public static String sha256(byte[] daten) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(daten));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
