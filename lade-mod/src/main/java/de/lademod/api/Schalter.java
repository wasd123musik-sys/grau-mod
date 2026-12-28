package de.lademod.api;

/** An/Aus-Einstellung, erscheint im Einstellungs-Menue des Moduls und wird gespeichert. */
public final class Schalter {
    public final String id;
    public final String name;
    private final Kontext k;
    private boolean an;

    Schalter(Kontext k, String id, String name, boolean standard) {
        this.k = k;
        this.id = id;
        this.name = name;
        String w = k.wert("schalter." + id);
        this.an = w == null ? standard : Boolean.parseBoolean(w);
    }

    public boolean an() {
        return an;
    }

    public void setzen(boolean neu) {
        an = neu;
        k.merken("schalter." + id, Boolean.toString(neu));
    }

    public boolean umschalten() {
        setzen(!an);
        return an;
    }
}
