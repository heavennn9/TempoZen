package asistente;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lector de JSON muy pequeño (suficiente para hablar con el servidor local). */
public final class MiniJson {
    private final String s;
    private int i = 0;

    private MiniJson(String s) { this.s = s; }

    /** Devuelve Map, List, String, Double, Boolean o null. Lanza IllegalArgumentException si no es JSON válido. */
    public static Object parse(String texto) {
        MiniJson p = new MiniJson(texto);
        p.espacios();
        Object v = p.valor();
        return v;
    }

    /** Busca el primer objeto { ... } dentro de un texto (por si el modelo agrega texto extra o comillas invertidas). */
    public static Map<String, Object> extraerObjeto(String texto) {
        if (texto == null) return null;
        int a = texto.indexOf('{');
        int b = texto.lastIndexOf('}');
        if (a < 0 || b <= a) return null;
        try {
            Object o = parse(texto.substring(a, b + 1));
            return o instanceof Map ? asMap(o) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> asMap(Object o) { return (Map<String, Object>) o; }

    @SuppressWarnings("unchecked")
    public static List<Object> asList(Object o) { return (List<Object>) o; }

    /** Convierte un texto en una cadena JSON entre comillas. */
    public static String comillas(String t) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : t.toCharArray()) {
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    private void espacios() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    private char ver() {
        if (i >= s.length()) throw new IllegalArgumentException("JSON incompleto");
        return s.charAt(i);
    }

    private Object valor() {
        char c = ver();
        if (c == '{') return objeto();
        if (c == '[') return lista();
        if (c == '"') return cadena();
        if (c == 't' || c == 'f') return booleano();
        if (c == 'n') { esperar("null"); return null; }
        return numero();
    }

    private Map<String, Object> objeto() {
        Map<String, Object> m = new LinkedHashMap<>();
        i++;
        espacios();
        if (ver() == '}') { i++; return m; }
        while (true) {
            espacios();
            if (ver() != '"') throw new IllegalArgumentException("Se esperaba una clave");
            String clave = cadena();
            espacios();
            if (ver() != ':') throw new IllegalArgumentException("Se esperaba ':'");
            i++;
            espacios();
            m.put(clave, valor());
            espacios();
            char c = ver();
            i++;
            if (c == '}') return m;
            if (c != ',') throw new IllegalArgumentException("Se esperaba ',' o '}'");
        }
    }

    private List<Object> lista() {
        List<Object> l = new ArrayList<>();
        i++;
        espacios();
        if (ver() == ']') { i++; return l; }
        while (true) {
            espacios();
            l.add(valor());
            espacios();
            char c = ver();
            i++;
            if (c == ']') return l;
            if (c != ',') throw new IllegalArgumentException("Se esperaba ',' o ']'");
        }
    }

    private String cadena() {
        StringBuilder sb = new StringBuilder();
        i++;
        while (true) {
            char c = ver();
            i++;
            if (c == '"') return sb.toString();
            if (c != '\\') { sb.append(c); continue; }
            char e = ver();
            i++;
            switch (e) {
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                case 't': sb.append('\t'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'u':
                    if (i + 4 > s.length()) throw new IllegalArgumentException("Escape \\u incompleto");
                    sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                    break;
                default: sb.append(e);
            }
        }
    }

    private Boolean booleano() {
        if (s.startsWith("true", i)) { i += 4; return Boolean.TRUE; }
        esperar("false");
        return Boolean.FALSE;
    }

    private void esperar(String palabra) {
        if (!s.startsWith(palabra, i)) throw new IllegalArgumentException("Se esperaba " + palabra);
        i += palabra.length();
    }

    private Double numero() {
        int ini = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        if (ini == i) throw new IllegalArgumentException("Valor inesperado: " + s.charAt(i));
        return Double.valueOf(s.substring(ini, i));
    }
}
