package asistente;

import modelo.GestorHistorialUCEN;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Diagnóstico de la conexión con el modelo de IA local (LFM3-Audio en llama.cpp).
 *
 * Revisa, paso a paso, lo mismo que usa el asistente de voz de TempoZen:
 *   1. que el servidor responda (/health),
 *   2. que la clave sea aceptada y el modelo esté cargado (/v1/models),
 *   3. que el modelo entienda una orden y elija la acción correcta (tool calling),
 *   4. que el modelo genere su propia voz (POST /tts),
 *   5. que el modelo transcriba audio (ASR), usando la voz del paso 4,
 *   6. (opcional) el micrófono del computador.
 *
 * Usa la misma configuración que el programa: datos/preferencias.txt
 * (asistenteUrl, asistenteApiKey, asistenteVoz, asistenteIdioma).
 *
 * Cómo ejecutarlo en NetBeans: clic derecho sobre este archivo → Run File (Shift + F6).
 * Argumentos opcionales (por consola):
 *   --url http://127.0.0.1:8080   usa otra dirección
 *   --escuchar                    reproduce la voz generada por el modelo
 *   --microfono                   graba lo que digas (hasta que hagas silencio) y lo transcribe
 */
public class DiagnosticoModelo {

    private static final List<String> fallas = new ArrayList<>();
    private static int correctos = 0;

    public static void main(String[] args) {
        Properties prefs = new GestorHistorialUCEN("datos").cargarPreferencias();
        String url = prefs.getProperty("asistenteUrl", "http://127.0.0.1:8080").trim();
        String clave = prefs.getProperty("asistenteApiKey", "").trim();
        String voz = prefs.getProperty("asistenteVoz", "female").trim();
        String idioma = prefs.getProperty("asistenteIdioma", "es").trim();
        boolean escuchar = false, microfono = false;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--url") && i + 1 < args.length) url = args[++i].trim();
            else if (args[i].equals("--escuchar")) escuchar = true;
            else if (args[i].equals("--microfono")) microfono = true;
        }
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);

        System.out.println("=====================================================");
        System.out.println(" TempoZen - diagnostico del asistente de voz local");
        System.out.println("=====================================================");
        System.out.println(" Servidor : " + url);
        System.out.println(" Clave    : " + (clave.isEmpty() ? "(sin clave)" : "configurada (" + clave.length() + " caracteres)"));
        System.out.println(" Voz      : " + voz + " / idioma " + idioma);
        System.out.println();

        ClienteLlama cliente = new ClienteLlama(url, "lfm3-audio", clave);

        // 1. ¿Hay un servidor escuchando?
        paso(1, "El servidor responde");
        Respuesta salud = get(url + "/health", "");
        if (salud.error != null) {
            falla(explicarErrorConexion(salud.error, url));
            terminar();
            return;
        }
        if (salud.codigo == 503) {
            falla("El servidor esta encendido pero todavia carga el modelo. Espera unos segundos y vuelve a ejecutar.");
            terminar();
            return;
        }
        if (salud.codigo != 200) {
            falla("/health respondio con codigo " + salud.codigo + ": " + recortar(salud.cuerpo));
            terminar();
            return;
        }
        ok("/health respondio 200 en " + salud.ms + " ms");

        // 2. Clave y modelo cargado
        paso(2, "Clave de acceso y modelo cargado");
        Respuesta modelos = get(url + "/v1/models", clave);
        if (modelos.codigo == 401 || modelos.codigo == 403) {
            falla(clave.isEmpty()
                ? "El servidor pide una clave. Agrega la linea asistenteApiKey=TU_CLAVE en datos/preferencias.txt"
                : "El servidor rechazo la clave. Revisa asistenteApiKey en datos/preferencias.txt (debe ser igual a --api-key).");
            terminar();
            return;
        }
        if (modelos.error != null || modelos.codigo != 200) {
            falla("No se pudo leer /v1/models (" + (modelos.error != null ? modelos.error.getMessage() : "codigo " + modelos.codigo) + ")");
        } else {
            String ids = idsModelos(modelos.cuerpo);
            if (ids.toLowerCase().contains("lfm") || ids.toLowerCase().contains("audio")) ok("Modelo cargado: " + ids);
            else aviso("Modelo cargado: " + (ids.isEmpty() ? "(sin nombre)" : ids)
                + ". No parece LFM3-Audio: la voz y la transcripcion podrian no funcionar.");
        }

        // 3. Entiende una orden y elige la herramienta correcta
        paso(3, "El modelo entiende una orden (\"inicia el temporizador\")");
        try {
            long t = System.currentTimeMillis();
            ClienteLlama.Resultado r = cliente.preguntarConHerramientas(
                AgenteAsistente.construirInstrucciones("Temporizador listo, sin iniciar."), "inicia el temporizador");
            long ms = System.currentTimeMillis() - t;
            if (!r.llamadas.isEmpty()) {
                boolean correcta = r.llamadas.get(0).nombre.equals("iniciar");
                if (correcta) ok("Eligio la accion " + r.llamadas + " en " + ms + " ms");
                else aviso("Respondio con " + r.llamadas + " (se esperaba iniciar). La conexion funciona, pero la respuesta no fue la esperada.");
            } else {
                List<Accion> reglas = Interprete.desdeReglas(r.contenido.isEmpty() ? "inicia el temporizador" : r.contenido);
                aviso("Respondio en " + ms + " ms, pero sin llamar a una accion (texto: \"" + recortar(r.contenido)
                    + "\"). El programa usara las reglas de respaldo" + (reglas.isEmpty() ? "." : ": " + reglas));
            }
        } catch (IOException e) {
            falla("Fallo la consulta al modelo: " + explicar(e));
        }

        // 4. Voz propia del modelo (POST /tts)
        paso(4, "El modelo genera su voz (POST /tts)");
        byte[] wavVoz = null;
        try {
            long t = System.currentTimeMillis();
            wavVoz = cliente.sintetizar("Hola, soy el asistente de TempoZen. Inicia el temporizador.", voz, idioma);
            long ms = System.currentTimeMillis() - t;
            if (wavVoz.length < 44 || !new String(wavVoz, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")) {
                falla("/tts no devolvio un archivo WAV (" + wavVoz.length + " bytes). Inicio: " + recortar(new String(wavVoz, StandardCharsets.UTF_8)));
                wavVoz = null;
            } else {
                double segundos = duracion(wavVoz);
                File archivo = new File("datos", "diagnostico_voz.wav");
                archivo.getParentFile().mkdirs();
                try (FileOutputStream fos = new FileOutputStream(archivo)) { fos.write(wavVoz); }
                if (segundos < 0.3) aviso("El audio es muy corto (" + String.format("%.1f", segundos) + " s). Revisa el modelo.");
                else ok("Audio de " + String.format("%.1f", segundos) + " s generado en " + ms + " ms. Guardado en " + archivo.getPath());
                if (escuchar) reproducir(wavVoz);
            }
        } catch (ClienteLlama.ErrorHttp e) {
            if (e.codigo == 404 || e.codigo == 501)
                aviso("Este servidor no tiene /tts (codigo " + e.codigo + "). El programa usara la voz de Windows como respaldo. "
                    + "Para la voz del modelo usa llama.cpp v0.8.0 o mas nuevo.");
            else falla("/tts respondio " + e.codigo + ": " + recortar(e.getMessage()));
        } catch (Exception e) {
            falla("No se pudo generar la voz: " + explicar(e));
        }

        // 5. Transcripción (ASR): se le da al modelo su propia voz y debe escribir lo que dijo
        paso(5, "El modelo transcribe audio (ASR)");
        if (wavVoz == null) {
            aviso("Se omite: no hay audio del paso 4 para probar.");
        } else {
            try {
                long t = System.currentTimeMillis();
                String texto = cliente.transcribir(a16kHz(wavVoz));
                long ms = System.currentTimeMillis() - t;
                String n = texto.toLowerCase();
                if (n.contains("tempo") || n.contains("temporizador") || n.contains("asistente") || n.contains("hola"))
                    ok("Transcribio \"" + recortar(texto) + "\" en " + ms + " ms");
                else if (texto.isEmpty()) falla("La transcripcion volvio vacia.");
                else aviso("Transcribio \"" + recortar(texto) + "\", que no se parece a lo dicho. La conexion funciona, revisa el modelo.");
            } catch (Exception e) {
                falla("No se pudo transcribir: " + explicar(e));
            }
        }

        // 6. Micrófono (opcional)
        paso(6, "Microfono");
        if (!Grabadora.hayMicrofono()) {
            falla("Java no encuentra un microfono de 16 kHz. Revisa que este conectado y permitido en Windows (Configuracion > Privacidad > Microfono).");
        } else if (!microfono) {
            ok("Hay un microfono disponible (para probarlo de verdad ejecuta con --microfono)");
        } else {
            System.out.println("    Habla ahora, por ejemplo: \"pausa el temporizador\" (se detiene al hacer silencio)...");
            AtomicReference<byte[]> grabado = new AtomicReference<>();
            CountDownLatch listo = new CountDownLatch(1);
            Grabadora g = new Grabadora();
            g.grabar(audio -> { grabado.set(audio); listo.countDown(); });   // se detiene sola al quedar en silencio
            try {
                if (!listo.await(16, TimeUnit.SECONDS)) { g.detener(); listo.await(2, TimeUnit.SECONDS); }
            } catch (InterruptedException ignorada) { }
            byte[] wav = grabado.get();
            if (wav == null || wav.length <= 44) falla("No se grabo audio desde el microfono.");
            else {
                try {
                    String texto = cliente.transcribir(wav);
                    if (texto.isEmpty()) aviso("Se grabo audio, pero la transcripcion volvio vacia (quiza no se escucho voz).");
                    else ok("Escuche: \"" + recortar(texto) + "\"");
                } catch (Exception e) {
                    falla("No se pudo transcribir lo grabado: " + explicar(e));
                }
            }
        }

        terminar();
    }

    // ------------------------------------------------------------------ salida

    private static void paso(int n, String titulo) { System.out.println("[" + n + "] " + titulo); }

    private static void ok(String texto) {
        correctos++;
        System.out.println("    [OK]    " + texto);
    }

    private static void aviso(String texto) { System.out.println("    [AVISO] " + texto); }

    private static void falla(String texto) {
        fallas.add(texto);
        System.out.println("    [FALLA] " + texto);
    }

    private static void terminar() {
        System.out.println();
        System.out.println("-----------------------------------------------------");
        if (fallas.isEmpty()) {
            System.out.println(" RESULTADO: la conexion con el modelo local funciona (" + correctos + " pruebas correctas).");
            System.out.println(" Abre TempoZen y presiona Ctrl + Alt + V para hablar.");
        } else {
            System.out.println(" RESULTADO: hay " + fallas.size() + " problema(s):");
            for (String f : fallas) System.out.println("  - " + f);
        }
        System.out.println("-----------------------------------------------------");
    }

    private static String recortar(String s) {
        if (s == null) return "";
        s = s.replaceAll("\\s+", " ").trim();
        return s.length() > 140 ? s.substring(0, 140) + "..." : s;
    }

    private static String explicarErrorConexion(Exception e, String url) {
        if (e instanceof ConnectException)
            return "No hay nada escuchando en " + url + ". Inicia el servidor en otra ventana con:\n"
                + "            llama serve -hf LiquidAI/LFM3-Audio-2B-GGUF:Q4_K_M --temp 0 --port 8080";
        if (e instanceof UnknownHostException) return "La direccion no existe: revisa asistenteUrl en datos/preferencias.txt";
        if (e instanceof SocketTimeoutException) return "El servidor no respondio a tiempo. Puede estar ocupado o bloqueado por el firewall.";
        return "No se pudo conectar: " + e;
    }

    private static String explicar(Exception e) {
        if (e instanceof ClienteLlama.ErrorHttp) {
            int c = ((ClienteLlama.ErrorHttp) e).codigo;
            if (c == 401 || c == 403) return "clave rechazada (codigo " + c + ")";
            return "codigo " + c + ": " + recortar(e.getMessage());
        }
        if (e instanceof SocketTimeoutException) return "se demoro demasiado (el PC puede ser lento para este modelo)";
        if (e instanceof ConnectException) return "se perdio la conexion con el servidor";
        return recortar(String.valueOf(e.getMessage()));
    }

    // -------------------------------------------------------------------- HTTP

    private static class Respuesta {
        int codigo = -1;
        String cuerpo = "";
        long ms;
        Exception error;
    }

    private static Respuesta get(String direccion, String clave) {
        Respuesta r = new Respuesta();
        long t = System.currentTimeMillis();
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(direccion).openConnection();
            c.setConnectTimeout(3000);
            c.setReadTimeout(10000);
            if (!clave.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + clave);
            r.codigo = c.getResponseCode();
            InputStream is = r.codigo >= 400 ? c.getErrorStream() : c.getInputStream();
            if (is != null) {
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                is.close();
                r.cuerpo = new String(bos.toByteArray(), StandardCharsets.UTF_8);
            }
            c.disconnect();
        } catch (Exception e) {
            r.error = e;
        }
        r.ms = System.currentTimeMillis() - t;
        return r;
    }

    /** Nombres de los modelos en la respuesta de /v1/models ({"data":[{"id":...}]}). */
    private static String idsModelos(String json) {
        try {
            Object datos = MiniJson.asMap(MiniJson.parse(json)).get("data");
            StringBuilder sb = new StringBuilder();
            for (Object m : MiniJson.asList(datos)) {
                Object id = MiniJson.asMap(m).get("id");
                if (id != null) sb.append(sb.length() > 0 ? ", " : "").append(id);
            }
            return sb.toString();
        } catch (RuntimeException e) {
            return "";
        }
    }

    // ------------------------------------------------------------------- audio

    private static double duracion(byte[] wav) {
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new java.io.ByteArrayInputStream(wav))) {
            return ais.getFrameLength() / ais.getFormat().getFrameRate();
        } catch (Exception e) {
            return (wav.length - 44) / 48000.0;      // aproximado: 24 kHz, 16 bits
        }
    }

    /** Convierte la voz del modelo a WAV de 16 kHz, 16 bits, mono (el formato del micrófono). */
    private static byte[] a16kHz(byte[] wav) throws Exception {
        try (AudioInputStream origen = Voz.abrirWav(wav)) {
            AudioInputStream destino;
            try {
                destino = AudioSystem.getAudioInputStream(Grabadora.FORMATO, origen);
            } catch (IllegalArgumentException sinConversion) {
                return wav;                          // se envía tal cual
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = destino.read(buf)) > 0) bos.write(buf, 0, n);
            return Grabadora.aWav(bos.toByteArray());
        }
    }

    private static void reproducir(byte[] wav) {
        try (AudioInputStream ais = Voz.abrirWav(wav)) {
            Clip clip = AudioSystem.getClip();
            clip.open(ais);
            clip.start();
            Thread.sleep((long) (clip.getMicrosecondLength() / 1000) + 300);
            clip.close();
        } catch (Exception e) {
            aviso("No se pudo reproducir el audio en este equipo: " + e.getMessage());
        }
    }
}
