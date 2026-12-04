package vista;

import javax.sound.sampled.*;
import javax.swing.Timer;

/** Avisa con parpadeos muy suaves y/o un tono de bajo volumen. */
public class NotificadorVisualSuave implements NotificadorAccesible {
    public static final String VISUAL = "Visual suave";
    public static final String SONIDO = "Sonido bajo";
    public static final String AMBOS  = "Visual + sonido";
    public static final String SILENCIO = "Silencio";

    private final PanelProgreso panel;
    private float intensidadBrillo = 0f;
    private boolean parpadeoActivo = false;
    private String tipoAlerta = VISUAL;

    public NotificadorVisualSuave(PanelProgreso panel) {
        this.panel = panel;
    }

    @Override
    public void notificarInicio() {
        if (usaVisual()) aplicarTransicion(1, 0.35f);
    }

    @Override
    public void notificarFin() {
        if (usaVisual()) aplicarTransicion(2, 0.8f);
        if (usaSonido()) reproducirTono();
    }

    @Override
    public void cambiarAlerta(String tipo) {
        this.tipoAlerta = tipo;
    }

    /** Sube y baja el brillo del panel con una curva suave (sin cambios bruscos). */
    public void aplicarTransicion() {
        aplicarTransicion(2, 0.8f);
    }

    private void aplicarTransicion(int pulsos, float maximo) {
        if (parpadeoActivo) return;
        parpadeoActivo = true;
        final int total = 70;
        final int[] frame = {0};
        Timer t = new Timer(25, null);
        t.addActionListener(e -> {
            frame[0]++;
            double s = Math.sin(Math.PI * pulsos * frame[0] / total);
            intensidadBrillo = (float) (maximo * s * s);
            panel.setBrillo(intensidadBrillo);
            if (frame[0] >= total) {
                intensidadBrillo = 0f;
                panel.setBrillo(0f);
                parpadeoActivo = false;
                t.stop();
            }
        });
        t.start();
    }

    private boolean usaVisual() { return tipoAlerta.equals(VISUAL) || tipoAlerta.equals(AMBOS); }
    private boolean usaSonido() { return tipoAlerta.equals(SONIDO) || tipoAlerta.equals(AMBOS); }

    private void reproducirTono() {
        Thread hilo = new Thread(() -> {
            try {
                float sr = 22050f;
                int n = (int) (sr * 0.9);
                byte[] buf = new byte[n * 2];
                for (int i = 0; i < n; i++) {
                    double t = i / sr;
                    double env = Math.sin(Math.PI * i / n);
                    env *= env;
                    double v = Math.sin(2 * Math.PI * 392 * t) * 0.5
                             + Math.sin(2 * Math.PI * 588 * t) * 0.25;
                    short s = (short) (v * env * 0.18 * Short.MAX_VALUE);
                    buf[2 * i] = (byte) (s & 0xff);
                    buf[2 * i + 1] = (byte) ((s >> 8) & 0xff);
                }
                AudioFormat af = new AudioFormat(sr, 16, 1, true, false);
                try (SourceDataLine linea = AudioSystem.getSourceDataLine(af)) {
                    linea.open(af, buf.length);
                    linea.start();
                    linea.write(buf, 0, buf.length);
                    linea.drain();
                }
            } catch (Exception ex) {
                // si no hay audio disponible, el aviso visual igual funciona
            }
        });
        hilo.setDaemon(true);
        hilo.start();
    }
}
