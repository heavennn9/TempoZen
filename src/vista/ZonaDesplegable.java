package vista;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Zona que se despliega y se repliega con una animación suave.
 * Contiene varias "tarjetas" (configuración, notas) pero solo una puede estar abierta a la vez:
 * si se abre otra, la actual se repliega primero y luego se despliega la nueva.
 */
public class ZonaDesplegable extends JPanel {
    private final Map<String, JComponent> tarjetas = new LinkedHashMap<>();
    private final int ancho;
    private String actual = null;        // tarjeta visible (puede estar abriéndose o cerrándose)
    private String pendiente = null;     // tarjeta que se abrirá cuando termine de cerrarse la actual
    private double alturaActual = 0;
    private int alturaObjetivo = 0;
    private Consumer<String> alOcultar;  // se avisa cuando una tarjeta empieza a ocultarse
    private final Timer animacion = new Timer(15, e -> paso());

    public ZonaDesplegable(int ancho) {
        super(null);
        this.ancho = ancho;
        setOpaque(false);
    }

    public void agregar(String nombre, JComponent contenido) {
        contenido.setVisible(false);
        tarjetas.put(nombre, contenido);
        add(contenido);
    }

    public void setAlOcultar(Consumer<String> c) { this.alOcultar = c; }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(ancho, (int) Math.round(alturaActual));
    }

    /** El contenido mantiene su tamaño completo y la zona lo va revelando de arriba hacia abajo. */
    @Override
    public void doLayout() {
        for (JComponent c : tarjetas.values())
            c.setBounds(0, 0, getWidth(), c.getPreferredSize().height);
    }

    /** Nombre de la tarjeta abierta (o que se está abriendo), o null si no hay ninguna. */
    public String abierta() {
        if (pendiente != null) return pendiente;
        if (actual != null && alturaObjetivo > 0) return actual;
        return null;
    }

    public boolean isAbierta(String nombre) { return nombre.equals(abierta()); }

    public void alternar(String nombre) {
        if (isAbierta(nombre)) cerrar(); else abrir(nombre);
    }

    public void abrir(String nombre) {
        if (isAbierta(nombre)) return;
        if (nombre.equals(actual) && pendiente == null) {      // se estaba cerrando: se vuelve a abrir
            alturaObjetivo = tarjetas.get(nombre).getPreferredSize().height;
            animacion.start();
        } else if (actual == null) {
            mostrarTarjeta(nombre);
        } else {
            if (alturaObjetivo > 0 && alOcultar != null) alOcultar.accept(actual);
            pendiente = nombre;
            alturaObjetivo = 0;
            animacion.start();
        }
    }

    public void cerrar() {
        if (actual != null && alturaObjetivo > 0 && alOcultar != null) alOcultar.accept(actual);
        pendiente = null;
        alturaObjetivo = 0;
        if (alturaActual > 0) animacion.start(); else terminarPaso();
    }

    /** Abre sin animación (se usa al arrancar y en las pruebas). */
    public void abrirSinAnimar(String nombre) {
        animacion.stop();
        pendiente = null;
        actual = nombre;
        for (Map.Entry<String, JComponent> e : tarjetas.entrySet()) e.getValue().setVisible(e.getKey().equals(nombre));
        alturaObjetivo = tarjetas.get(nombre).getPreferredSize().height;
        alturaActual = alturaObjetivo;
        reajustar();
    }

    public void cerrarSinAnimar() {
        animacion.stop();
        pendiente = null;
        alturaObjetivo = 0;
        alturaActual = 0;
        terminarPaso();
        reajustar();
    }

    private void mostrarTarjeta(String nombre) {
        actual = nombre;
        for (Map.Entry<String, JComponent> e : tarjetas.entrySet()) e.getValue().setVisible(e.getKey().equals(nombre));
        alturaObjetivo = tarjetas.get(nombre).getPreferredSize().height;
        animacion.start();
    }

    private void paso() {
        double diff = alturaObjetivo - alturaActual;
        double avance = Math.max(5, Math.abs(diff) * 0.22);     // frena suave al llegar
        if (Math.abs(diff) <= avance) {
            alturaActual = alturaObjetivo;
            animacion.stop();
            terminarPaso();
        } else {
            alturaActual += Math.signum(diff) * avance;
        }
        reajustar();
    }

    private void terminarPaso() {
        if (alturaActual > 0) return;
        if (pendiente != null) {
            String nombre = pendiente;
            pendiente = null;
            mostrarTarjeta(nombre);
        } else {
            actual = null;
            for (JComponent c : tarjetas.values()) c.setVisible(false);
        }
    }

    private void reajustar() {
        revalidate();
        Window w = SwingUtilities.getWindowAncestor(this);
        if (w != null) w.pack();
        repaint();
    }
}
