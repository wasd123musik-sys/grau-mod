package de.lademod.api;

/** Schieberegler, erscheint im Einstellungs-Menue des Moduls und wird gespeichert. */
public final class Regler {
    public final String id;
    public final String name;
    public final double min;
    public final double max;
    public final double schritt;
    private final Kontext k;
    private double wert;

    Regler(Kontext k, String id, String name, double min, double max, double schritt, double standard) {
        if (!(max > min) || !(schritt > 0)) {
            throw new IllegalArgumentException("Regler " + id + ": max muss groesser als min sein, schritt groesser als 0");
        }
        this.k = k;
        this.id = id;
        this.name = name;
        this.min = min;
        this.max = max;
        this.schritt = schritt;
        double w = standard;
        String s = k.wert("regler." + id);
        if (s != null) {
            try {
                w = Double.parseDouble(s);
            } catch (NumberFormatException e) {
                w = standard;
            }
        }
        this.wert = runden(w);
    }

    private double runden(double w) {
        if (Double.isNaN(w)) {
            return min;
        }
        double r = min + Math.round((w - min) / schritt) * schritt;
        r = Math.round(r * 10000d) / 10000d;
        return Math.max(min, Math.min(max, r));
    }

    public double wert() {
        return wert;
    }

    public void setzen(double neu) {
        double r = runden(neu);
        if (r != wert) {
            wert = r;
            k.merken("regler." + id, Double.toString(r));
        }
    }

    public String text() {
        return wert == Math.rint(wert) ? Long.toString((long) wert) : Double.toString(wert).replace('.', ',');
    }
}
