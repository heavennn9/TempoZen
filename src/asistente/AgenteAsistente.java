package asistente;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Asistente local: escucha al usuario, le pregunta al modelo (llama.cpp) qué quiere hacer,
 * ejecuta las acciones en el programa y responde en voz alta.
 */
public class AgenteAsistente {
    public enum Estado { REPOSO, ESCUCHANDO, PROCESANDO, HABLANDO }

    private final ClienteLlama cliente;
    private final Grabadora grabadora;
    private final Voz voz;
    private final AccionesPrograma programa;
    private final Consumer<String> informar;      // muestra el estado en pantalla (null = nada que mostrar)
    private final ControlMultimedia multimedia;   // YouTube, Spotify… (no es la música de TempoZen)
    private volatile Estado estado = Estado.REPOSO;

    public AgenteAsistente(ClienteLlama cliente, Grabadora grabadora, Voz voz,
                           AccionesPrograma programa, Consumer<String> informar) {
        this(cliente, grabadora, voz, programa, informar, new ControlMultimedia());
    }

    public AgenteAsistente(ClienteLlama cliente, Grabadora grabadora, Voz voz,
                           AccionesPrograma programa, Consumer<String> informar, ControlMultimedia multimedia) {
        this.multimedia = multimedia;
        this.cliente = cliente;
        this.grabadora = grabadora;
        this.voz = voz;
        this.programa = programa;
        this.informar = informar;
    }

    private volatile boolean cancelada;

    public Estado getEstado() { return estado; }

    /** Lo llama el atajo Ctrl + Alt + V: empieza a escuchar, o termina de escuchar, o calla al asistente. */
    public void alternarEscucha() {
        switch (estado) {
            case REPOSO:
                iniciarEscucha();
                break;
            case ESCUCHANDO:
                cancelada = true;            // por si todavía suena el tono y no empezó a grabar
                grabadora.detener();
                break;
            case HABLANDO:
                voz.detener();
                break;
            default:
                break;
        }
    }

    private void iniciarEscucha() {
        if (!Grabadora.hayMicrofono()) {
            avisar("No encuentro un micrófono", 3500);
            return;
        }
        estado = Estado.ESCUCHANDO;
        cancelada = false;
        informar("Escuchando… (Ctrl+Alt+V para terminar)");
        Sonidos.escuchar();
        // se empieza a grabar cuando termina el tono, para que el micrófono no lo capte como ruido
        Thread espera = new Thread(() -> {
            try { Thread.sleep(Sonidos.MS_ESCUCHAR); } catch (InterruptedException ignorada) { }
            if (cancelada) {
                avisar("No te escuché", 2500);
                return;
            }
            grabadora.grabar(wav -> {
                if (wav == null) {
                    avisar("No te escuché", 2500);
                    return;
                }
                procesarAudio(wav);
            });
        }, "tono-escuchar");
        espera.setDaemon(true);
        espera.start();
    }

    /** Audio -> texto -> acciones. Corre en un hilo aparte (no en la ventana). */
    public void procesarAudio(byte[] wav) {
        estado = Estado.PROCESANDO;
        informar("Pensando…");
        String texto;
        try {
            texto = cliente.transcribir(wav);
        } catch (IOException e) {
            errorDeConexion(e);
            return;
        }
        if (texto == null || texto.trim().isEmpty()) {
            avisar("No te entendí", 2500);
            return;
        }
        Sonidos.recibido();                  // el modelo ya recibió lo que dijiste
        procesarTexto(texto);
    }

    /**
     * Texto -> acciones. También sirve para probar sin micrófono.
     * 1) el modelo llama a las herramientas (function calling); 2) si en vez de eso escribe un JSON, se lee;
     * 3) si el modelo no responde o no se entiende, se usan reglas simples.
     */
    public void procesarTexto(String texto) {
        estado = Estado.PROCESANDO;
        informar("Pensando…");
        List<Accion> acciones = null;
        String respuesta = "";
        try {
            ClienteLlama.Resultado r = cliente.preguntarConHerramientas(construirInstrucciones(programa.describirEstado()), texto);
            respuesta = r.contenido == null ? "" : r.contenido;
            if (!r.llamadas.isEmpty()) {
                acciones = r.llamadas;
            } else {
                String[] frase = {""};
                List<Accion> deJson = Interprete.desdeJson(respuesta, frase);
                if (deJson != null) { acciones = deJson; respuesta = frase[0]; }
            }
        } catch (IOException e) {
            // el modelo no respondió bien: se intenta con las reglas simples
        }
        if (acciones == null || (acciones.isEmpty() && respuesta.trim().isEmpty())) {
            List<Accion> porReglas = Interprete.desdeReglas(texto);
            if (!porReglas.isEmpty() || acciones == null) acciones = porReglas;
        }
        hablar(ejecutar(acciones, respuesta));
    }

    /** Ejecuta las acciones y devuelve la frase que se dirá en voz alta. */
    String ejecutar(List<Accion> acciones, String respuestaModelo) {
        String lectura = null;
        List<String> problemas = new ArrayList<>();
        List<String> hechos = new ArrayList<>();      // confirmaciones para decir en voz alta
        for (Accion a : acciones) {
            try {
                switch (a.nombre) {
                    case "iniciar":    programa.iniciar(); hechos.add("Iniciado"); break;
                    case "pausar":     programa.pausar(); hechos.add("En pausa"); break;
                    case "reiniciar":  programa.reiniciar(); hechos.add("Reiniciado"); break;
                    case "tiempo_numerico": programa.setTiempoNumerico(esSi(a.valor));
                        hechos.add(esSi(a.valor) ? "Tiempo numérico visible" : "Tiempo numérico oculto"); break;
                    case "musica":     programa.setMusica(esSi(a.valor));
                        hechos.add(esSi(a.valor) ? "Música activada" : "Música desactivada"); break;
                    case "volumen":    hechos.add(ajustarVolumen(a.valor)); break;
                    case "tema":
                        if (programa.setTema(a.valor)) hechos.add("Tema cambiado");
                        else problemas.add("No conozco el tema " + a.valor);
                        break;
                    case "tipo_sesion":
                        if (programa.setTipoSesion(a.valor)) hechos.add("Tipo de sesión cambiado");
                        else problemas.add("No conozco ese tipo de sesión");
                        break;
                    case "anotar":
                        if (!a.valor.trim().isEmpty()) { programa.anotar(a.valor.trim()); hechos.add("Nota guardada"); }
                        break;
                    case "leer_nota_anterior": {
                        String nota = programa.leerNotaAnterior();
                        lectura = nota == null ? "No hay notas de sesiones anteriores."
                                               : "La nota de la sesión anterior dice: " + nota;
                        break;
                    }
                    case "multimedia": {          // reproducción de otras aplicaciones (YouTube, Spotify…)
                        ControlMultimedia.Accion m = ControlMultimedia.desdeTexto(a.valor);
                        if (m == null) { problemas.add("No entendí qué hacer con la reproducción"); break; }
                        ControlMultimedia.Resultado r = multimedia.ejecutar(m);
                        String frase = ControlMultimedia.frase(m, r);
                        if (r == ControlMultimedia.Resultado.HECHO || r == ControlMultimedia.Resultado.HECHO_CON_TECLAS
                                || r == ControlMultimedia.Resultado.YA_ESTABA) hechos.add(frase.replaceAll("\\.$", ""));
                        else problemas.add(frase);        // la frase completa, tal cual
                        break;
                    }
                    default:
                        problemas.add("No sé hacer " + a.nombre);
                }
            } catch (RuntimeException e) {
                problemas.add("No pude hacer " + a.nombre);
            }
        }
        if (lectura != null) return lectura;
        if (!problemas.isEmpty()) return problemas.get(0);
        if (respuestaModelo != null && !respuestaModelo.trim().isEmpty()) return respuestaModelo.trim();
        if (!hechos.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            for (String h : hechos) sb.append(h).append(". ");
            return sb.toString().trim();
        }
        return "No te entendí.";
    }

    private String ajustarVolumen(String valor) {
        String v = Interprete.normalizar(valor).trim();
        if (v.startsWith("sub") || v.equals("mas") || v.equals("aumentar")) { programa.cambiarVolumen(15); return "Volumen más alto"; }
        if (v.startsWith("baj") || v.equals("menos") || v.equals("disminuir")) { programa.cambiarVolumen(-15); return "Volumen más bajo"; }
        try {
            int n = Math.max(0, Math.min(100, Integer.parseInt(v.replaceAll("[^0-9]", ""))));
            programa.setVolumen(n);
            return "Volumen al " + n + " por ciento";
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("volumen");
        }
    }

    private static boolean esSi(String v) {
        String n = Interprete.normalizar(v).trim();
        return !(n.equals("no") || n.equals("false") || n.equals("off") || n.startsWith("desactiv")
                || n.startsWith("apag") || n.equals("0"));
    }

    private void hablar(String frase) {
        estado = Estado.HABLANDO;
        informar("Hablando…");
        try {
            voz.hablar(frase);
        } finally {
            estado = Estado.REPOSO;
            informar(null);
        }
    }

    private void errorDeConexion(IOException e) {
        estado = Estado.REPOSO;
        informar("Asistente sin conexión");
        voz.hablar("No pude conectar con el modelo local. Revisa que el servidor esté iniciado.");
        informar(null);
    }

    private void avisar(String mensaje, int ms) {
        estado = Estado.REPOSO;
        informar(mensaje);
        Thread t = new Thread(() -> {
            try { Thread.sleep(ms); } catch (InterruptedException ignorada) { }
            if (estado == Estado.REPOSO) informar(null);
        }, "limpiar-estado");
        t.setDaemon(true);
        t.start();
    }

    private void informar(String texto) {
        if (informar != null) informar.accept(texto);
    }

    /** Instrucciones para el modelo. Las acciones disponibles van aparte, como herramientas (tools). */
    static String construirInstrucciones(String estadoActual) {
        return "Eres el asistente de voz de TempoZen, un temporizador de estudio. El usuario habla en español.\n"
            + "Cuando el usuario pida algo que el programa puede hacer, llama a la herramienta correspondiente.\n"
            + "'iniciar' y 'pausar' son del temporizador; 'musica' y 'volumen' son la música relajante de TempoZen.\n"
            + "Para pausar, reproducir o cambiar la canción o el video de otra aplicación (YouTube, Spotify) usa 'multimedia'.\n"
            + "Si no pide ninguna acción, responde en una frase breve en español, sin usar herramientas.\n"
            + "Estado actual: " + estadoActual;
    }
}
