package vista;

import modelo.PerfilCromatico;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** Aspecto estilo Apple para un JComboBox: campo redondeado con chevrón y menú con el tema actual. */
public class ComboApple extends BasicComboBoxUI {
    private PerfilCromatico tema;
    private boolean encima = false;

    public static <T> JComboBox<T> aplicar(JComboBox<T> combo, PerfilCromatico tema) {
        ComboApple ui = new ComboApple();
        ui.tema = tema;
        combo.setUI(ui);
        combo.setOpaque(false);
        combo.setFont(Estilo.semi(14f));
        combo.setBorder(new EmptyBorder(0, 12, 0, 6));
        combo.setFocusable(false);
        combo.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        combo.setPreferredSize(new Dimension(220, 36));
        combo.setMaximumRowCount(6);
        combo.setRenderer(new Renderizador(ui));
        combo.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { ui.encima = true; combo.repaint(); }
            @Override public void mouseExited(MouseEvent e)  { ui.encima = false; combo.repaint(); }
        });
        return combo;
    }

    /** Cambia los colores (al cambiar de tema). */
    public static void cambiarTema(JComboBox<?> combo, PerfilCromatico tema) {
        if (combo.getUI() instanceof ComboApple) ((ComboApple) combo.getUI()).tema = tema;
        combo.repaint();
    }

    @Override
    protected JButton createArrowButton() {
        JButton b = new JButton() {
            @Override protected void paintComponent(Graphics g0) {
                if (tema == null) return;
                Graphics2D g = Estilo.suave(g0);
                Color c = comboBox.isEnabled() ? tema.textoSecundario() : tema.textoDesactivado();
                g.setColor(c);
                g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                double cx = getWidth() / 2.0 - 2, cy = getHeight() / 2.0;
                Path2D p = new Path2D.Double();          // chevrón arriba/abajo, como en macOS
                p.moveTo(cx - 3.5, cy - 2); p.lineTo(cx, cy - 5.5); p.lineTo(cx + 3.5, cy - 2);
                p.moveTo(cx - 3.5, cy + 2); p.lineTo(cx, cy + 5.5); p.lineTo(cx + 3.5, cy + 2);
                g.draw(p);
                g.dispose();
            }
        };
        b.setContentAreaFilled(false);
        b.setBorderPainted(false);
        b.setFocusPainted(false);
        b.setOpaque(false);
        b.setPreferredSize(new Dimension(24, 24));
        return b;
    }

    @Override
    public void paint(Graphics g0, JComponent c) {
        Graphics2D g = Estilo.suave(g0);
        int w = c.getWidth(), h = c.getHeight();
        if (!tema.esOscuro()) {
            g.setColor(new Color(0, 0, 0, comboBox.isEnabled() ? 12 : 6));
            g.fill(new RoundRectangle2D.Double(0, 1, w, h - 1, 12, 12));
        }
        Color f = encima && comboBox.isEnabled() ? tema.campoHover() : tema.campo();
        if (!comboBox.isEnabled()) f = PerfilCromatico.alfa(f, f.getAlpha() / 2);
        g.setColor(f);
        g.fill(new RoundRectangle2D.Double(0, 0, w, h - 1, 12, 12));
        g.dispose();
        super.paint(g0, c);
    }

    @Override
    public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) { }

    @Override
    public void paintCurrentValue(Graphics g0, Rectangle bounds, boolean hasFocus) {
        Graphics2D g = Estilo.suave(g0);
        Object v = comboBox.getSelectedItem();
        g.setFont(comboBox.getFont());
        g.setColor(comboBox.isEnabled() ? tema.texto() : tema.textoDesactivado());
        String s = v == null ? "" : v.toString();
        Estilo.textoCentradoV(g, Estilo.recortar(g.getFontMetrics(), s, bounds.width - 4), bounds.x, bounds.y, bounds.height);
        g.dispose();
    }

    @Override
    protected ComboPopup createPopup() {
        BasicComboPopup p = new BasicComboPopup(comboBox) {
            @Override public void show() {
                Color fondo = tema.esOscuro() ? new Color(44, 44, 46) : new Color(250, 250, 252);
                list.setBackground(fondo);
                setBackground(fondo);
                setBorder(BorderFactory.createLineBorder(tema.esOscuro() ? new Color(70, 70, 74) : new Color(215, 215, 220)));
                super.show();
            }
        };
        p.getList().setFont(Estilo.normal(14f));
        p.getList().setFixedCellHeight(32);
        return p;
    }

    /** Filas del menú: texto con margen y una marca ✓ en la opción elegida. */
    private static class Renderizador extends DefaultListCellRenderer {
        private final ComboApple ui;
        Renderizador(ComboApple ui) { this.ui = ui; }

        @Override
        public Component getListCellRendererComponent(JList<?> lista, Object valor, int i, boolean sel, boolean foco) {
            super.getListCellRendererComponent(lista, valor, i, sel, foco);
            PerfilCromatico t = ui.tema;
            boolean elegido = valor != null && valor.equals(ui.comboBox.getSelectedItem());
            setText((elegido ? "✓  " : "     ") + (valor == null ? "" : valor));
            setBorder(new EmptyBorder(0, 8, 0, 12));
            setFont(Estilo.normal(14f));
            setOpaque(true);
            if (sel) { setBackground(t.acento()); setForeground(t.textoSobreAcento()); }
            else { setBackground(lista.getBackground()); setForeground(t.texto()); }
            return this;
        }
    }
}
