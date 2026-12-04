package asistente;

/** Una acción que el asistente le pide al programa (por ejemplo "volumen" con valor "subir"). */
public class Accion {
    public final String nombre;
    public final String valor;

    public Accion(String nombre, String valor) {
        this.nombre = nombre;
        this.valor = valor == null ? "" : valor;
    }

    @Override
    public String toString() { return nombre + (valor.isEmpty() ? "" : "(" + valor + ")"); }
}
