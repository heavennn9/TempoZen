package vista;

import modelo.GestorHistorialUCEN.Nota;
import modelo.PerfilCromatico;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/** Ventanita del historial de notas, con el mismo vidrio translúcido del widget. Se puede mover y cerrar. */
public class DialogoHistorialNotas extends JDialog {
    private PerfilCromatico tema;
    private final PanelHistorialNotas panel;
    private final JLabel titulo = new JLabel("Historial de notas");
    private final BotonIcono cerrar = new BotonIcono(BotonIcono.Tipo.CERRAR, "Cerrar");
    private final boolean transparente;
    private Point agarre;

    public DialogoHistorialNotas(Window duenio, PerfilCromatico tema) {
        super(duenio);
        this.tema = tema;
        this.panel = new PanelHistorialNotas(tema);
        setUndecorated(true);
        setAlwaysOnTop(true);
        setResizable(false);
        transparente = VentanaPrincipal.soportaTransparencia(this);
        if (transparente) setBackground(new Color(0, 0, 0, 0));
        setIconImages(Logo.iconos());

        JPanel fondo = new JPanel(new BorderLayout(0, 12)) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = Estilo.suave(g0);
                int m = transparente ? VistaPrincipal.MARGEN_SOMBRA : 0;
                double w = getWidth() - 2.0 * m, h = getHeight() - 2.0 * m;
                if (transparente) Estilo.sombra(g, m, m, w, h, 28, 12, DialogoHistorialNotas.this.tema.esOscuro() ? 0.42f : 0.2f, 3);
                RoundRectangle2D forma = new RoundRectangle2D.Double(m, m, w, h, transparente ? 56 : 0, transparente ? 56 : 0);
                Color a = DialogoHistorialNotas.this.tema.vidrioA(), b = DialogoHistorialNotas.this.tema.vidrioB();
                if (!transparente) { a = PerfilCromatico.alfa(a, 255); b = PerfilCromatico.alfa(b, 255); }
                g.setPaint(new GradientPaint(m, m, a, (float) (m + w), (float) (m + h), b));
                g.fill(forma);
                g.setColor(DialogoHistorialNotas.this.tema.bordeExterior());
                g.draw(forma);
                g.dispose();
            }
        };
        fondo.setOpaque(false);
        int borde = (transparente ? VistaPrincipal.MARGEN_SOMBRA : 0) + 18;
        fondo.setBorder(new EmptyBorder(borde, borde + 2, borde, borde));

        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        titulo.setFont(Estilo.semi(18f));
        cabecera.add(titulo, BorderLayout.WEST);
        cabecera.add(cerrar, BorderLayout.EAST);
        cerrar.addActionListener(e -> setVisible(false));
        fondo.add(cabecera, BorderLayout.NORTH);
        fondo.add(panel, BorderLayout.CENTER);
        setContentPane(fondo);

        MouseAdapter mover = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { agarre = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), DialogoHistorialNotas.this); }
            @Override public void mouseDragged(MouseEvent e) {
                if (agarre == null) return;
                Point p = e.getLocationOnScreen();
                setLocation(p.x - agarre.x, p.y - agarre.y);
            }
            @Override public void mouseReleased(MouseEvent e) { agarre = null; }
        };
        fondo.addMouseListener(mover);
        fondo.addMouseMotionListener(mover);
        cabecera.addMouseListener(mover);
        cabecera.addMouseMotionListener(mover);
        aplicarTema(tema);
        pack();
    }

    private void aplicarTema(PerfilCromatico t) {
        this.tema = t;
        panel.setTema(t);
        titulo.setForeground(t.texto());
        cerrar.setTema(t);
        repaint();
    }

    public void mostrar(List<Nota> notas, Window duenio, PerfilCromatico t) {
        aplicarTema(t);
        panel.mostrar(notas);
        pack();
        if (duenio != null && duenio.isShowing()) {
            setLocation(duenio.getX() + (duenio.getWidth() - getWidth()) / 2, duenio.getY() + duenio.getHeight() - 6);
            VentanaPrincipal.ajustarDentroDePantalla(this);
        }
        setVisible(true);
        toFront();
    }
}
