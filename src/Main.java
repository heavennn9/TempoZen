import controlador.ControladorTemporizador;
import modelo.GestorHistorialUCEN;
import vista.VentanaPrincipal;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        // En Windows, las ventanas transparentes con el dibujo por Direct3D se corrompen al pasar a un
        // monitor con otra escala o resolución. Se usa el dibujo por software (debe fijarse antes de crear ventanas).
        System.setProperty("sun.java2d.d3d", "false");
        System.setProperty("sun.java2d.noddraw", "true");

        SwingUtilities.invokeLater(() -> {
            VentanaPrincipal ventana = new VentanaPrincipal();
            ControladorTemporizador controlador =
                new ControladorTemporizador(ventana.getVista(), new GestorHistorialUCEN("datos"));
            ventana.setAlCerrar(controlador::guardarNotas);   // se guardan las notas al cerrar
            ventana.mostrar();
        });
    }
}
