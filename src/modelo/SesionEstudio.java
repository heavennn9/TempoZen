package modelo;

/** Clase abstracta: define lo común a toda sesión de estudio. */
public abstract class SesionEstudio {
    private String asignatura;
    private int duracionMinutos;
    private int tiempoTranscurrido;   // en segundos
    private int segundosPorMinuto;       // 60 normal, 1 en modo demo
    private boolean enCurso;

    public SesionEstudio(String asignatura, int duracionMinutos, int segundosPorMinuto) {
        this.asignatura = asignatura;
        this.duracionMinutos = duracionMinutos;
        this.segundosPorMinuto = segundosPorMinuto;
        this.tiempoTranscurrido = 0;
        this.enCurso = false;
    }

    public void iniciarSesion() { enCurso = true; }
    public void pausarSesion()  { enCurso = false; }

    /** Se llama una vez por segundo desde el controlador. */
    public void tick() {
        if (enCurso) tiempoTranscurrido++;
    }

    protected void reiniciarTiempo() { tiempoTranscurrido = 0; }

    public abstract double calcularProgreso();   // 0.0 a 1.0
    public abstract boolean faseTerminada();
    public abstract int getSegundosRestantes();
    public abstract String getEtiquetaFase();

    /** Cambia la velocidad (modo demo) sin perder el avance de la sesión. */
    public void setSegundosPorMinuto(int nuevo) {
        if (nuevo <= 0 || nuevo == segundosPorMinuto) return;
        tiempoTranscurrido = (int) Math.round(tiempoTranscurrido * (double) nuevo / segundosPorMinuto);
        segundosPorMinuto = nuevo;
    }

    public String getAsignatura()      { return asignatura; }
    public int getDuracionMinutos()    { return duracionMinutos; }
    public int getTiempoTranscurrido() { return tiempoTranscurrido; }
    public int getSegundosPorMinuto()  { return segundosPorMinuto; }
    public boolean isEnCurso()         { return enCurso; }
}
