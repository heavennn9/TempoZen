package asistente;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;

/**
 * Los dos tonos cortos del asistente (los mismos del video de presentación):
 *   - escuchar(): dos notas que suben (Fa - Do): el micrófono se abrió y te está escuchando.
 *   - recibido(): dos notas más agudas y rápidas (Do - Fa): el modelo ya recibió lo que dijiste.
 * Se generan en el momento (sin archivos de audio) y duran menos de medio segundo.
 */
public final class Sonidos {
    private static final float FRECUENCIA = 44100f;
    private static final AudioFormat FORMATO = new AudioFormat(FRECUENCIA, 16, 1, true, false);

    // notas MIDI: 77 = Fa5, 84 = Do6, 89 = Fa6
    private static final byte[] ESCUCHAR = generar(new int[] {77, 84}, 0.09, 0.35);
    private static final byte[] RECIBIDO = generar(new int[] {84, 89}, 0.06, 0.25);

    private Sonidos() { }

    /** Duración del tono de escuchar, para empezar a grabar justo después. */
    public static final int MS_ESCUCHAR = 420;

    public static void escuchar() { tocar(ESCUCHAR); }

    public static void recibido() { tocar(RECIBIDO); }

    /** Cada nota: un "ding" suave (ataque corto y caída rápida) con un poco de su armónico. */
    static byte[] generar(int[] notas, double separacion, double duracion) {
        int total = (int) ((separacion * (notas.length - 1) + duracion) * FRECUENCIA);
        double[] mezcla = new double[total];
        for (int j = 0; j < notas.length; j++) {
            double f = 440 * Math.pow(2, (notas[j] - 69) / 12.0);
            int inicio = (int) (j * separacion * FRECUENCIA);
            int largo = (int) (duracion * FRECUENCIA);
            for (int i = 0; i < largo && inicio + i < total; i++) {
                double t = i / FRECUENCIA;
                double envolvente = Math.exp(-t * 11) * Math.min(1, t * 300);
                mezcla[inicio + i] += envolvente * (Math.sin(2 * Math.PI * f * t) + 0.1 * Math.sin(4 * Math.PI * f * t));
            }
        }
        double pico = 0;
        for (double v : mezcla) pico = Math.max(pico, Math.abs(v));
        double ganancia = 0.35 / Math.max(pico, 1e-9);          // volumen moderado
        byte[] pcm = new byte[total * 2];
        for (int i = 0; i < total; i++) {
            int s = (int) Math.round(mezcla[i] * ganancia * 32767);
            pcm[2 * i] = (byte) s;
            pcm[2 * i + 1] = (byte) (s >> 8);
        }
        return pcm;
    }

    /** Reproduce sin bloquear. Si el equipo no tiene salida de audio, no hace nada. */
    private static void tocar(byte[] pcm) {
        try {
            Clip clip = AudioSystem.getClip();
            clip.open(FORMATO, pcm, 0, pcm.length);
            clip.addLineListener(e -> { if (e.getType() == LineEvent.Type.STOP) clip.close(); });
            clip.start();
        } catch (Exception | LinkageError e) {
            // sin audio: el aviso visual sigue funcionando
        }
    }
}
