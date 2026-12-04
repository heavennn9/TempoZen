package vista;

import modelo.PerfilCromatico;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Barra del tiempo con forma de cápsula (estilo Apple). Un punto de color indica el estado
 * y, durante la sesión, un relleno translúcido se va vaciando de a poco a medida que pasa el tiempo.
 */
public class PanelProgreso extends JPanel {
    public static final int ALTO = 44;

    private PerfilCromatico perfil;
    private double progresoObjetivo = 0;
    private double progresoVisible = 0;
    private float brillo = 0f;              // lo usa el notificador (parpadeo suave)
    private boolean mostrarTiempo = false;
    private boolean enPausa = false;
    private String fase = "Listo";
    private String tiempo = "00:00";
    private String aviso = null;            // mensaje temporal que reemplaza a la fase

    private final Timer animacion = new Timer(40, e -> {
        double d = progresoObjetivo - progresoVisible;
        if (Math.abs(d) < 0.0005) {
            progresoVisible = progresoObjetivo;
            ((Timer) e.getSource()).stop();
        } else {
            progresoVisible += d * 0.12;
        }
        repaint();
    });
    private final Timer temporizadorAviso = new Timer(2500, e -> limpiarAviso());

    public PanelProgreso(PerfilCromatico perfil) {
        this.perfil = perfil;
        setOpaque(false);
        setPreferredSize(new Dimension(300, ALTO));
        setMinimumSize(new Dimension(120, ALTO));
        setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));   // se puede arrastrar desde aquí
        temporizadorAviso.setRepeats(false);
    }

    public void setPerfil(PerfilCromatico p)   { this.perfil = p; repaint(); }
    public void setMostrarTiempo(boolean m)    { this.mostrarTiempo = m; repaint(); }
    public void setBrillo(float b)             { this.brillo = b; repaint(); }
    public void setMensaje(String m)           { setToolTipText(m); }
    public void setEnPausa(boolean p)          { this.enPausa = p; repaint(); }

    /** Muestra un mensaje sobre la barra. Con milisegundos = 0 se queda hasta limpiarAviso(). */
    public void mostrarAviso(String texto, int milisegundos) {
        temporizadorAviso.stop();
        aviso = texto;
        if (milisegundos > 0) {
            temporizadorAviso.setInitialDelay(milisegundos);
            temporizadorAviso.restart();
        }
        repaint();
    }

    public void limpiarAviso() {
        temporizadorAviso.stop();
        aviso = null;
        repaint();
    }

    public String getAviso() { return aviso; }
    public String getFase()  { return fase; }

    /** Mueve el progreso con una transición suave (o salta si se reinicia la fase). */
    public void setProgreso(double p) {
        if (p < progresoVisible - 0.5) {
            setProgresoInmediato(p);
            return;
        }
        progresoObjetivo = p;
        if (!animacion.isRunning()) animacion.start();
    }

    public void setProgresoInmediato(double p) {
        animacion.stop();
        progresoObjetivo = p;
        progresoVisible = p;
        repaint();
    }

    public void setTextos(String fase, String tiempo) {
        this.fase = fase;
        this.tiempo = tiempo;
        repaint();
    }

    /** Color del punto de estado. */
    Color colorEstado() {
        if (aviso != null && aviso.startsWith("Escuchando")) return PerfilCromatico.ROJO_CERRAR;
        if ("Listo".equals(fase)) return PerfilCromatico.VERDE;
        if (enPausa) return PerfilCromatico.NARANJA;
        if ("Descanso".equals(fase)) return PerfilCromatico.CELESTE;
        return PerfilCromatico.VERDE;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Estilo.suave(g0);
        int w = getWidth(), h = getHeight();
        RoundRectangle2D capsula = new RoundRectangle2D.Double(0, 0, w, h, h, h);

        g.setColor(perfil.capsula());
        g.fill(capsula);

        // lo que queda del bloque: un relleno que se vacía de izquierda a derecha
        boolean sesionActiva = !"Listo".equals(fase);
        if (sesionActiva) {
            int relleno = (int) Math.round(w * Math.max(0, 1.0 - progresoVisible));
            if (relleno > 0) {
                Shape antes = g.getClip();
                g.clip(capsula);
                Color izq = perfil.obtenerColorBarra(0);
                Color der = perfil.obtenerColorBarra(progresoVisible);
                if (enPausa) { izq = PerfilCromatico.alfa(izq, izq.getAlpha() / 2); der = PerfilCromatico.alfa(der, der.getAlpha() / 2); }
                g.setPaint(new GradientPaint(0, 0, izq, Math.max(relleno, 1), 0, der));
                g.fillRect(0, 0, relleno, h);
                g.setClip(antes);
            }
        }

        // punto de estado
        double dot = 8;
        g.setColor(colorEstado());
        g.fill(new Ellipse2D.Double(16, (h - dot) / 2.0, dot, dot));

        // texto: estado (o aviso) a la izquierda, tiempo a la derecha
        Color texto = perfil.texto();
        int xTexto = 32;
        int derecha = 16;
        if (mostrarTiempo && aviso == null && sesionActiva) {
            g.setFont(Estilo.semi(15f));
            FontMetrics fm = g.getFontMetrics();
            g.setColor(texto);
            Estilo.textoCentradoV(g, tiempo, w - 16 - fm.stringWidth(tiempo), 0, h);
            derecha = 16 + fm.stringWidth(tiempo) + 10;
        }
        String izq = aviso != null ? aviso : (enPausa ? fase + " · en pausa" : fase);
        g.setFont(aviso != null ? Estilo.normal(14f) : Estilo.normal(16f));
        g.setColor(texto);
        Estilo.textoCentradoV(g, Estilo.recortar(g.getFontMetrics(), izq, w - xTexto - derecha), xTexto, 0, h);

        if (brillo > 0f) {   // parpadeo suave de aviso
            g.setColor(new Color(255, 255, 255, (int) (brillo * 110)));
            g.fill(capsula);
        }
        g.dispose();
    }
}
