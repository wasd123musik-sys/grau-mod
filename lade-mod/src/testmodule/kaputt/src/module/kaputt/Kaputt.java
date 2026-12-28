package module.kaputt;

import de.lademod.api.Kontext;
import de.lademod.api.Modul;

public final class Kaputt implements Modul {
    private int n = 0;

    @Override
    public void start(Kontext k) {
        k.jedenTick(mc -> {
            if (++n > 5) {
                throw new IllegalStateException("Absicht");
            }
        });
    }
}
