package vista;

import modelo.GestorHistorialUCEN.Nota;
import modelo.PerfilCromatico;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** Lista de notas de sesiones anteriores, cada una en una tarjeta con su fecha y hora. */
public class PanelHistorialNotas extends JPanel {
    private PerfilCromatico tema;
    private final JPanel lista = new JPanel();

    public PanelHistorialNotas(PerfilCromatico tema) {
        super(new BorderLayout());
        this.tema = tema;
        setOpaque(false);
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        JPanel envoltura = new JPanel(new BorderLayout());     // para que las tarjetas no se estiren en alto
        envoltura.setOpaque(false);
        envoltura.add(lista, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(envoltura, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(6, 0));
        scroll.getVerticalScrollBar().setOpaque(false);
        add(scroll, BorderLayout.CENTER);
        setPreferredSize(new Dimension(440, 340));
    }

    public void setTema(PerfilCromatico t) { this.tema = t; }

    public void mostrar(List<Nota> notas) {
        lista.removeAll();
        if (notas.isEmpty()) {
            JLabel vacio = new JLabel("Aún no hay notas de sesiones anteriores.");
            vacio.setFont(Estilo.normal(14f));
            vacio.setForeground(tema.textoSecundario());
            vacio.setBorder(new EmptyBorder(20, 6, 0, 0));
            lista.add(vacio);
        }
        for (Nota n : notas) {
            lista.add(tarjeta(n));
            lista.add(Box.createVerticalStrut(10));
        }
        lista.revalidate();
        lista.repaint();
    }

    private JComponent tarjeta(Nota n) {
        JPanel t = new JPanel(new BorderLayout(0, 6)) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = Estilo.suave(g0);
                g.setColor(tema.notasPapel());
                g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 24, 24));
                g.dispose();
            }
        };
        t.setOpaque(false);
        t.setBorder(new EmptyBorder(12, 16, 14, 16));
        JLabel fecha = new JLabel(n.fechaTexto());
        fecha.setFont(Estilo.semi(13f));
        fecha.setForeground(tema.notasTitulo());
        JTextArea texto = new JTextArea(n.getTexto());
        texto.setEditable(false);
        texto.setLineWrap(true);
        texto.setWrapStyleWord(true);
        texto.setOpaque(false);
        texto.setFont(Estilo.normal(14f));
        texto.setForeground(tema.notasTinta());
        texto.setBorder(null);
        t.add(fecha, BorderLayout.NORTH);
        t.add(texto, BorderLayout.CENTER);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        return t;
    }
}
