package modelo;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Guarda en archivos de texto (.txt) las preferencias y las notas del usuario.
 * Cada sesión de la aplicación genera una nota con su fecha y hora.
 */
public class GestorHistorialUCEN {
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final String MARCA = "### ";

    /** Una nota guardada: lo que el usuario escribió en una sesión. */
    public static class Nota {
        private LocalDateTime fecha;
        private String texto;

        public Nota(LocalDateTime fecha, String texto) {
            this.fecha = fecha;
            this.texto = texto;
        }
        public LocalDateTime getFecha() { return fecha; }
        public String getTexto()        { return texto; }
        public String fechaTexto()      { return fecha.format(FORMATO); }
    }

    private final String rutaNotas;          // notas.txt
    private final String rutaPreferencias;   // preferencias.txt
    private final List<Nota> notas = new ArrayList<>();
    private int indiceSesion = -1;           // nota de la sesión actual (-1 si aún no hay)

    public GestorHistorialUCEN(String carpeta) {
        new File(carpeta).mkdirs();
        this.rutaNotas = carpeta + File.separator + "notas.txt";
        this.rutaPreferencias = carpeta + File.separator + "preferencias.txt";
        leerNotasDeArchivo();
    }

    // ---------------------------------------------------------------- notas

    /** Guarda (o actualiza) la nota de la sesión actual. Si queda vacía, se elimina. */
    public synchronized void guardarNotaSesion(String texto) {
        texto = texto == null ? "" : texto.trim();
        if (texto.isEmpty()) {
            if (indiceSesion >= 0) {
                notas.remove(indiceSesion);
                indiceSesion = -1;
                escribirNotas();
            }
            return;
        }
        if (indiceSesion < 0) {
            notas.add(new Nota(LocalDateTime.now(), texto));
            indiceSesion = notas.size() - 1;
        } else {
            Nota n = notas.get(indiceSesion);
            if (n.texto.equals(texto)) return;     // nada nuevo que guardar
            n.texto = texto;
            n.fecha = LocalDateTime.now();
        }
        escribirNotas();
    }

    /** Notas de sesiones anteriores (sin la sesión actual), de la más reciente a la más antigua. */
    public synchronized List<Nota> getNotasAnteriores() {
        List<Nota> resultado = new ArrayList<>();
        for (int i = notas.size() - 1; i >= 0; i--)
            if (i != indiceSesion) resultado.add(notas.get(i));
        return resultado;
    }

    public synchronized Nota getUltimaNotaAnterior() {
        List<Nota> anteriores = getNotasAnteriores();
        return anteriores.isEmpty() ? null : anteriores.get(0);
    }

    private void escribirNotas() {
        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(rutaNotas), StandardCharsets.UTF_8))) {
            for (Nota n : notas) {
                pw.println(MARCA + n.fechaTexto());
                for (String linea : n.texto.split("\\r?\\n", -1))
                    pw.println(linea.startsWith("###") ? " " + linea : linea);   // evita confundir con la marca
            }
        } catch (IOException e) {
            System.err.println("No se pudieron guardar las notas: " + e.getMessage());
        }
    }

    private void leerNotasDeArchivo() {
        File f = new File(rutaNotas);
        if (!f.exists()) return;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new FileInputStream(f), StandardCharsets.UTF_8))) {
            LocalDateTime fecha = null;
            StringBuilder texto = new StringBuilder();
            String l;
            while ((l = br.readLine()) != null) {
                if (l.startsWith(MARCA)) {
                    agregarLeida(fecha, texto);
                    try { fecha = LocalDateTime.parse(l.substring(MARCA.length()).trim(), FORMATO); }
                    catch (Exception e) { fecha = LocalDateTime.now(); }
                    texto = new StringBuilder();
                } else {
                    if (texto.length() > 0 || fecha != null) {
                        if (texto.length() > 0) texto.append('\n');
                        texto.append(l.startsWith(" ###") ? l.substring(1) : l);
                    }
                }
            }
            agregarLeida(fecha, texto);
        } catch (IOException e) {
            System.err.println("No se pudieron leer las notas: " + e.getMessage());
        }
    }

    private void agregarLeida(LocalDateTime fecha, StringBuilder texto) {
        if (fecha != null && texto.toString().trim().length() > 0)
            notas.add(new Nota(fecha, texto.toString().trim()));
    }

    // --------------------------------------------------------- preferencias

    /** Guarda las opciones del programa. Volumen 0 significa sin música relajante. */
    public void guardarPreferencias(String perfil, String alerta, boolean mostrarTiempo, int volumen) {
        Properties p = cargarPreferencias();   // conserva otras claves (por ejemplo asistenteUrl)
        p.setProperty("perfil", perfil);
        p.setProperty("alerta", alerta);
        p.setProperty("mostrarTiempo", String.valueOf(mostrarTiempo));
        p.remove("musica");                       // ya no se usa: la música depende del volumen
        p.setProperty("volumen", String.valueOf(volumen));
        try (Writer w = new OutputStreamWriter(new FileOutputStream(rutaPreferencias), StandardCharsets.UTF_8)) {
            p.store(w, "Preferencias de TempoZen");
        } catch (IOException e) {
            System.err.println("No se pudieron guardar las preferencias: " + e.getMessage());
        }
    }

    public Properties cargarPreferencias() {
        Properties p = new Properties();
        File f = new File(rutaPreferencias);
        if (!f.exists()) return p;
        try (Reader r = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException e) {
            System.err.println("No se pudieron leer las preferencias: " + e.getMessage());
        }
        return p;
    }
}
