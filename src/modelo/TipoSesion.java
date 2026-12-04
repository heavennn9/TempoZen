package modelo;

/** Tipos de sesión universitaria que el estudiante puede elegir rápido. */
public enum TipoSesion {
    ESTUDIO_LIBRE("Estudio libre", 25, 5),
    REPASO_PRUEBAS("Repaso para pruebas", 45, 10),
    LABORATORIO("Trabajo en laboratorio", 50, 10);

    private final String nombre;
    private final int minutosEnfoque;
    private final int minutosDescanso;

    TipoSesion(String nombre, int minutosEnfoque, int minutosDescanso) {
        this.nombre = nombre;
        this.minutosEnfoque = minutosEnfoque;
        this.minutosDescanso = minutosDescanso;
    }

    public int getMinutosEnfoque() { return minutosEnfoque; }
    public int getMinutosDescanso() { return minutosDescanso; }

    @Override
    public String toString() {
        return nombre + " (" + minutosEnfoque + "/" + minutosDescanso + " min)";
    }
}
