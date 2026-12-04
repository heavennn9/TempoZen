package vista;

import modelo.PerfilCromatico;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Libreta de notas (estilo app Notas): cabecera amarilla, hoja rayada con margen rojo. */
public class PanelNotas extends JPanel {
    public static final int ALTO_CABECERA = 44, ALTO_RENGLON = 34, RENGLONES = 5, ALTO_PIE = 36, MARGEN_ROJO = 32;

    private PerfilCromatico tema;

    /**
     * Área de texto que dibuja los renglones detrás de las letras.
     * Es un JTextPane para poder fijar el alto de cada línea (ALTO_RENGLON) y que el texto calce con los renglones.
     */
    private class AreaRayada extends JTextPane {
        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = Estilo.suave(g0);
            g.setColor(tema.notasRenglon());
            int alto = getFontMetrics(getFont()).getHeight();
            int primera = getInsets().top + alto + 4;                 // justo bajo la primera línea de texto
            int total = Math.max(getHeight(), getParent() != null ? getParent().getHeight() : 0);
            for (int y = primera; y < total; y += ALTO_RENGLON) g.fillRect(0, y, getWidth(), 1);
            g.dispose();
            super.paintComponent(g0);
        }

        /** Mismo ancho que el visor: así el texto se ajusta en renglones y no hay barra horizontal. */
        @Override
        public boolean getScrollableTracksViewportWidth() { return true; }
    }

    private final AreaRayada area = new AreaRayada();
    private final JLabel lblTitulo = new JLabel("Notas de esta sesión");
    private final JLabel lblFecha = new JLabel(LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy")));
    private final JLabel lblPie = new JLabel("Pulsa 3 veces el botón de notas para ver el historial");

    public PanelNotas(PerfilCromatico tema) {
        super(new BorderLayout());
        this.tema = tema;
        setOpaque(false);
        setBorder(new EmptyBorder(12, 0, 0, 0));          // separación con la barra

        area.setOpaque(false);
        area.setFont(Estilo.normal(15f));
        area.setBorder(new EmptyBorder(6, MARGEN_ROJO + 10, 0, 14));
        area.putClientProperty("caretWidth", 2);
        fijarAltoDeLinea();

        JScrollPane scroll = new JScrollPane(area, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        scroll.setViewportBorder(null);
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(6, 0));
        scroll.getVerticalScrollBar().setOpaque(false);
        scroll.setPreferredSize(new Dimension(300, ALTO_RENGLON * RENGLONES));

        lblTitulo.setFont(Estilo.semi(15f));
        lblFecha.setFont(Estilo.normal(13f));
        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        cabecera.setBorder(new EmptyBorder(0, 20, 0, 20));
        cabecera.add(lblTitulo, BorderLayout.WEST);
        cabecera.add(lblFecha, BorderLayout.EAST);
        cabecera.setPreferredSize(new Dimension(300, ALTO_CABECERA));

        lblPie.setFont(Estilo.italica(12f));
        lblPie.setBorder(new EmptyBorder(0, 20, 0, 20));
        lblPie.setPreferredSize(new Dimension(300, ALTO_PIE));

        JPanel hoja = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = Estilo.suave(g0);
                int w = getWidth(), h = getHeight();
                RoundRectangle2D forma = new RoundRectangle2D.Double(0, 0, w, h, 32, 32);
                if (!PanelNotas.this.tema.esOscuro()) {
                    g.setColor(new Color(0, 0, 0, 14));
                    g.fill(new RoundRectangle2D.Double(0, 1.5, w, h - 1, 32, 32));
                }
                g.setColor(PanelNotas.this.tema.notasPapel());
                g.fill(forma);
                Shape antes = g.getClip();
                g.clip(forma);
                g.setColor(PanelNotas.this.tema.notasCabecera());
                g.fillRect(0, 0, w, ALTO_CABECERA);
                g.setColor(PanelNotas.this.tema.notasRenglon());       // renglones también bajo el texto vacío y el pie
                g.fillRect(0, h - ALTO_PIE - 1, w, 1);
                g.setColor(PanelNotas.this.tema.notasMargen());         // margen rojo
                g.fillRect(MARGEN_ROJO, ALTO_CABECERA, 1, h - ALTO_CABECERA - ALTO_PIE);
                g.setClip(antes);
                g.dispose();
            }
        };
        hoja.setOpaque(false);
        hoja.add(cabecera, BorderLayout.NORTH);
        hoja.add(scroll, BorderLayout.CENTER);
        hoja.add(lblPie, BorderLayout.SOUTH);
        add(hoja, BorderLayout.CENTER);
        setTema(tema);
    }

    public void setTema(PerfilCromatico t) {
        this.tema = t;
        area.setForeground(t.notasTinta());
        area.setCaretColor(t.esOscuro() ? PerfilCromatico.AMARILLO_NOTAS : t.notasTinta());
        area.setSelectionColor(PerfilCromatico.alfa(PerfilCromatico.AMARILLO_NOTAS, 120));
        area.setSelectedTextColor(t.notasTinta());
        lblTitulo.setForeground(t.notasTitulo());
        lblFecha.setForeground(t.notasTitulo());
        lblPie.setForeground(t.notasPie());
        repaint();
    }

    /**
     * Cada línea de texto ocupa exactamente ALTO_RENGLON píxeles: el espacio que falta se agrega debajo de cada línea
     * (en ParagraphView el espacio extra es "alto de la línea x interlineado", y se trunca a entero).
     */
    private void fijarAltoDeLinea() {
        int alto = area.getFontMetrics(area.getFont()).getHeight();
        float interlineado = (ALTO_RENGLON - alto + 0.5f) / alto;
        javax.swing.text.Style base = area.getStyledDocument().getStyle(javax.swing.text.StyleContext.DEFAULT_STYLE);
        javax.swing.text.StyleConstants.setLineSpacing(base, interlineado);
        javax.swing.text.StyleConstants.setSpaceAbove(base, 0);
        javax.swing.text.StyleConstants.setSpaceBelow(base, 0);
        area.getStyledDocument().setParagraphAttributes(0, area.getDocument().getLength() + 1, base, false);
    }

    public String getTexto()          { return area.getText(); }
    public void setTexto(String t)    { area.setText(t); fijarAltoDeLinea(); }
    public JTextPane getArea()        { return area; }

    /** Agrega una línea al final de la nota (la usa el asistente). */
    public void agregarTexto(String texto) {
        String actual = area.getText();
        area.setText(actual.trim().isEmpty() ? texto : actual + "\n" + texto);
        fijarAltoDeLinea();
        area.setCaretPosition(area.getDocument().getLength());
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(300, 12 + ALTO_CABECERA + ALTO_RENGLON * RENGLONES + ALTO_PIE);
    }
}
