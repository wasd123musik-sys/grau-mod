package de.lademod;

import de.lademod.api.Modul;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Eigener Klassenlader pro Modul-Fassung. Haelt alles im Speicher, damit die Datei unter Windows nicht
 * gesperrt ist und alte Fassungen nach dem Entladen verschwinden.
 */
final class ModulKlassen extends ClassLoader {
    private static final int MAX_ENTPACKT = 64 << 20;
    private final Map<String, byte[]> inhalt = new HashMap<>();

    ModulKlassen(String id, byte[] jar) throws IOException {
        super("lademod-" + id, Modul.class.getClassLoader());
        long summe = 0;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(jar))) {
            for (ZipEntry e; (e = zip.getNextEntry()) != null; ) {
                if (e.isDirectory()) {
                    continue;
                }
                byte[] b = zip.readNBytes(MAX_ENTPACKT);
                summe += b.length;
                if (summe >= MAX_ENTPACKT) {
                    throw new IOException("Modul ist zu gross");
                }
                inhalt.put(e.getName(), b);
            }
        }
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        byte[] b = inhalt.get(name.replace('.', '/') + ".class");
        if (b == null) {
            throw new ClassNotFoundException(name);
        }
        return defineClass(name, b, 0, b.length);
    }

    @Override
    public InputStream getResourceAsStream(String name) {
        byte[] b = inhalt.get(name);
        return b != null ? new ByteArrayInputStream(b) : super.getResourceAsStream(name);
    }

    Modul erzeugen(String klasse) throws ReflectiveOperationException {
        Class<?> c = Class.forName(klasse, true, this);
        if (c.getClassLoader() != this) {
            throw new ClassNotFoundException(klasse + " kommt nicht aus dem Modul");
        }
        return c.asSubclass(Modul.class).getDeclaredConstructor().newInstance();
    }
}
