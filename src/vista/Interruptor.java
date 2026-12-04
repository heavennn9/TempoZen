package vista;

import modelo.PerfilCromatico;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Interruptor (switch) estilo iOS / macOS. Es un JCheckBox, así que se usa igual:
 * isSelected(), setSelected() y addActionListener(). El texto se dibuja a la izquierda.
 */
public class Interruptor extends JCheckBox {
    private static final int ANCHO_SW = 44, ALTO_SW = 26;
    private PerfilCromatico tema;
    private double posicion;           // 0 = apagado, 1 = encendido (animado)
    private final Timer animacion = new Timer(15, null);

    public Interruptor(String texto) {
        super(texto);
        setOpaque(false);
        setFocusPainted(false);
        setBorderPainted(false);
        setRolloverEnabled(false);
        setFont(Estilo.normal(14f));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        posicion = isSelected() ? 1 : 0;
        animacion.addActionListener(e -> {
            double objetivo = isSelected() ? 1 : 0;
            double d = objetivo - posicion;
            if (Math.abs(d) < 0.04) { posicion = objetivo; animacion.stop(); }
            else posicion += d * 0.35;
            repaint();
        });
        addItemListener(e -> animacion.start());
    }

    public void setTema(PerfilCromatico t) { this.tema = t; repaint(); }

    /** Cambia el estado sin animar (al cargar preferencias). */
    public void setSelectedSinAnimar(boolean b) {
        setSelected(b);
        animacion.stop();
        posicion = b ? 1 : 0;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics fm = getFontMetrics(getFont());
        return new Dimension(fm.stringWidth(getText()) + 16 + ANCHO_SW, Math.max(ALTO_SW + 4, fm.getHeight()));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (tema == null) return;
        Graphics2D g = Estilo.suave(g0);
        int w = getWidth(), h = getHeight();
        g.setFont(getFont());
        g.setColor(tema.texto());
        Estilo.textoCentradoV(g, getText(), 0, 0, h);

        double sx = w - ANCHO_SW, sy = (h - ALTO_SW) / 2.0;
        Color pista = PerfilCromatico.mezclar(tema.interruptorApagado(), PerfilCromatico.VERDE, posicion);
        g.setColor(pista);
        g.fill(new RoundRectangle2D.Double(sx, sy, ANCHO_SW, ALTO_SW, ALTO_SW, ALTO_SW));
        double perilla = ALTO_SW - 4;
        double px = sx + 2 + (ANCHO_SW - 4 - perilla) * posicion;
        g.setColor(new Color(0, 0, 0, 40));
        g.fill(new Ellipse2D.Double(px, sy + 2.8, perilla, perilla));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(px, sy + 2, perilla, perilla));
        g.dispose();
    }
}
