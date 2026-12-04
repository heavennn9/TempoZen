package asistente;

/** Todo lo que el asistente puede hacer en el programa. Lo implementa el controlador. */
public interface AccionesPrograma {
    void iniciar();
    void pausar();
    void reiniciar();
    void setTiempoNumerico(boolean activar);
    void setMusica(boolean activar);
    void setVolumen(int porcentaje);
    void cambiarVolumen(int diferencia);
    boolean setTema(String texto);
    boolean setTipoSesion(String texto);
    void anotar(String texto);
    /** Devuelve la nota de la sesión anterior (con su fecha) o null si no hay. */
    String leerNotaAnterior();
    /** Resumen del estado actual, para dárselo al modelo como contexto. */
    String describirEstado();
}
