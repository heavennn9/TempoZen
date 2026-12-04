package vista;

import modelo.PerfilCromatico;
import modelo.TipoSesion;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Contenido del widget (estilo Apple): arriba el botón de notas, la cápsula del tiempo y los botones
 * de ajustes, minimizar y cerrar; abajo se despliega con animación la configuración o las notas
 * (nunca las dos a la vez). Todo se dibuja sobre un vidrio translúcido con sombra suave.
 */
public class VistaPrincipal extends JPanel {
    public static final String CONFIG = "config";
    public static final String NOTAS = "notas";
    /** Espacio transparente alrededor del vidrio, donde se dibuja la sombra. */
    public static final int MARGEN_SOMBRA = 14;
    private static final int RELLENO = 16;
    private static final int ANCHO_CUERPO = 576;
    private static final String TEXTO_ATAJO = "Ctrl + Alt + V  ·  Hablar con el asistente";

    private PerfilCromatico perfil;
    private boolean vidrioOpaco = false;     // si el sistema no permite transparencia

    private final PanelProgreso panelProgreso;
    private final ZonaDesplegable zona = new ZonaDesplegable(ANCHO_CUERPO - 2 * RELLENO);
    private final JPanel panelControles = new JPanel();
    private final PanelNotas panelNotas;
    private final BotonIcono btnNotas = new BotonIcono(BotonIcono.Tipo.NOTAS, "Notas (pulsa 3 veces para ver el historial)");
    private final BotonIcono btnConfig = new BotonIcono(BotonIcono.Tipo.MENU, "Ajustes");
    private final BotonIcono btnMinimizar = new BotonIcono(BotonIcono.Tipo.MINIMIZAR, "Minimizar");
    private final BotonIcono btnCerrar = new BotonIcono(BotonIcono.Tipo.CERRAR, "Cerrar");

    private final JComboBox<TipoSesion> cmbTipo = new JComboBox<>(TipoSesion.values());
    private final JComboBox<PerfilCromatico> cmbPerfil = new JComboBox<>(PerfilCromatico.perfilesPredefinidos());
    private final JComboBox<String> cmbAlerta = new JComboBox<>(new String[] {
        NotificadorVisualSuave.VISUAL, NotificadorVisualSuave.SONIDO,
        NotificadorVisualSuave.AMBOS, NotificadorVisualSuave.SILENCIO });
    private final Interruptor chkMostrarTiempo = new Interruptor("Mostrar tiempo numérico");
    private final JSlider sldVolumen = new JSlider(0, 100, 50);
    private final JLabel lblValorVolumen = new JLabel("", SwingConstants.RIGHT);
    private final BotonSuave btnIniciar = new BotonSuave("Iniciar", BotonSuave.Variante.PRIMARIO);
    private final BotonSuave btnPausar = new BotonSuave("Pausar");
    private final BotonSuave btnReiniciar = new BotonSuave("Reiniciar");
    private final JLabel lblCiclo = new JLabel("Ciclo: -", SwingConstants.CENTER);
    private final JLabel lblAtajo = new JLabel(TEXTO_ATAJO, SwingConstants.CENTER);
    private final List<JLabel> etiquetas = new ArrayList<>();

    public VistaPrincipal() {
        super(new BorderLayout(0, 0));
        setOpaque(false);
        int borde = MARGEN_SOMBRA + RELLENO;
        setBorder(new EmptyBorder(borde, borde, borde, borde));
        perfil = (PerfilCromatico) cmbPerfil.getSelectedItem();
        panelProgreso = new PanelProgreso(perfil);
        panelNotas = new PanelNotas(perfil);

        // fila superior: [notas] [cápsula del tiempo] [ajustes][minimizar][cerrar]
        JPanel fila = new JPanel(new BorderLayout(12, 0));
        fila.setOpaque(false);
        fila.add(centrarVertical(btnNotas), BorderLayout.WEST);
        fila.add(panelProgreso, BorderLayout.CENTER);
        JPanel iconos = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        iconos.setOpaque(false);
        iconos.add(btnConfig);
        iconos.add(btnMinimizar);
        iconos.add(btnCerrar);
        fila.add(centrarVertical(iconos), BorderLayout.EAST);
        fila.setPreferredSize(new Dimension(ANCHO_CUERPO - 2 * RELLENO, PanelProgreso.ALTO));
        add(fila, BorderLayout.NORTH);

        construirControles();
        zona.agregar(CONFIG, panelControles);
        zona.agregar(NOTAS, panelNotas);
        add(zona, BorderLayout.CENTER);

        sldVolumen.addChangeListener(e -> actualizarTextoVolumen());
        btnPausar.setEnabled(false);
        aplicarTema(perfil);
        actualizarTextoVolumen();
    }

    private static JPanel centrarVertical(JComponent c) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setOpaque(false);
        p.add(c);
        return p;
    }

    /** Panel de ajustes: tarjeta con las opciones, botones centrados, ciclo y atajo del asistente. */
    private void construirControles() {
        panelControles.setLayout(new BoxLayout(panelControles, BoxLayout.Y_AXIS));
        panelControles.setOpaque(false);
        panelControles.setBorder(new EmptyBorder(12, 0, 0, 0));

        JPanel tarjeta = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = Estilo.suave(g0);
                g.setColor(perfil.tarjeta());
                g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 36, 36));
                g.dispose();
            }
        };
        tarjeta.setOpaque(false);
        tarjeta.setBorder(new EmptyBorder(14, 16, 12, 16));

        ComboApple.aplicar(cmbTipo, perfil);
        ComboApple.aplicar(cmbPerfil, perfil);
        ComboApple.aplicar(cmbAlerta, perfil);
        SliderApple.aplicar(sldVolumen, perfil);
        sldVolumen.getAccessibleContext().setAccessibleName("Volumen de la música");

        JPanel cabeceraVolumen = new JPanel(new BorderLayout());
        cabeceraVolumen.setOpaque(false);
        JLabel lblVolumen = etiqueta("Volumen de la música");
        cabeceraVolumen.add(lblVolumen, BorderLayout.WEST);
        lblValorVolumen.setFont(Estilo.normal(13f));
        cabeceraVolumen.add(lblValorVolumen, BorderLayout.EAST);

        GridBagConstraints c = new GridBagConstraints();
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        poner(tarjeta, etiqueta("Tipo de sesión"), 0, 0, 1, c, new Insets(0, 0, 6, 8));
        poner(tarjeta, etiqueta("Colores"), 1, 0, 1, c, new Insets(0, 8, 6, 0));
        poner(tarjeta, cmbTipo, 0, 1, 1, c, new Insets(0, 0, 12, 8));
        poner(tarjeta, cmbPerfil, 1, 1, 1, c, new Insets(0, 8, 12, 0));
        poner(tarjeta, etiqueta("Aviso al terminar"), 0, 2, 1, c, new Insets(0, 0, 6, 8));
        poner(tarjeta, cabeceraVolumen, 1, 2, 1, c, new Insets(0, 8, 6, 0));
        poner(tarjeta, cmbAlerta, 0, 3, 1, c, new Insets(0, 0, 10, 8));
        poner(tarjeta, sldVolumen, 1, 3, 1, c, new Insets(4, 6, 10, 0));
        poner(tarjeta, chkMostrarTiempo, 0, 4, 2, c, new Insets(2, 0, 0, 0));
        tarjeta.setAlignmentX(Component.CENTER_ALIGNMENT);
        tarjeta.setMaximumSize(new Dimension(Integer.MAX_VALUE, tarjeta.getPreferredSize().height));
        panelControles.add(tarjeta);
        panelControles.add(Box.createVerticalStrut(18));

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        botones.setOpaque(false);
        botones.add(btnIniciar);
        botones.add(btnPausar);
        botones.add(btnReiniciar);
        botones.setAlignmentX(Component.CENTER_ALIGNMENT);
        botones.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        panelControles.add(botones);
        panelControles.add(Box.createVerticalStrut(14));

        lblCiclo.setFont(Estilo.semi(15f));
        lblAtajo.setFont(Estilo.normal(12f));
        for (JLabel l : new JLabel[] {lblCiclo, lblAtajo}) {
            l.setAlignmentX(Component.CENTER_ALIGNMENT);
            panelControles.add(l);
        }
        panelControles.add(Box.createVerticalStrut(2));
    }

    private JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(Estilo.semi(13f));
        etiquetas.add(l);
        return l;
    }

    private static void poner(JPanel p, JComponent comp, int x, int y, int ancho, GridBagConstraints c, Insets m) {
        c.gridx = x;
        c.gridy = y;
        c.gridwidth = ancho;
        c.insets = m;
        p.add(comp, c);
    }

    private void actualizarTextoVolumen() {
        int v = sldVolumen.getValue();
        lblValorVolumen.setText(v == 0 ? "Sin música" : v + " %");
        sldVolumen.setToolTipText(v == 0 ? "Volumen en 0: sin música relajante" : "Volumen de la música: " + v + " %");
    }

    /** Si el sistema no permite ventanas transparentes, el vidrio se pinta opaco. */
    public void setVidrioOpaco(boolean b) { vidrioOpaco = b; repaint(); }

    /** Vidrio translúcido con sombra; las esquinas se redondean como cápsula cuando no hay menú abierto. */
    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Estilo.suave(g0);
        int m = vidrioOpaco ? 0 : MARGEN_SOMBRA;
        double x = m, y = m, w = getWidth() - 2.0 * m, h = getHeight() - 2.0 * m;
        double capsula = h / 2.0;
        double abierto = Math.min(1.0, zona.getPreferredSize().height / 40.0);
        double radio = capsula + (30 - capsula) * abierto;
        if (vidrioOpaco) radio = 0;

        if (!vidrioOpaco) Estilo.sombra(g, x, y, w, h, radio, 12, perfil.esOscuro() ? 0.42f : 0.20f, 3);
        RoundRectangle2D cuerpo = new RoundRectangle2D.Double(x, y, w, h, radio * 2, radio * 2);
        Color a = perfil.vidrioA(), b = perfil.vidrioB();
        if (vidrioOpaco) { a = PerfilCromatico.alfa(a, 255); b = PerfilCromatico.alfa(b, 255); }
        g.setPaint(new GradientPaint((float) x, (float) y, a, (float) (x + w), (float) (y + h), b));
        g.fill(cuerpo);
        if (!vidrioOpaco) {
            g.setStroke(new BasicStroke(1f));
            g.setColor(perfil.bordeExterior());
            g.draw(cuerpo);
            g.setColor(perfil.bordeVentana());
            g.draw(new RoundRectangle2D.Double(x + 1, y + 1, w - 2, h - 2, radio * 2 - 2, radio * 2 - 2));
        }
        g.dispose();
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension d = super.getPreferredSize();
        return new Dimension(ANCHO_CUERPO + 2 * MARGEN_SOMBRA, d.height);
    }

    /** Solo el vidrio recibe clics: la sombra transparente deja pasar el mouse a la ventana de atrás. */
    @Override
    public boolean contains(int x, int y) {
        if (vidrioOpaco) return super.contains(x, y);
        return x >= MARGEN_SOMBRA && y >= MARGEN_SOMBRA && x < getWidth() - MARGEN_SOMBRA && y < getHeight() - MARGEN_SOMBRA;
    }

    /** Pinta todo con los colores del tema elegido. */
    public void aplicarTema(PerfilCromatico p) {
        this.perfil = p;
        panelProgreso.setPerfil(p);
        panelNotas.setTema(p);
        for (JLabel l : etiquetas) l.setForeground(p.texto());
        lblValorVolumen.setForeground(p.textoSecundario());
        lblCiclo.setForeground(p.texto());
        lblAtajo.setForeground(p.textoSecundario());
        chkMostrarTiempo.setTema(p);
        for (BotonSuave b : new BotonSuave[] {btnIniciar, btnPausar, btnReiniciar}) b.setTema(p);
        for (BotonIcono b : new BotonIcono[] {btnNotas, btnConfig, btnMinimizar, btnCerrar}) b.setTema(p);
        for (JComboBox<?> cb : new JComboBox<?>[] {cmbTipo, cmbPerfil, cmbAlerta}) ComboApple.cambiarTema(cb, p);
        SliderApple.cambiarTema(sldVolumen, p);
        repaint();
    }

    public PerfilCromatico getTema() { return perfil; }

    // ------------------------------------------------------------- menús

    public void alternarConfig() { zona.alternar(CONFIG); actualizarBotonesActivos(); }
    public void alternarNotas()  { zona.alternar(NOTAS); actualizarBotonesActivos(); }
    public void cerrarMenus()    { zona.cerrar(); actualizarBotonesActivos(); }
    public void abrirConfig()    { zona.abrir(CONFIG); actualizarBotonesActivos(); }
    public void abrirConfigSinAnimar() { zona.abrirSinAnimar(CONFIG); actualizarBotonesActivos(); }
    public void abrirNotasSinAnimar()  { zona.abrirSinAnimar(NOTAS); actualizarBotonesActivos(); }
    public void cerrarMenusSinAnimar() { zona.cerrarSinAnimar(); actualizarBotonesActivos(); }
    public boolean isConfigAbierto() { return zona.isAbierta(CONFIG); }
    public boolean isNotasAbierto()  { return zona.isAbierta(NOTAS); }
    public boolean isAlgunMenuAbierto() { return zona.abierta() != null; }

    /** El botón del menú abierto se pinta destacado (azul en ajustes, amarillo en notas). */
    private void actualizarBotonesActivos() {
        btnConfig.setActivo(zona.isAbierta(CONFIG));
        btnNotas.setActivo(zona.isAbierta(NOTAS));
    }

    /** Se avisa cuando un menú empieza a esconderse (para guardar las notas, por ejemplo). */
    public void setAlOcultarTarjeta(Consumer<String> c) { zona.setAlOcultar(c); }

    // ------------------------------------------------------------- estado

    public void setEstadoEnCurso(boolean enCurso) {
        btnIniciar.setEnabled(!enCurso);
        btnPausar.setEnabled(enCurso);
        cmbTipo.setEnabled(!enCurso);
    }

    public void setCiclo(String t) { lblCiclo.setText(t); }

    /** Muestra el estado del asistente bajo el ciclo; con null vuelve a mostrar el atajo. */
    public void setEstadoAsistente(String texto) {
        lblAtajo.setText(texto == null ? TEXTO_ATAJO : texto);
    }

    public void setAyudaAtajo(String ayuda) { lblAtajo.setToolTipText(ayuda); }

    public PanelProgreso getPanelProgreso()           { return panelProgreso; }
    public PanelNotas getPanelNotas()                 { return panelNotas; }
    public JComboBox<TipoSesion> getCmbTipo()         { return cmbTipo; }
    public JComboBox<PerfilCromatico> getCmbPerfil()  { return cmbPerfil; }
    public JComboBox<String> getCmbAlerta()           { return cmbAlerta; }
    public Interruptor getChkMostrarTiempo()          { return chkMostrarTiempo; }
    public JSlider getSldVolumen()                    { return sldVolumen; }
    public JLabel getLblValorVolumen()                { return lblValorVolumen; }
    public JButton getBtnIniciar()                    { return btnIniciar; }
    public JButton getBtnPausar()                     { return btnPausar; }
    public JButton getBtnReiniciar()                  { return btnReiniciar; }
    public BotonIcono getBtnNotas()                   { return btnNotas; }
    public BotonIcono getBtnConfig()                  { return btnConfig; }
    public JButton getBtnMinimizar()                  { return btnMinimizar; }
    public JButton getBtnCerrar()                     { return btnCerrar; }
}
