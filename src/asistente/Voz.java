package asistente;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.*;

/**
 * Hace que el asistente hable con la VOZ DEL PROPIO MODELO (LFM3-Audio genera el audio con POST /tts).
 * El texto se divide en frases: mientras suena una, el modelo ya genera la siguiente.
 * Solo si el servidor no puede generar voz se usa la voz del sistema como respaldo.
 */
public class Voz {
    private final ClienteLlama cliente;      // null = solo voz del sistema
    private final String voz;                // "female" o "male"
    private final String idioma;             // "es"
    private volatile boolean cancelado = false;
    private volatile boolean modeloSinVoz = false;   // el servidor no tiene /tts: no se vuelve a intentar
    private volatile boolean usoRespaldo = false;    // para avisar en pantalla (y en las pruebas)
    private volatile Process proceso;
    private volatile SourceDataLine linea;

    public Voz() { this(null, "female", "es"); }

    public Voz(ClienteLlama cliente, String voz, String idioma) {
        this.cliente = cliente;
        String v = voz == null ? "" : voz.trim().toLowerCase();
        this.voz = v.equals("male") ? "male" : "female";
        this.idioma = idioma == null || idioma.trim().isEmpty() ? "es" : idioma.trim();
    }

    public boolean usoRespaldo() { return usoRespaldo; }

    /** Habla y espera a que termine. */
    public void hablar(String texto) {
        if (texto == null || texto.trim().isEmpty()) return;
        cancelado = false;
        usoRespaldo = false;
        if (cliente == null || modeloSinVoz) {
            usoRespaldo = true;
            hablarConSistema(texto);
            return;
        }
        List<String> trozos = dividir(texto, 170);
        ExecutorService hilo = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "tts-modelo");
            t.setDaemon(true);
            return t;
        });
        int i = 0;
        try {
            Future<byte[]> siguiente = hilo.submit(() -> sintetizar(trozos.get(0)));
            for (; i < trozos.size() && !cancelado; i++) {
                byte[] wav = siguiente.get();                      // el trozo i ya está listo
                if (i + 1 < trozos.size()) {                       // mientras suena, se genera el siguiente
                    final String proximo = trozos.get(i + 1);
                    siguiente = hilo.submit(() -> sintetizar(proximo));
                }
                reproducir(wav);
            }
        } catch (Exception e) {
            if (cancelado) return;
            Throwable causa = e instanceof ExecutionException && e.getCause() != null ? e.getCause() : e;
            if (causa instanceof ClienteLlama.ErrorHttp) {
                int codigo = ((ClienteLlama.ErrorHttp) causa).codigo;
                if (codigo == 404 || codigo == 501) modeloSinVoz = true;   // servidor sin /tts
            }
            StringBuilder resto = new StringBuilder();                     // lo que faltó se dice con la voz del sistema
            for (int k = i; k < trozos.size(); k++) resto.append(trozos.get(k)).append(' ');
            usoRespaldo = true;
            hablarConSistema(resto.toString());
        } finally {
            hilo.shutdownNow();
        }
    }

    /** Calla al asistente. */
    public void detener() {
        cancelado = true;
        Process p = proceso;
        if (p != null) p.destroy();
        SourceDataLine l = linea;
        if (l != null) { l.stop(); l.flush(); }
    }

    // ----------------------------------------------- voz del modelo (POST /tts)

    /** Pide el audio al modelo. */
    protected byte[] sintetizar(String texto) throws Exception {
        return cliente.sintetizar(texto, voz, idioma);
    }

    /** Reproduce un WAV por los parlantes. */
    protected void reproducir(byte[] wav) throws Exception {
        try (AudioInputStream ais = abrirWav(wav)) {
            AudioFormat f = ais.getFormat();
            try (SourceDataLine l = (SourceDataLine) AudioSystem.getLine(new DataLine.Info(SourceDataLine.class, f))) {
                linea = l;
                l.open(f);
                l.start();
                byte[] buf = new byte[4096];
                int n;
                while (!cancelado && (n = ais.read(buf)) > 0) l.write(buf, 0, n);
                if (cancelado) l.flush(); else l.drain();
            } finally {
                linea = null;
            }
        }
    }

    /** Abre el WAV y, si no es PCM de 16 bits (por ejemplo, decimal de 32 bits), lo convierte. */
    public static AudioInputStream abrirWav(byte[] wav) throws Exception {
        AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(wav));
        AudioFormat f = ais.getFormat();
        if (f.getEncoding() == AudioFormat.Encoding.PCM_SIGNED && f.getSampleSizeInBits() == 16 && !f.isBigEndian()) return ais;
        AudioFormat destino = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, f.getSampleRate(), 16,
                f.getChannels(), f.getChannels() * 2, f.getSampleRate(), false);
        return AudioSystem.getAudioInputStream(destino, ais);
    }

    /** Parte el texto en frases cortas para que empiece a sonar antes. */
    public static List<String> dividir(String texto, int maximo) {
        List<String> trozos = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        for (String frase : texto.trim().split("(?<=[.!?…;:])\\s+")) {
            String f = frase.trim();
            if (f.isEmpty()) continue;
            while (f.length() > maximo) {                         // frase demasiado larga: se corta en un espacio
                int corte = f.lastIndexOf(' ', maximo);
                if (corte < maximo / 2) corte = maximo;
                if (actual.length() > 0) { trozos.add(actual.toString().trim()); actual.setLength(0); }
                trozos.add(f.substring(0, corte).trim());
                f = f.substring(corte).trim();
            }
            if (actual.length() > 0 && actual.length() + 1 + f.length() > maximo) {
                trozos.add(actual.toString().trim());
                actual.setLength(0);
            }
            if (actual.length() > 0) actual.append(' ');
            actual.append(f);
        }
        if (actual.length() > 0) trozos.add(actual.toString().trim());
        if (trozos.isEmpty()) trozos.add(texto.trim());
        return trozos;
    }

    // ----------------------------------------------- respaldo: voz del sistema

    protected void hablarConSistema(String texto) {
        if (texto == null || texto.trim().isEmpty() || cancelado) return;
        String so = System.getProperty("os.name", "").toLowerCase();
        try {
            ProcessBuilder pb;
            if (so.contains("win")) {
                String seguro = texto.replace("'", "''").replace("\r", " ").replace("\n", " ");
                String script = "Add-Type -AssemblyName System.Speech; "
                    + "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; "
                    + "try { $s.SelectVoiceByHints([System.Speech.Synthesis.VoiceGender]::NotSet, "
                    + "[System.Speech.Synthesis.VoiceAge]::NotSet, 0, [System.Globalization.CultureInfo]::GetCultureInfo('es-ES')) } catch {} ; "
                    + "$s.Speak('" + seguro + "')";
                String codificado = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
                pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-EncodedCommand", codificado);
            } else if (so.contains("mac")) {
                pb = new ProcessBuilder("say", texto);
            } else {
                pb = new ProcessBuilder("espeak", "-v", "es", texto);
            }
            pb.redirectErrorStream(true);
            proceso = pb.start();
            proceso.getInputStream().close();
            proceso.waitFor();
        } catch (Exception e) {
            // sin voz disponible: el asistente igual muestra el resultado en pantalla
        } finally {
            proceso = null;
        }
    }
}
