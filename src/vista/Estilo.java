package vista;

import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Tipografía y utilidades de dibujo compartidas (estilo Apple). */
public final class Estilo {
    private Estilo() { }

    private static String familiaNormal;
    private static String familiaSemi;      // null = usar la normal en negrita

    /** Busca la fuente del sistema más parecida a SF Pro (la de Apple): Segoe UI en Windows. */
    private static synchronized void elegirFuentes() {
        if (familiaNormal != null) return;
        Set<String> hay = new HashSet<>(Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        familiaNormal = "SansSerif";
        for (String f : new String[] {"SF Pro Text", ".AppleSystemUIFont", "Segoe UI Variable Text", "Segoe UI",
                                      "Inter", "Helvetica Neue", "Arial"}) {
            if (hay.contains(f)) { familiaNormal = f; break; }
        }
        for (String f : new String[] {"SF Pro Text Semibold", "Segoe UI Semibold", "Inter SemiBold"}) {
            if (hay.contains(f)) { familiaSemi = f; break; }
        }
        if (familiaSemi == null) {           // algunos sistemas exponen el peso solo como nombre de fuente
            for (Font f : GraphicsEnvironment.getLocalGraphicsEnvironment().getAllFonts()) {
                String n = f.getFontName();
                if (n.equals("Segoe UI Semibold") || n.equals("Inter SemiBold")) { familiaSemi = n; break; }
            }
        }
    }

    public static Font normal(float tam) {
        elegirFuentes();
        return new Font(familiaNormal, Font.PLAIN, 1).deriveFont(tam);
    }

    public static Font semi(float tam) {
        elegirFuentes();
        if (familiaSemi != null) return new Font(familiaSemi, Font.PLAIN, 1).deriveFont(tam);
        return new Font(familiaNormal, Font.BOLD, 1).deriveFont(tam);
    }

    public static Font italica(float tam) {
        elegirFuentes();
        return new Font(familiaNormal, Font.ITALIC, 1).deriveFont(tam);
    }

    /** Activa el suavizado de bordes y de texto. */
    public static Graphics2D suave(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        return g;
    }

    /** Sombra difusa alrededor de un rectángulo redondeado (capas con poca opacidad). */
    public static void sombra(Graphics2D g, double x, double y, double w, double h, double radio,
                              int capas, float opacidadMax, double bajada) {
        for (int i = capas; i >= 1; i--) {
            float a = opacidadMax * (1f - (float) i / (capas + 1)) / capas * 2.2f;
            g.setColor(new Color(0f, 0f, 0f, Math.min(1f, Math.max(0f, a))));
            double e = i;
            g.fill(new RoundRectangle2D.Double(x - e, y - e + bajada, w + 2 * e, h + 2 * e, radio * 2 + 2 * e, radio * 2 + 2 * e));
        }
    }

    /** Escribe un texto centrado verticalmente en una caja. */
    public static void textoCentradoV(Graphics2D g, String s, int x, int y, int alto) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, x, y + (alto - fm.getHeight()) / 2 + fm.getAscent());
    }

    /** Escribe un texto centrado en una caja. */
    public static void textoCentrado(Graphics2D g, String s, int x, int y, int ancho, int alto) {
        FontMetrics fm = g.getFontMetrics();
        g.drawString(s, x + (ancho - fm.stringWidth(s)) / 2, y + (alto - fm.getHeight()) / 2 + fm.getAscent());
    }

    /** Recorta un texto con "…" si no cabe. */
    public static String recortar(FontMetrics fm, String s, int ancho) {
        if (fm.stringWidth(s) <= ancho) return s;
        while (s.length() > 1 && fm.stringWidth(s + "…") > ancho) s = s.substring(0, s.length() - 1);
        return s + "…";
    }
}
