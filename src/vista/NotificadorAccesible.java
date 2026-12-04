package vista;

/** Interfaz: cualquier forma de avisar al estudiante debe cumplir este contrato. */
public interface NotificadorAccesible {
    void notificarInicio();
    void notificarFin();
    void cambiarAlerta(String tipo);
}
