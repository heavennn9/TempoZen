package asistente;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Convierte lo que responde el modelo (JSON) o lo que dijo el usuario (reglas simples) en acciones. */
public final class Interprete {
    private Interprete() { }

    /** Quita acentos y pasa a minúsculas. */
    public static String normalizar(String t) {
        String n = Normalizer.normalize(t == null ? "" : t, Normalizer.Form.NFD);
        return n.replaceAll("\\p{InCombiningDiacriticalMarks}+", "").toLowerCase();
    }

    /**
     * Lee la respuesta JSON del modelo. Devuelve null si no se pudo entender.
     * La frase para decir en voz alta queda en respuesta[0].
     */
    public static List<Accion> desdeJson(String bruto, String[] respuesta) {
        Map<String, Object> obj = MiniJson.extraerObjeto(bruto);
        if (obj == null) return null;
        List<Accion> lista = new ArrayList<>();
        Object acs = obj.get("acciones");
        if (acs instanceof List) {
            for (Object o : MiniJson.asList(acs)) {
                if (!(o instanceof Map)) continue;
                Map<String, Object> m = MiniJson.asMap(o);
                Object nombre = m.containsKey("nombre") ? m.get("nombre") : m.get("accion");
                if (nombre == null) continue;
                lista.add(new Accion(normalizarNombre(nombre.toString()), textoValor(m.get("valor"))));
            }
        }
        Object r = obj.get("respuesta");
        if (respuesta != null && respuesta.length > 0) respuesta[0] = r == null ? "" : r.toString();
        return lista;
    }

    /**
     * Lee las llamadas a herramientas (tool_calls) que devolvió el modelo.
     * Cada una trae el nombre de la función y sus argumentos; el primer argumento es el valor de la acción.
     */
    public static List<Accion> desdeLlamadas(Object toolCalls) {
        List<Accion> lista = new ArrayList<>();
        if (!(toolCalls instanceof List)) return lista;
        for (Object o : MiniJson.asList(toolCalls)) {
            if (!(o instanceof Map)) continue;
            Object f = MiniJson.asMap(o).get("function");
            if (!(f instanceof Map)) continue;
            Map<String, Object> funcion = MiniJson.asMap(f);
            Object nombre = funcion.get("name");
            if (nombre == null) continue;
            Object args = funcion.get("arguments");
            if (args instanceof String) {
                try { args = MiniJson.parse((String) args); } catch (RuntimeException e) { args = null; }
            }
            String valor = "";
            if (args instanceof Map && !MiniJson.asMap(args).isEmpty())
                valor = textoValor(MiniJson.asMap(args).values().iterator().next());
            lista.add(new Accion(normalizarNombre(nombre.toString()), valor));
        }
        return lista;
    }

    private static String normalizarNombre(String n) {
        return normalizar(n).trim().replace(' ', '_').replace('-', '_');
    }

    private static String textoValor(Object v) {
        if (v == null) return "";
        if (v instanceof Double) {
            double d = (Double) v;
            return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
        }
        return v.toString();
    }

    /** Plan B: entiende órdenes simples directamente en el texto, sin usar el modelo. */
    public static List<Accion> desdeReglas(String original) {
        List<Accion> r = new ArrayList<>();
        String t = " " + normalizar(original) + " ";

        // notas
        if (t.matches(".*(lee|leer|lees|dime|repite|cual fue).*nota.*(anterior|pasada|ultima).*")
                || t.contains("nota de la sesion anterior") || t.contains("nota anterior")) {
            r.add(new Accion("leer_nota_anterior", ""));
            return r;
        }
        String sinAcentos = normalizar(original);
        Matcher m = Pattern.compile("(anota|apunta|agrega una nota|agrega nota|escribe en las notas|escribe en mis notas|anotame|apuntame)\\s*(que|:)?\\s+(.+)")
                .matcher(sinAcentos);
        if (m.find() && sinAcentos.length() == original.length()) {
            r.add(new Accion("anotar", original.substring(m.start(3)).trim()));
            return r;
        } else if (m.find(0)) {
            r.add(new Accion("anotar", m.group(3).trim()));
            return r;
        }

        // reproducción de otras aplicaciones (YouTube, Spotify…): va antes que el temporizador,
        // para que "pausa el video" no pause TempoZen
        if (contieneAlguna(t, "cancion", "video", "spotify", "youtube", "reproduccion", "multimedia",
                "lo que suena", "lo que esta sonando")) {
            String media = null;
            if (contieneAlguna(t, "siguiente", "proxim", "salta", "adelanta", "otra cancion")) media = "siguiente";
            else if (contieneAlguna(t, "anterior", "atras", "previ", "vuelve a la")) media = "anterior";
            else if (contieneAlguna(t, "paus", "deten", " para ", " para el", " para la", "stop", "silencia")) media = "pausar";
            else if (contieneAlguna(t, "reproduc", "play", "reanuda", "continua", "sigue con", "dale")) media = "reproducir";
            if (media != null) {
                r.add(new Accion("multimedia", media));
                return r;
            }
        }

        // temporizador
        if (t.contains("reinici") || t.contains("empieza de nuevo") || t.contains("desde cero")) r.add(new Accion("reiniciar", ""));
        else if (t.contains(" pausa") || t.contains("pausar") || t.contains("detener el") || t.contains("deten el")) r.add(new Accion("pausar", ""));
        else if (t.contains("inicia") || t.contains("empieza") || t.contains("comienza") || t.contains("arranca")
                || t.contains("reanuda") || t.contains("continua") || t.contains("iniciar")) r.add(new Accion("iniciar", ""));

        // tiempo numérico
        if (t.contains("tiempo numerico") || t.contains("numeros") || t.contains("contador") || t.contains("minutos y segundos")) {
            if (contieneAlguna(t, "desactiv", "oculta", "quita", "apaga", "sin ")) r.add(new Accion("tiempo_numerico", "no"));
            else r.add(new Accion("tiempo_numerico", "si"));
        }

        // música y volumen
        if (t.contains("musica")) {
            if (contieneAlguna(t, "desactiv", "apaga", "quita", "para la", "deten", "sin musica")) r.add(new Accion("musica", "no"));
            else if (contieneAlguna(t, "activ", "pon", "enciende", "reproduce", "prende")) r.add(new Accion("musica", "si"));
        }
        if (t.contains("volumen") || (t.contains("musica") && contieneAlguna(t, "mas alto", "mas bajo", "mas fuerte", "mas suave"))) {
            Matcher num = Pattern.compile("(\\d{1,3})").matcher(t);
            if (num.find()) r.add(new Accion("volumen", num.group(1)));
            else if (contieneAlguna(t, "sube", "aumenta", "mas alto", "mas fuerte", "subir")) r.add(new Accion("volumen", "subir"));
            else if (contieneAlguna(t, "baja", "disminuye", "reduce", "mas bajo", "mas suave", "bajar")) r.add(new Accion("volumen", "bajar"));
        }

        // tema y tipo de sesión
        if (contieneAlguna(t, "tema", "colores", "color ", "modo ")) {
            if (contieneAlguna(t, "calid", "calor")) r.add(new Accion("tema", "calidos"));
            else if (contieneAlguna(t, "calma", "lavanda", "verde", "relaj")) r.add(new Accion("tema", "calma"));
            else if (contieneAlguna(t, "oscur", "noche")) r.add(new Accion("tema", "oscuro"));
        }
        if (contieneAlguna(t, "sesion", "tipo")) {
            if (contieneAlguna(t, "repaso", "prueba", "examen")) r.add(new Accion("tipo_sesion", "repaso para pruebas"));
            else if (contieneAlguna(t, "laboratorio")) r.add(new Accion("tipo_sesion", "laboratorio"));
            else if (contieneAlguna(t, "estudio libre", "libre")) r.add(new Accion("tipo_sesion", "estudio libre"));
        }
        return r;
    }

    private static boolean contieneAlguna(String t, String... partes) {
        for (String p : partes) if (t.contains(p)) return true;
        return false;
    }
}
