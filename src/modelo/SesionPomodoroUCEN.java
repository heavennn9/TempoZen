package modelo;

/** Sesión con ciclos de enfoque y descanso (técnica Pomodoro). */
public class SesionPomodoroUCEN extends SesionEstudio {
    private int numCicloActual;
    private int duracionDescanso;   // minutos
    private boolean enDescanso;

    public SesionPomodoroUCEN(String asignatura, int minutosEnfoque,
                              int minutosDescanso, int segundosPorMinuto) {
        super(asignatura, minutosEnfoque, segundosPorMinuto);
        this.duracionDescanso = minutosDescanso;
        this.numCicloActual = 1;
        this.enDescanso = false;
    }

    private int duracionFaseSegundos() {
        int minutos = enDescanso ? duracionDescanso : getDuracionMinutos();
        return minutos * getSegundosPorMinuto();
    }

    /** Pasa de enfoque a descanso, o de descanso al siguiente ciclo. */
    public void avanzarCiclo() {
        if (enDescanso) {
            enDescanso = false;
            numCicloActual++;
        } else {
            enDescanso = true;
        }
        reiniciarTiempo();
    }

    public boolean esTiempoDescanso() { return enDescanso; }
    public int getNumCicloActual()    { return numCicloActual; }

    @Override
    public double calcularProgreso() {
        return Math.min(1.0, (double) getTiempoTranscurrido() / duracionFaseSegundos());
    }

    @Override
    public boolean faseTerminada() {
        return getTiempoTranscurrido() >= duracionFaseSegundos();
    }

    @Override
    public int getSegundosRestantes() {
        return Math.max(0, duracionFaseSegundos() - getTiempoTranscurrido());
    }

    @Override
    public String getEtiquetaFase() {
        return enDescanso ? "Descanso" : "Enfoque";
    }
}
