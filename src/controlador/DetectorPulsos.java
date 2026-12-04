package controlador;

/**
 * Reconoce varias pulsaciones seguidas de un botón: por ejemplo, 3 pulsaciones en menos de 0,6 segundos
 * (de la primera a la última). Cada pulsación se registra con su hora en milisegundos.
 */
public class DetectorPulsos {
    private final int cantidad;
    private final long ventanaMs;
    private final long[] horas;
    private int registrados = 0;

    public DetectorPulsos(int cantidad, long ventanaMs) {
        if (cantidad < 2) throw new IllegalArgumentException("cantidad debe ser al menos 2");
        this.cantidad = cantidad;
        this.ventanaMs = ventanaMs;
        this.horas = new long[cantidad];
    }

    /** Registra una pulsación. Devuelve true si con esta se completan las pulsaciones seguidas pedidas. */
    public boolean registrar(long ahora) {
        System.arraycopy(horas, 1, horas, 0, cantidad - 1);   // se guardan solo las últimas
        horas[cantidad - 1] = ahora;
        registrados = Math.min(registrados + 1, cantidad);
        if (registrados == cantidad && ahora - horas[0] < ventanaMs) {
            registrados = 0;                                   // se empieza a contar de nuevo
            return true;
        }
        return false;
    }

    public int getCantidad() { return cantidad; }
    public long getVentanaMs() { return ventanaMs; }
}
