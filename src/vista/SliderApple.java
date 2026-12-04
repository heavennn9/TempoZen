package vista;

import modelo.PerfilCromatico;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** Control deslizante estilo Apple: pista fina, parte llena con el acento y perilla blanca redonda. */
public class SliderApple extends BasicSliderUI {
    private PerfilCromatico tema;
    private Dimension ultimoTamano;

    public SliderApple(JSlider s, PerfilCromatico tema) {
        super(s);
        this.tema = tema;
    }

    public static void aplicar(JSlider s, PerfilCromatico tema) {
        s.setUI(new SliderApple(s, tema));
        s.setOpaque(false);
        s.setFocusable(false);
        s.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        s.setPreferredSize(new Dimension(220, 28));
    }

    public static void cambiarTema(JSlider s, PerfilCromatico tema) {
        if (s.getUI() instanceof SliderApple) ((SliderApple) s.getUI()).tema = tema;
        s.repaint();
    }

    @Override
    protected Dimension getThumbSize() { return new Dimension(22, 22); }

    @Override
    public void paint(Graphics g, JComponent c) {
        // se recalcula la geometría con el tamaño actual (también si el tamaño cambió al pasar a otra pantalla)
        if (ultimoTamano == null || !ultimoTamano.equals(c.getSize())) {
            ultimoTamano = c.getSize();
            calculateGeometry();
        }
        paintTrack(g);
        paintThumb(g);
    }

    @Override
    public void paintTrack(Graphics g0) {
        Graphics2D g = Estilo.suave(g0);
        Rectangle t = trackRect;
        double alto = 4, y = t.y + t.height / 2.0 - alto / 2;
        g.setColor(tema.pistaSlider());
        g.fill(new RoundRectangle2D.Double(t.x, y, t.width, alto, alto, alto));
        double fin = thumbRect.x + thumbRect.width / 2.0;
        g.setColor(slider.getValue() == 0 ? tema.textoDesactivado() : tema.acento());
        g.fill(new RoundRectangle2D.Double(t.x, y, Math.max(alto, fin - t.x), alto, alto, alto));
        g.dispose();
    }

    @Override
    public void paintThumb(Graphics g0) {
        Graphics2D g = Estilo.suave(g0);
        Rectangle r = thumbRect;
        double d = Math.min(r.width, r.height) - 2;
        double x = r.x + (r.width - d) / 2.0, y = r.y + (r.height - d) / 2.0;
        g.setColor(new Color(0, 0, 0, 30));
        g.fill(new Ellipse2D.Double(x - 0.5, y + 1, d + 1, d + 1));
        g.setColor(new Color(0, 0, 0, 22));
        g.fill(new Ellipse2D.Double(x - 0.5, y - 0.5, d + 1, d + 1));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(x, y, d, d));
        g.dispose();
    }

    @Override public void paintFocus(Graphics g) { }
}
