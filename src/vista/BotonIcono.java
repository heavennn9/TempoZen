package vista;

import modelo.PerfilCromatico;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** Botón redondo con icono, al estilo de los controles de macOS (notas, ajustes, minimizar, cerrar). */
public class BotonIcono extends JButton {
    public enum Tipo { MENU, MINIMIZAR, CERRAR, NOTAS }

    public static final int TAM = 36;

    private final Tipo tipo;
    private PerfilCromatico tema;
    private boolean activo = false;     // menú abierto: se pinta con el color de acento
    private boolean encima = false;
    private boolean presionado = false;

    public BotonIcono(Tipo tipo, String ayuda) {
        super();
        this.tipo = tipo;
        setToolTipText(ayuda);
        getAccessibleContext().setAccessibleName(ayuda);
        setPreferredSize(new Dimension(TAM, TAM));
        setMinimumSize(new Dimension(TAM, TAM));
        setMaximumSize(new Dimension(TAM, TAM));
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e)  { encima = true; repaint(); }
            @Override public void mouseExited(MouseEvent e)   { encima = false; presionado = false; repaint(); }
            @Override public void mousePressed(MouseEvent e)  { presionado = true; repaint(); }
            @Override public void mouseReleased(MouseEvent e) { presionado = false; repaint(); }
        });
    }

    public void setTema(PerfilCromatico t) { this.tema = t; repaint(); }
    public void setActivo(boolean a)        { if (a != activo) { activo = a; repaint(); } }
    public boolean isActivo()               { return activo; }

    /** Solo el círculo responde al clic (no las esquinas transparentes). */
    @Override
    public boolean contains(int x, int y) {
        double r = getWidth() / 2.0;
        double dx = x - r, dy = y - r;
        return dx * dx + dy * dy <= r * r;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (tema == null) return;
        Graphics2D g = Estilo.suave(g0);
        int w = getWidth(), h = getHeight();
        double d = Math.min(w, h);
        double x = (w - d) / 2.0, y = (h - d) / 2.0;

        Color fondo, trazo;
        if (tipo == Tipo.CERRAR) {
            fondo = PerfilCromatico.ROJO_CERRAR;
            trazo = new Color(77, 0, 0, encima ? 230 : 170);
        } else if (activo && tipo == Tipo.NOTAS) {
            fondo = PerfilCromatico.AMARILLO_NOTAS;
            trazo = new Color(58, 45, 0);
        } else if (activo) {
            fondo = tema.acento();
            trazo = tema.textoSobreAcento();
        } else {
            fondo = tema.botonRedondo();
            trazo = tema.icono();
        }
        if (presionado) fondo = PerfilCromatico.mezclar(fondo, Color.BLACK, 0.12);
        else if (encima) fondo = tema.esOscuro() || activo || tipo == Tipo.CERRAR
                ? PerfilCromatico.mezclar(fondo, Color.WHITE, 0.10) : PerfilCromatico.mezclar(fondo, new Color(0, 0, 0, fondo.getAlpha()), 0.04);

        if (!tema.esOscuro() && !activo && tipo != Tipo.CERRAR) {       // sombra suave en el modo claro
            g.setColor(new Color(0, 0, 0, 16));
            g.fill(new Ellipse2D.Double(x, y + 1, d, d));
        }
        g.setColor(fondo);
        g.fill(new Ellipse2D.Double(x + 0.5, y + 0.5, d - 1, d - 1));
        if (!tema.esOscuro() && !activo && tipo != Tipo.CERRAR) {
            g.setColor(new Color(0, 0, 0, 14));
            g.setStroke(new BasicStroke(1f));
            g.draw(new Ellipse2D.Double(x + 0.5, y + 0.5, d - 1, d - 1));
        }

        g.setColor(trazo);
        g.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        double cx = w / 2.0, cy = h / 2.0;
        switch (tipo) {
            case MENU:
                for (int i = -1; i <= 1; i++) linea(g, cx - 6.5, cy + i * 4.5, cx + 6.5, cy + i * 4.5);
                break;
            case MINIMIZAR:
                linea(g, cx - 6.5, cy, cx + 6.5, cy);
                break;
            case CERRAR:
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                linea(g, cx - 4.5, cy - 4.5, cx + 4.5, cy + 4.5);
                linea(g, cx + 4.5, cy - 4.5, cx - 4.5, cy + 4.5);
                break;
            case NOTAS:
                g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new RoundRectangle2D.Double(cx - 5.5, cy - 7, 11, 14, 3.5, 3.5));
                linea(g, cx - 2.8, cy - 2.8, cx + 2.8, cy - 2.8);
                linea(g, cx - 2.8, cy + 0.2, cx + 2.8, cy + 0.2);
                linea(g, cx - 2.8, cy + 3.2, cx + 1, cy + 3.2);
                break;
        }
        g.dispose();
    }

    private static void linea(Graphics2D g, double x1, double y1, double x2, double y2) {
        g.draw(new java.awt.geom.Line2D.Double(x1, y1, x2, y2));
    }
}
