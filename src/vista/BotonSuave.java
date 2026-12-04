package vista;

import modelo.PerfilCromatico;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

/** Botón con forma de píldora (estilo Apple). PRIMARIO usa el color de acento; SECUNDARIO es blanco o gris. */
public class BotonSuave extends JButton {
    public enum Variante { PRIMARIO, SECUNDARIO }

    private final Variante variante;
    private PerfilCromatico tema;
    private boolean encima = false;
    private boolean presionado = false;

    public BotonSuave(String texto) { this(texto, Variante.SECUNDARIO); }

    public BotonSuave(String texto, Variante variante) {
        super(texto);
        this.variante = variante;
        setContentAreaFilled(false);
        setFocusPainted(false);
        setBorderPainted(false);
        setOpaque(false);
        setRolloverEnabled(false);
        setFont(Estilo.semi(15f));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(136, 44));
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e)  { encima = true; repaint(); }
            @Override public void mouseExited(MouseEvent e)   { encima = false; presionado = false; repaint(); }
            @Override public void mousePressed(MouseEvent e)  { presionado = true; repaint(); }
            @Override public void mouseReleased(MouseEvent e) { presionado = false; repaint(); }
        });
    }

    public void setTema(PerfilCromatico t) { this.tema = t; repaint(); }

    @Override
    public void setEnabled(boolean b) {
        super.setEnabled(b);
        setCursor(Cursor.getPredefinedCursor(b ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (tema == null) return;
        Graphics2D g = Estilo.suave(g0);
        int w = getWidth(), h = getHeight();
        Color fondo, texto;
        if (!isEnabled()) {
            fondo = tema.botonDesactivado();
            texto = tema.textoDesactivado();
        } else if (variante == Variante.PRIMARIO) {
            fondo = tema.acento();
            texto = tema.textoSobreAcento();
        } else {
            fondo = tema.botonSecundario();
            texto = tema.texto();
        }
        if (isEnabled() && presionado) fondo = PerfilCromatico.mezclar(fondo, Color.BLACK, 0.14);
        else if (isEnabled() && encima) fondo = variante == Variante.PRIMARIO || tema.esOscuro()
                ? PerfilCromatico.mezclar(fondo, Color.WHITE, 0.12) : PerfilCromatico.mezclar(fondo, new Color(232, 232, 237), 0.5);

        if (isEnabled() && !tema.esOscuro() && variante == Variante.SECUNDARIO) {
            g.setColor(new Color(0, 0, 0, 14));
            g.fill(new RoundRectangle2D.Double(0, 1, w, h - 1, h, h));
        }
        g.setColor(fondo);
        g.fill(new RoundRectangle2D.Double(0, 0, w, h - 1, h - 1, h - 1));
        g.setFont(getFont());
        g.setColor(texto);
        Estilo.textoCentrado(g, getText(), 0, 0, w, h - 1);
        g.dispose();
    }
}
