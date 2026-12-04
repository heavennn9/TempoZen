package vista;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Ventana tipo widget: sin bordes, siempre encima de las demás aplicaciones, con vidrio translúcido,
 * que se puede mover pero no redimensionar.
 *
 * Cambio de pantalla (monitores con distinta resolución o escala en Windows):
 *  - se usa UN solo tipo de transparencia (por píxel). Antes se mezclaba con setOpacity(), y esa combinación
 *    deja la ventana dibujada a medias tras un cambio de escala;
 *  - al arrastrar, la ventana sigue al puntero (posición del mouse menos el punto donde se tomó), en vez de sumar
 *    distancias, que en pantallas con escalas distintas hace saltar la ventana;
 *  - cuando la ventana pasa a otra pantalla (cambia su GraphicsConfiguration) o el sistema le cambia el tamaño,
 *    se vuelve a armar (pack) y se deja completa dentro de la pantalla.
 */
public class VentanaPrincipal extends JFrame {
    private final VistaPrincipal vista = new VistaPrincipal();
    private final boolean transparente;
    private TrayIcon bandeja;
    private Point agarre;                      // punto de la ventana donde se tomó con el mouse
    private Runnable alCerrar = () -> { };
    private boolean reajustando = false;
    private int reajustes = 0;                 // cuántas veces se rearmó la ventana (para pruebas)

    public VentanaPrincipal() {
        super("TempoZen");
        setUndecorated(true);               // sin bordes de ventana
        setAlwaysOnTop(true);               // flota encima de otras aplicaciones
        setResizable(false);                // el usuario no puede cambiar el tamaño
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setIconImages(Logo.iconos());       // logo en la barra de tareas y en Alt+Tab
        transparente = soportaTransparencia(this);
        if (transparente) setBackground(new Color(0, 0, 0, 0));   // el vidrio lo dibuja VistaPrincipal
        else vista.setVidrioOpaco(true);
        setContentPane(vista);

        // arrastrar el widget: la ventana sigue al puntero
        MouseAdapter mover = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (!SwingUtilities.isLeftMouseButton(e)) return;
                agarre = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), getRootPane());
            }
            @Override public void mouseDragged(MouseEvent e) {
                if (agarre == null) return;
                Point p = e.getLocationOnScreen();
                setLocation(p.x - agarre.x, p.y - agarre.y);
            }
            @Override public void mouseReleased(MouseEvent e) {
                if (agarre == null) return;
                agarre = null;
                ajustarDentroDePantalla(VentanaPrincipal.this);
            }
        };
        vista.addMouseListener(mover);
        vista.addMouseMotionListener(mover);
        vista.getPanelProgreso().addMouseListener(mover);
        vista.getPanelProgreso().addMouseMotionListener(mover);

        // la ventana pasó a otra pantalla: se rearma con la escala nueva
        addPropertyChangeListener("graphicsConfiguration", e -> SwingUtilities.invokeLater(this::reajustarAPantalla));
        // el sistema le cambió el tamaño (por ejemplo al cambiar la escala): se vuelve al tamaño correcto
        addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                if (!reajustando && !getSize().equals(getPreferredSize())) SwingUtilities.invokeLater(VentanaPrincipal.this::reajustarAPantalla);
            }
        });

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { salir(); }
            @Override public void windowDeiconified(java.awt.event.WindowEvent e) { SwingUtilities.invokeLater(VentanaPrincipal.this::reajustarAPantalla); }
        });
        vista.getBtnMinimizar().addActionListener(e -> setState(Frame.ICONIFIED));
        vista.getBtnCerrar().addActionListener(e -> salir());
        crearBandeja();
    }

    /** true si la pantalla permite ventanas con transparencia por píxel. */
    public static boolean soportaTransparencia(Window w) {
        try {
            GraphicsConfiguration gc = w.getGraphicsConfiguration();
            GraphicsDevice gd = gc != null ? gc.getDevice()
                    : GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            return gd.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT);
        } catch (UnsupportedOperationException e) {   // incluye HeadlessException
            return false;
        }
    }

    /**
     * Vuelve a armar la ventana: recalcula el diseño con la escala de la pantalla actual, fuerza un cambio real
     * de tamaño (así Windows crea de nuevo el búfer de la ventana transparente) y la deja dentro de la pantalla.
     */
    public void reajustarAPantalla() {
        if (reajustando || !isDisplayable()) return;
        reajustando = true;
        try {
            reajustes++;
            vista.invalidate();
            Dimension d = getPreferredSize();
            setSize(d.width + 1, d.height);      // cambio real de tamaño...
            pack();                              // ...y de vuelta al tamaño correcto
            validate();
            ajustarDentroDePantalla(this);
            vista.repaint();
            repaint();
        } finally {
            reajustando = false;
        }
    }

    public int getReajustes() { return reajustes; }

    /** Deja la ventana completa dentro de la pantalla donde está la mayor parte de ella (sin contar la sombra). */
    public static void ajustarDentroDePantalla(Window w) {
        Rectangle util = areaUtil(w);
        if (util == null) return;
        int m = VistaPrincipal.MARGEN_SOMBRA;
        int x = w.getX(), y = w.getY();
        int maxX = util.x + util.width - w.getWidth() + m, maxY = util.y + util.height - w.getHeight() + m;
        x = Math.max(util.x - m, Math.min(x, maxX));
        y = Math.max(util.y - m, Math.min(y, maxY));
        if (x != w.getX() || y != w.getY()) w.setLocation(x, y);
    }

    /** Área útil (sin la barra de tareas) de la pantalla que contiene el centro de la ventana. */
    static Rectangle areaUtil(Window w) {
        try {
            GraphicsConfiguration elegida = null;
            Point centro = new Point(w.getX() + w.getWidth() / 2, w.getY() + w.getHeight() / 2);
            long mejor = -1;
            for (GraphicsDevice gd : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
                GraphicsConfiguration gc = gd.getDefaultConfiguration();
                Rectangle b = gc.getBounds();
                if (b.contains(centro)) { elegida = gc; break; }
                Rectangle inter = b.intersection(w.getBounds());
                long area = inter.isEmpty() ? 0 : (long) inter.width * inter.height;
                if (area > mejor) { mejor = area; elegida = gc; }
            }
            if (elegida == null) elegida = w.getGraphicsConfiguration();
            Rectangle b = elegida.getBounds();
            Insets in = Toolkit.getDefaultToolkit().getScreenInsets(elegida);
            return new Rectangle(b.x + in.left, b.y + in.top, b.width - in.left - in.right, b.height - in.top - in.bottom);
        } catch (HeadlessException e) {
            return null;
        }
    }

    /** Muestra el widget arriba a la derecha de la pantalla principal. */
    public void mostrar() {
        pack();
        GraphicsConfiguration gc = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        Rectangle b = gc.getBounds();
        Insets in = Toolkit.getDefaultToolkit().getScreenInsets(gc);
        int m = VistaPrincipal.MARGEN_SOMBRA;
        setLocation(b.x + b.width - in.right - getWidth() - 20 + m, b.y + in.top + 20 - m);
        setVisible(true);
    }

    /** Icono junto al reloj de Windows: permite ocultar el widget y volver a mostrarlo. */
    private void crearBandeja() {
        if (!SystemTray.isSupported()) return;
        try {
            PopupMenu menu = new PopupMenu();
            MenuItem mostrar = new MenuItem("Mostrar");
            MenuItem ocultar = new MenuItem("Ocultar");
            MenuItem cerrar = new MenuItem("Salir");
            mostrar.addActionListener(e -> restaurar());
            ocultar.addActionListener(e -> setVisible(false));
            cerrar.addActionListener(e -> salir());
            menu.add(mostrar);
            menu.add(ocultar);
            menu.addSeparator();
            menu.add(cerrar);

            Dimension tam = SystemTray.getSystemTray().getTrayIconSize();
            bandeja = new TrayIcon(Logo.crear(Math.max(16, Math.max(tam.width, tam.height))), "TempoZen", menu);
            bandeja.setImageAutoSize(true);
            bandeja.addActionListener(e -> restaurar());   // doble clic
            SystemTray.getSystemTray().add(bandeja);
        } catch (Exception e) {
            bandeja = null;   // sin bandeja del sistema: el widget funciona igual
        }
    }

    private void restaurar() {
        setVisible(true);
        setState(Frame.NORMAL);
        toFront();
        SwingUtilities.invokeLater(this::reajustarAPantalla);
    }

    /** Código que debe ejecutarse justo antes de cerrar (por ejemplo, guardar las notas). */
    public void setAlCerrar(Runnable r) { this.alCerrar = r; }

    private void salir() {
        try { alCerrar.run(); } catch (RuntimeException ignorada) { }
        if (bandeja != null) SystemTray.getSystemTray().remove(bandeja);
        dispose();
        System.exit(0);
    }

    public boolean isTransparente() { return transparente; }
    public VistaPrincipal getVista() { return vista; }
}
