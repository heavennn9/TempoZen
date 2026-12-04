package vista;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Logo de TempoZen, dibujado con código (no necesita archivos de imagen):
 * un cuadrado redondeado con degradado cálido y, dentro, la cápsula del tiempo a medio vaciar con su punto verde.
 */
public final class Logo {
    private Logo() { }

    private static List<Image> iconos;

    /** Logo de tamaño x tamaño píxeles, con fondo transparente. */
    public static BufferedImage crear(int tamano) {
        BufferedImage img = new BufferedImage(tamano, tamano, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Estilo.suave(img.getGraphics());
        double s = tamano;
        double m = s * 0.04;                         // margen para la sombra
        double lado = s - 2 * m;
        double radio = lado * 0.45;                  // esquinas tipo "squircle" de los iconos de Apple
        if (tamano >= 32) {
            g.setColor(new Color(0, 0, 0, 40));
            g.fill(new RoundRectangle2D.Double(m, m + s * 0.012, lado, lado, radio, radio));
        }
        RoundRectangle2D fondo = new RoundRectangle2D.Double(m, m, lado, lado, radio, radio);
        g.setPaint(new GradientPaint((float) m, (float) m, new Color(255, 190, 110),
                                     (float) (m + lado), (float) (m + lado), new Color(255, 105, 120)));
        g.fill(fondo);
        // brillo suave arriba (vidrio)
        g.setPaint(new GradientPaint(0, (float) m, new Color(255, 255, 255, 90), 0, (float) (m + lado * 0.55), new Color(255, 255, 255, 0)));
        g.fill(fondo);

        // cápsula del tiempo
        double cw = lado * 0.70, ch = lado * 0.26;
        double cx = m + (lado - cw) / 2, cy = m + (lado - ch) / 2;
        RoundRectangle2D capsula = new RoundRectangle2D.Double(cx, cy, cw, ch, ch, ch);
        g.setColor(new Color(255, 255, 255, 95));
        g.fill(capsula);
        Shape antes = g.getClip();
        g.clip(capsula);
        g.setColor(new Color(255, 255, 255, 235));     // lo que queda de tiempo
        g.fill(new RoundRectangle2D.Double(cx, cy, cw * 0.62, ch, ch, ch));
        g.setClip(antes);
        if (tamano >= 20) {
            double d = ch * 0.38;
            g.setColor(new Color(52, 199, 89));
            g.fill(new Ellipse2D.Double(cx + ch * 0.36, cy + (ch - d) / 2, d, d));
        }
        g.dispose();
        return img;
    }

    /** Varios tamaños, para que Windows elija el mejor en la barra de tareas, Alt+Tab y la bandeja. */
    public static synchronized List<Image> iconos() {
        if (iconos == null) {
            iconos = new ArrayList<>();
            for (int t : new int[] {16, 20, 24, 32, 40, 48, 64, 128, 256}) iconos.add(crear(t));
        }
        return iconos;
    }
}
