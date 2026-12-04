package asistente;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Habla con el servidor local de llama.cpp ("llama serve") donde corre LFM3-Audio-2B.
 * El mismo modelo hace las tres cosas:
 *  - ESCUCHA:  POST /v1/chat/completions con el audio y la instrucción "Perform ASR in Spanish."
 *  - DECIDE:   POST /v1/chat/completions con "tools" (llamadas a funciones del programa)
 *  - HABLA:    POST /tts, que devuelve un WAV generado por el propio modelo (voz female o male, 24 kHz)
 */
public class ClienteLlama {
    /** Error HTTP con su código (por ejemplo, 404 si el servidor no tiene /tts). */
    public static class ErrorHttp extends IOException {
        public final int codigo;
        public ErrorHttp(int codigo, String mensaje) {
            super("El servidor respondió " + codigo + ": " + mensaje);
            this.codigo = codigo;
        }
    }

    /** Lo que responde el modelo: una frase y/o llamadas a herramientas. */
    public static class Resultado {
        public final String contenido;
        public final List<Accion> llamadas;
        public Resultado(String contenido, List<Accion> llamadas) {
            this.contenido = contenido;
            this.llamadas = llamadas;
        }
    }

    private final String base;
    private final String modelo;
    private final String claveApi;     // vacía si el servidor no usa clave

    public ClienteLlama(String urlBase) { this(urlBase, "lfm3-audio", ""); }

    public ClienteLlama(String urlBase, String modelo) { this(urlBase, modelo, ""); }

    /** claveApi: solo si el servidor se inició con --api-key. Si es null o vacía, no se envía nada. */
    public ClienteLlama(String urlBase, String modelo, String claveApi) {
        this.claveApi = claveApi == null ? "" : claveApi.trim();
        String u = urlBase == null || urlBase.trim().isEmpty() ? "http://127.0.0.1:8080" : urlBase.trim();
        this.base = u.endsWith("/") ? u.substring(0, u.length() - 1) : u;
        this.modelo = modelo;
    }

    public String getBase() { return base; }

    // ------------------------------------------------------------ herramientas

    private static String fn(String nombre, String descripcion, String propiedades, String requeridos) {
        return "{\"type\":\"function\",\"function\":{\"name\":\"" + nombre + "\",\"description\":" + MiniJson.comillas(descripcion)
            + ",\"parameters\":{\"type\":\"object\",\"properties\":{" + propiedades + "}"
            + (requeridos.isEmpty() ? "" : ",\"required\":[" + requeridos + "]") + "}}}";
    }

    private static final String BOOL = "{\"type\":\"boolean\"}";

    /** Las acciones del programa, descritas como "tools" (function calling) de la API tipo OpenAI. */
    static final String HERRAMIENTAS = "[" + String.join(",",
        fn("iniciar", "Inicia o reanuda el temporizador de estudio", "", ""),
        fn("pausar", "Pausa el temporizador", "", ""),
        fn("reiniciar", "Reinicia la sesión de estudio", "", ""),
        fn("tiempo_numerico", "Muestra (true) u oculta (false) el tiempo numérico en la barra", "\"activar\":" + BOOL, "\"activar\""),
        fn("musica", "Activa (true) o quita (false) la música relajante. Quitarla deja el volumen en 0", "\"activar\":" + BOOL, "\"activar\""),
        fn("volumen", "Cambia el volumen de la música", "\"valor\":{\"type\":\"string\",\"description\":\"subir, bajar o un número de 0 a 100\"}", "\"valor\""),
        fn("tema", "Cambia el tema de colores", "\"nombre\":{\"type\":\"string\",\"enum\":[\"calidos\",\"calma\",\"oscuro\"]}", "\"nombre\""),
        fn("tipo_sesion", "Cambia el tipo de sesión", "\"tipo\":{\"type\":\"string\",\"enum\":[\"estudio libre\",\"repaso para pruebas\",\"laboratorio\"]}", "\"tipo\""),
        fn("anotar", "Agrega a las notas el texto exacto que dicta el usuario", "\"texto\":{\"type\":\"string\"}", "\"texto\""),
        fn("leer_nota_anterior", "Lee en voz alta la nota de la sesión anterior", "", ""),
        fn("multimedia", "Controla la música o el video que suena en OTRAS aplicaciones de Windows, como YouTube o Spotify. "
            + "No es la música relajante de TempoZen ni el temporizador",
            "\"accion\":{\"type\":\"string\",\"enum\":[\"reproducir\",\"pausar\",\"siguiente\",\"anterior\"]}", "\"accion\"")
    ) + "]";

    // ------------------------------------------------------------------- API

    /** true si el servidor responde (/health es público en llama.cpp). */
    public boolean disponible() {
        try {
            HttpURLConnection c = (HttpURLConnection) new URL(base + "/health").openConnection();
            aplicarClave(c);
            c.setConnectTimeout(1500);
            c.setReadTimeout(1500);
            int codigo = c.getResponseCode();
            c.disconnect();
            return codigo == 200;
        } catch (IOException e) {
            return false;
        }
    }

    /** Audio (WAV) -> texto, con la instrucción de la ficha del modelo: "Perform ASR in <idioma>.". */
    public String transcribir(byte[] wav) throws IOException {
        String b64 = Base64.getEncoder().encodeToString(wav);
        String json = "{\"model\":" + MiniJson.comillas(modelo) + ",\"temperature\":0,\"max_tokens\":256,\"messages\":["
            + "{\"role\":\"system\",\"content\":\"Perform ASR in Spanish.\"},"
            + "{\"role\":\"user\",\"content\":[{\"type\":\"input_audio\",\"input_audio\":{\"data\":\""
            + b64 + "\",\"format\":\"wav\"}}]}]}";
        Resultado r = leerRespuesta(texto(post("/v1/chat/completions", json)));
        return limpiarTranscripcion(r.contenido);
    }

    /** Texto -> el modelo decide qué herramientas llamar (y puede responder con una frase). */
    public Resultado preguntarConHerramientas(String sistema, String usuario) throws IOException {
        String json = "{\"model\":" + MiniJson.comillas(modelo) + ",\"temperature\":0,\"max_tokens\":400,"
            + "\"tools\":" + HERRAMIENTAS + ",\"tool_choice\":\"auto\",\"messages\":["
            + "{\"role\":\"system\",\"content\":" + MiniJson.comillas(sistema) + "},"
            + "{\"role\":\"user\",\"content\":" + MiniJson.comillas(usuario) + "}]}";
        return leerRespuesta(texto(post("/v1/chat/completions", json)));
    }

    /**
     * Texto -> voz generada por el propio modelo (POST /tts de llama.cpp). Devuelve un WAV.
     * @param voz    "female" o "male" (las dos voces de LFM3-Audio)
     * @param idioma código ISO 639-1, por ejemplo "es"
     */
    public byte[] sintetizar(String texto, String voz, String idioma) throws IOException {
        int frames = Math.max(60, Math.min(750, (int) (texto.length() * 1.6) + 40));   // 1 frame = 80 ms; tope 60 s
        String json = "{\"input\":" + MiniJson.comillas(texto) + ",\"voice\":" + MiniJson.comillas(voz)
            + ",\"lang\":" + MiniJson.comillas(idioma) + ",\"response_format\":\"wav\",\"n_predict\":" + frames + "}";
        return post("/tts", json);
    }

    // ------------------------------------------------------ lectura de respuestas

    static String limpiarTranscripcion(String t) {
        if (t == null) return "";
        t = t.trim();
        while (t.length() > 1 && (t.startsWith("\"") || t.startsWith("“") || t.startsWith("'"))) t = t.substring(1).trim();
        while (t.length() > 1 && (t.endsWith("\"") || t.endsWith("”") || t.endsWith("'"))) t = t.substring(0, t.length() - 1).trim();
        return t;
    }

    /** Saca el texto y las llamadas a herramientas de choices[0].message. */
    static Resultado leerRespuesta(String respuestaJson) throws IOException {
        try {
            Object raiz = MiniJson.parse(respuestaJson);
            Object choices = MiniJson.asMap(raiz).get("choices");
            Object primera = MiniJson.asList(choices).get(0);
            Map<String, Object> mensaje = MiniJson.asMap(MiniJson.asMap(primera).get("message"));
            String contenido = "";
            Object c = mensaje.get("content");
            if (c instanceof String) contenido = (String) c;
            else if (c instanceof List) {
                StringBuilder sb = new StringBuilder();
                for (Object parte : MiniJson.asList(c))
                    if (parte instanceof Map && MiniJson.asMap(parte).get("text") != null) sb.append(MiniJson.asMap(parte).get("text"));
                contenido = sb.toString();
            }
            contenido = contenido.replaceAll("(?s)<think>.*?</think>", "").trim();
            return new Resultado(contenido, Interprete.desdeLlamadas(mensaje.get("tool_calls")));
        } catch (RuntimeException e) {
            throw new IOException("Respuesta inesperada del servidor: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ HTTP

    /** Agrega la clave (si existe) como "Authorization: Bearer ...", que es lo que espera llama.cpp. */
    private void aplicarClave(HttpURLConnection c) {
        if (!claveApi.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + claveApi);
    }

    private static String texto(byte[] bytes) { return new String(bytes, StandardCharsets.UTF_8); }

    private byte[] post(String ruta, String json) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(base + ruta).openConnection();
        c.setRequestMethod("POST");
        c.setConnectTimeout(3000);
        c.setReadTimeout(180000);      // generar voz en un PC modesto puede tardar
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        aplicarClave(c);
        byte[] cuerpo = json.getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = c.getOutputStream()) { os.write(cuerpo); }
        int codigo = c.getResponseCode();
        InputStream is = codigo >= 400 ? c.getErrorStream() : c.getInputStream();
        byte[] datos = is == null ? new byte[0] : leer(is);
        c.disconnect();
        if (codigo >= 400) throw new ErrorHttp(codigo, texto(datos));
        return datos;
    }

    private static byte[] leer(InputStream is) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        is.close();
        return bos.toByteArray();
    }
}
