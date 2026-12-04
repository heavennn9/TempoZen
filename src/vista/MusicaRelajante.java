package vista;

import javax.sound.sampled.*;
import java.util.Random;

/**
 * Música ambiental relajante generada por código (acordes suaves + campanitas).
 * No usa archivos externos ni música con derechos de autor.
 */
public class MusicaRelajante {
    private static final float SR = 22050f;

    private byte[] ciclo;                 // un ciclo completo (~48 s) que se repite
    private volatile boolean sonando = false;
    private volatile float volumen = 0.5f;
    private int generacion = 0;

    public synchronized void iniciar() {
        if (sonando) return;
        sonando = true;
        final int id = ++generacion;
        Thread hilo = new Thread(() -> reproducir(id), "musica-relajante");
        hilo.setDaemon(true);
        hilo.start();
    }

    public synchronized void detener() { sonando = false; }

    public void setVolumen(float v) { volumen = Math.max(0f, Math.min(1f, v)); }
    public boolean isSonando()      { return sonando; }

    private void reproducir(int id) {
        try {
            if (ciclo == null) ciclo = generarCiclo();
            AudioFormat af = new AudioFormat(SR, 16, 1, true, false);
            try (SourceDataLine linea = AudioSystem.getSourceDataLine(af)) {
                linea.open(af, 8192);
                linea.start();
                byte[] trozo = new byte[2048];
                int pos = 0;
                while (sonando && id == generacion) {
                    float v = volumen * volumen;   // el volumen se siente más natural así
                    for (int i = 0; i < trozo.length; i += 2) {
                        short s = (short) ((ciclo[pos] & 0xff) | (ciclo[pos + 1] << 8));
                        s = (short) (s * v);
                        trozo[i] = (byte) (s & 0xff);
                        trozo[i + 1] = (byte) ((s >> 8) & 0xff);
                        pos += 2;
                        if (pos >= ciclo.length) pos = 0;
                    }
                    linea.write(trozo, 0, trozo.length);
                }
                linea.flush();
            }
        } catch (Exception e) {
            // sin audio disponible: la app sigue funcionando sin música
        } finally {
            synchronized (this) { if (id == generacion) sonando = false; }
        }
    }

    /** Genera un ciclo de música que se repite sin cortes (16 bits, mono, 22050 Hz). */
    public static byte[] generarCiclo() {
        final double durAcorde = 12.0;
        double[][] acordes = {
            {110.00, 164.81, 220.00, 261.63, 329.63},   // La menor
            { 87.31, 130.81, 174.61, 220.00, 261.63},   // Fa mayor
            {130.81, 196.00, 261.63, 329.63, 392.00},   // Do mayor
            { 98.00, 146.83, 196.00, 246.94, 293.66}    // Sol mayor
        };
        int len = (int) (SR * durAcorde);
        int n = len * acordes.length;
        int ventana = (int) (len * 1.5);
        double[] mezcla = new double[n];
        Random rnd = new Random(42);

        for (int a = 0; a < acordes.length; a++) {
            int inicio = a * len - (ventana - len) / 2;
            for (double f : acordes[a]) {
                for (double det : new double[] {-0.4, 0.4}) {
                    double fr = f + det;
                    double fase = rnd.nextDouble() * 2 * Math.PI;
                    for (int i = 0; i < ventana; i++) {
                        double env = Math.sin(Math.PI * i / ventana);
                        env *= env;
                        double t = i / (double) SR;
                        double lfo = 1 + 0.15 * Math.sin(2 * Math.PI * 0.1 * t + fase);
                        double v = Math.sin(2 * Math.PI * fr * t + fase) * 0.8
                                 + Math.sin(2 * Math.PI * 2 * fr * t) * 0.12;
                        int idx = ((inicio + i) % n + n) % n;
                        mezcla[idx] += v * env * lfo;
                    }
                }
            }
        }

        // campanitas suaves en escala pentatónica
        double[] notas = {440.00, 523.25, 587.33, 659.25, 783.99, 880.00};
        int campanas = 14, largo = (int) (SR * 4);
        for (int c = 0; c < campanas; c++) {
            double f = notas[rnd.nextInt(notas.length)];
            int inicio = rnd.nextInt(n);
            double amp = 0.9 + rnd.nextDouble() * 0.5;
            for (int i = 0; i < largo; i++) {
                double t = i / (double) SR;
                double env = (1 - Math.exp(-t * 40)) * Math.exp(-t * 1.2);
                mezcla[(inicio + i) % n] += Math.sin(2 * Math.PI * f * t) * env * amp;
            }
        }

        double max = 1e-9;
        for (double m : mezcla) max = Math.max(max, Math.abs(m));
        byte[] salida = new byte[n * 2];
        for (int i = 0; i < n; i++) {
            short s = (short) (mezcla[i] / max * 0.6 * Short.MAX_VALUE);
            salida[2 * i] = (byte) (s & 0xff);
            salida[2 * i + 1] = (byte) ((s >> 8) & 0xff);
        }
        return salida;
    }
}
