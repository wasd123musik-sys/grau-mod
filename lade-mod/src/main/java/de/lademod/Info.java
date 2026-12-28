package de.lademod;

import com.google.gson.JsonObject;

import java.util.regex.Pattern;

/** Beschreibung eines Moduls aus index.json (GitHub) bzw. aus der eigenen Statusdatei. */
public record Info(String id, String name, String beschreibung, String version, String neu,
                   String klasse, int api, String minecraft, String sha256, String stand) {
    private static final Pattern ID = Pattern.compile("[a-z0-9][a-z0-9-]{0,39}");
    private static final Pattern KLASSE = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+");
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");

    /** Liest und prueft einen Eintrag. Wirft eine Ausnahme, wenn etwas nicht stimmt. */
    public static Info lesen(JsonObject o) {
        Info i = new Info(text(o, "id", 40), text(o, "name", 60), text(o, "beschreibung", 400),
                text(o, "version", 20), text(o, "neu", 400), text(o, "klasse", 200),
                o.get("api").getAsInt(), text(o, "minecraft", 20), text(o, "sha256", 64), text(o, "stand", 64));
        if (!ID.matcher(i.id).matches() || !KLASSE.matcher(i.klasse).matches() || !HASH.matcher(i.sha256).matches()
                || i.stand.isEmpty() || i.name.isEmpty()) {
            throw new IllegalArgumentException("Ungueltiger Modul-Eintrag: " + i.id);
        }
        return i;
    }

    private static String text(JsonObject o, String feld, int max) {
        String s = o.has(feld) ? o.get(feld).getAsString() : "";
        return s.length() > max ? s.substring(0, max) : s;
    }

    public JsonObject schreiben() {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("name", name);
        o.addProperty("beschreibung", beschreibung);
        o.addProperty("version", version);
        o.addProperty("neu", neu);
        o.addProperty("klasse", klasse);
        o.addProperty("api", api);
        o.addProperty("minecraft", minecraft);
        o.addProperty("sha256", sha256);
        o.addProperty("stand", stand);
        return o;
    }
}
