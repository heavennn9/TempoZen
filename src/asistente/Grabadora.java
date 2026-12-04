package asistente;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.function.Consumer;

/** Graba desde el micrófono y se detiene sola cuando el usuario deja de hablar. */
public class Grabadora {
    public static final AudioFormat FORMATO = new AudioFormat(16000f, 16, 1, true, false);
    private volatile boolean detener = false;

    public static boolean hayMicrofono() {
        try {
            return AudioSystem.isLineSupported(new DataLine.Info(TargetDataLine.class, FORMATO));
        } catch (Exception e) {
            return false;
        }
    }

    /** Termina la grabación ahora mismo (por ejemplo si el usuario vuelve a pulsar el atajo). */
    public void detener() { detener = true; }

    /** Graba en otro hilo y entrega el WAV (o null si no se escuchó nada). */
    public void grabar(Consumer<byte[]> alTerminar) {
        detener = false;
        Thread h = new Thread(() -> alTerminar.accept(capturar()), "grabadora");
        h.setDaemon(true);
        h.start();
    }

    private byte[] capturar() {
        try (TargetDataLine linea = AudioSystem.getTargetDataLine(FORMATO)) {
            linea.open(FORMATO);
            linea.start();
            ByteArrayOutputStream pcm = new ByteArrayOutputStream();
            byte[] buf = new byte[640];                    // 20 ms de audio
            long inicio = System.currentTimeMillis();
            long ultimaVoz = inicio;
            double ruido = 0;
            boolean hablo = false;
            while (!detener) {
                int n = linea.read(buf, 0, buf.length);
                if (n <= 0) continue;
                pcm.write(buf, 0, n);
                double nivel = rms(buf, n);
                long ahora = System.currentTimeMillis();
                if (ahora - inicio < 400) { ruido = Math.max(ruido, nivel); continue; }   // mide el ruido de fondo
                if (nivel > Math.max(450, ruido * 3)) { hablo = true; ultimaVoz = ahora; }
                if (hablo && ahora - ultimaVoz > 1300) break;       // se quedó en silencio
                if (!hablo && ahora - inicio > 6000) break;         // nunca habló
                if (ahora - inicio > 15000) break;                  // máximo 15 s
            }
            linea.stop();
            return (hablo || detener) ? aWav(pcm.toByteArray()) : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** Volumen medio (RMS) de un trozo de audio de 16 bits. */
    public static double rms(byte[] b, int n) {
        int muestras = n / 2;
        if (muestras == 0) return 0;
        double suma = 0;
        for (int i = 0; i < muestras; i++) {
            short s = (short) ((b[2 * i] & 0xff) | (b[2 * i + 1] << 8));
            suma += (double) s * s;
        }
        return Math.sqrt(suma / muestras);
    }

    public static byte[] aWav(byte[] pcm) throws java.io.IOException {
        AudioInputStream ais = new AudioInputStream(new ByteArrayInputStream(pcm), FORMATO, pcm.length / 2);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        AudioSystem.write(ais, AudioFileFormat.Type.WAVE, out);
        return out.toByteArray();
    }
}
