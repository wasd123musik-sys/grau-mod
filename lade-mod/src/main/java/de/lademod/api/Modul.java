package de.lademod.api;

/** Ein nachladbares Modul. Alles wird ueber den Kontext angemeldet und beim Ausschalten automatisch entfernt. */
public interface Modul {
    void start(Kontext k) throws Exception;

    /** Wird beim Ausschalten, Aktualisieren und Deinstallieren aufgerufen. */
    default void stopp(Kontext k) throws Exception {
    }
}
