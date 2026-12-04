package controlador;

import asistente.*;
import modelo.*;
import vista.*;

import javax.swing.*;
import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.Callable;

/**
 * Conecta la vista (Swing) con el modelo (sesiones, perfiles, archivos) y con el asistente de voz.
 * Implementa AccionesPrograma: es lo que el asistente puede hacer en la aplicación.
 */
public class ControladorTemporizador implements AccionesPrograma {
    static final int PULSOS_SEGUIDOS = 3;               // 3 pulsos seguidos...
    static final long VENTANA_PULSOS_MS = 600;          // ...en menos de 0,6 s (del primero al último)
    private static final int VOLUMEN_POR_DEFECTO = 50;
    private static final int INACTIVIDAD_MS = 30000;    // 30 s sin actividad: se pliegan los menús

    private final VistaPrincipal vista;
    private final GestorHistorialUCEN gestor;
    private final NotificadorVisualSuave notificador;
    private final MusicaRelajante musica = new MusicaRelajante();
    private final AgenteAsistente agente;
    private final Timer reloj = new Timer(1000, e -> tick());
    private final Timer relojInactividad = new Timer(INACTIVIDAD_MS, e -> plegarPorInactividad());
    private SesionPomodoroUCEN sesion;
    private boolean modoDemo = false;
    private final DetectorPulsos pulsosAjustes = new DetectorPulsos(PULSOS_SEGUIDOS, VENTANA_PULSOS_MS);  // = modo demo
    private final DetectorPulsos pulsosNotas = new DetectorPulsos(PULSOS_SEGUIDOS, VENTANA_PULSOS_MS);    // = historial
    private int ultimoVolumenAudible = VOLUMEN_POR_DEFECTO;   // para volver a activar la música por voz
    private DialogoHistorialNotas dialogoHistorial;

    public ControladorTemporizador(VistaPrincipal vista, GestorHistorialUCEN gestor) {
        this.vista = vista;
        this.gestor = gestor;
        this.notificador = new NotificadorVisualSuave(vista.getPanelProgreso());
        cargarPreferencias();

        Properties prefs = gestor.cargarPreferencias();
        String url = prefs.getProperty("asistenteUrl", "http://127.0.0.1:8080");
        String clave = prefs.getProperty("asistenteApiKey", "");     // opcional: solo si el servidor usa --api-key
        ClienteLlama cliente = new ClienteLlama(url, "lfm3-audio", clave);
        // el asistente habla con la voz del propio modelo (POST /tts): "female" o "male", idioma "es"
        Voz voz = new Voz(cliente, prefs.getProperty("asistenteVoz", "female"), prefs.getProperty("asistenteIdioma", "es"));
        this.agente = new AgenteAsistente(cliente, new Grabadora(), voz, this, this::mostrarEstadoAsistente);

        conectarEventos();
        aplicarPerfil();
        notificador.cambiarAlerta((String) vista.getCmbAlerta().getSelectedItem());
        vista.abrirConfigSinAnimar();     // al abrir la aplicación se ve el menú de configuración

        // los menús se pliegan solos tras 30 s sin actividad (y las notas se guardan al plegarse)
        relojInactividad.setRepeats(false);
        try {
            Toolkit.getDefaultToolkit().addAWTEventListener(ev -> relojInactividad.restart(),
                AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
        } catch (RuntimeException ignorada) { }
        relojInactividad.start();
        vista.setAlOcultarTarjeta(nombre -> { if (VistaPrincipal.NOTAS.equals(nombre)) guardarNotas(); });

        // lo que haya en las notas se guarda al cerrar la aplicación (incluso si se cierra a la fuerza)
        Runtime.getRuntime().addShutdownHook(new Thread(this::guardarNotas));

        instalarAtajo();
    }

    // ------------------------------------------------------------ eventos

    private void conectarEventos() {
        vista.getBtnIniciar().addActionListener(e -> iniciar());
        vista.getBtnPausar().addActionListener(e -> pausar());
        vista.getBtnReiniciar().addActionListener(e -> reiniciar());
        vista.getBtnConfig().addActionListener(e -> pulsoMenu(System.currentTimeMillis()));
        vista.getBtnNotas().addActionListener(e -> pulsoNotas(System.currentTimeMillis()));
        vista.getCmbPerfil().addActionListener(e -> { aplicarPerfil(); guardarPreferencias(); });
        vista.getCmbAlerta().addActionListener(e -> {
            notificador.cambiarAlerta((String) vista.getCmbAlerta().getSelectedItem());
            guardarPreferencias();
        });
        vista.getChkMostrarTiempo().addActionListener(e -> {
            vista.getPanelProgreso().setMostrarTiempo(vista.getChkMostrarTiempo().isSelected());
            guardarPreferencias();
        });
        // volumen en 0 = sin música relajante
        vista.getSldVolumen().addChangeListener(e -> {
            int v = vista.getSldVolumen().getValue();
            if (v > 0) ultimoVolumenAudible = v;
            musica.setVolumen(v / 100f);
            actualizarMusica();
            if (!vista.getSldVolumen().getValueIsAdjusting()) guardarPreferencias();
        });
    }

    /**
     * Botón de ajustes: un pulso abre o cierra el menú. Tres pulsos en menos de 0,6 s activan o desactivan
     * el modo demo; el tercer pulso no abre ni cierra el menú, así queda como estaba antes de empezar.
     */
    void pulsoMenu(long ahora) {
        if (pulsosAjustes.registrar(ahora)) {
            alternarModoDemo();
            return;
        }
        vista.alternarConfig();
    }

    /** Botón de notas: un pulso abre o cierra las notas. Tres pulsos en menos de 0,6 s abren el historial de notas. */
    void pulsoNotas(long ahora) {
        if (pulsosNotas.registrar(ahora)) {
            mostrarHistorialNotas();
            return;
        }
        vista.alternarNotas();
    }

    boolean isHistorialVisible() { return dialogoHistorial != null && dialogoHistorial.isVisible(); }
    int getVecesHistorial() { return vecesHistorial; }
    private int vecesHistorial = 0;

    private void alternarModoDemo() {
        modoDemo = !modoDemo;
        if (sesion != null) sesion.setSegundosPorMinuto(modoDemo ? 1 : 60);
        vista.getPanelProgreso().mostrarAviso(modoDemo ? "Modo demo activado (1 min = 1 seg)" : "Modo demo desactivado", 2500);
    }

    boolean isModoDemo() { return modoDemo; }

    private void mostrarHistorialNotas() {
        guardarNotas();     // para que el historial incluya lo último que se escribió (de sesiones anteriores)
        try {
            Window ventana = SwingUtilities.getWindowAncestor(vista);
            vecesHistorial++;
            PerfilCromatico tema = (PerfilCromatico) vista.getCmbPerfil().getSelectedItem();
            if (dialogoHistorial == null) dialogoHistorial = new DialogoHistorialNotas(ventana, tema);
            dialogoHistorial.mostrar(gestor.getNotasAnteriores(), ventana, tema);
        } catch (java.awt.HeadlessException e) {
            // sin pantalla (solo en pruebas)
        }
    }

    private void plegarPorInactividad() {
        if (vista.isAlgunMenuAbierto()) vista.cerrarMenus();    // al plegarse las notas se guardan solas
    }

    public void guardarNotas() {
        gestor.guardarNotaSesion(vista.getPanelNotas().getTexto());
    }

    // --------------------------------------------------------- temporizador

    @Override
    public void iniciar() {
        ejecutar(() -> {
            if (sesion == null) {
                TipoSesion tipo = (TipoSesion) vista.getCmbTipo().getSelectedItem();
                sesion = new SesionPomodoroUCEN("Estudio", tipo.getMinutosEnfoque(), tipo.getMinutosDescanso(),
                                                modoDemo ? 1 : 60);
            }
            if (sesion.isEnCurso()) return;
            sesion.iniciarSesion();
            reloj.start();
            vista.setEstadoEnCurso(true);
            vista.getPanelProgreso().setEnPausa(false);
            vista.getPanelProgreso().setMensaje("Vas a tu ritmo. Respira.");
            actualizarMusica();
            notificador.notificarInicio();
            actualizarVista();
            vista.cerrarMenus();     // al iniciar queda solo la barra
        });
    }

    @Override
    public void pausar() {
        ejecutar(() -> {
            if (sesion == null || !sesion.isEnCurso()) return;
            sesion.pausarSesion();
            reloj.stop();
            musica.detener();
            vista.setEstadoEnCurso(false);
            vista.getPanelProgreso().setEnPausa(true);
            vista.getPanelProgreso().setMensaje("En pausa. Retoma cuando quieras.");
        });
    }

    @Override
    public void reiniciar() {
        ejecutar(() -> {
            reloj.stop();
            musica.detener();
            sesion = null;
            vista.setEstadoEnCurso(false);
            vista.getPanelProgreso().setEnPausa(false);
            vista.getPanelProgreso().setProgresoInmediato(0);
            vista.getPanelProgreso().setTextos("Listo", "00:00");
            vista.getPanelProgreso().setMensaje("Presiona Iniciar cuando quieras. Sin apuro.");
            vista.setCiclo("Ciclo: -");
            vista.abrirConfig();
        });
    }

    private void tick() {
        sesion.tick();
        if (sesion.faseTerminada()) {
            notificador.notificarFin();
            sesion.avanzarCiclo();
            vista.getPanelProgreso().setMensaje(sesion.esTiempoDescanso()
                ? "Buen trabajo. Es hora de descansar." : "Nuevo bloque de enfoque.");
        }
        actualizarVista();
    }

    private void actualizarVista() {
        int rest = sesion.getSegundosRestantes();
        String tiempo = String.format("%02d:%02d", rest / 60, rest % 60);
        vista.getPanelProgreso().setTextos(sesion.getEtiquetaFase(), tiempo);
        vista.getPanelProgreso().setProgreso(sesion.calcularProgreso());
        vista.setCiclo("Ciclo: " + sesion.getNumCicloActual());
    }

    // ------------------------------------------------- ajustes y preferencias

    private void aplicarPerfil() {
        PerfilCromatico perfil = (PerfilCromatico) vista.getCmbPerfil().getSelectedItem();
        vista.getPanelProgreso().setPerfil(perfil);
        vista.aplicarTema(perfil);
    }

    /** La música suena solo mientras la sesión está en curso y el volumen es mayor que 0. */
    private void actualizarMusica() {
        if (musicaDeseada()) musica.iniciar(); else musica.detener();
    }

    /** ¿Debería sonar la música ahora? Volumen mayor que 0 y una sesión en curso. */
    boolean musicaDeseada() {
        return vista.getSldVolumen().getValue() > 0 && sesion != null && sesion.isEnCurso();
    }

    boolean isMusicaSonando() { return musica.isSonando(); }

    private void guardarPreferencias() {
        gestor.guardarPreferencias(
            vista.getCmbPerfil().getSelectedItem().toString(),
            (String) vista.getCmbAlerta().getSelectedItem(),
            vista.getChkMostrarTiempo().isSelected(),
            vista.getSldVolumen().getValue());
    }

    private void cargarPreferencias() {
        Properties p = gestor.cargarPreferencias();
        String perfil = p.getProperty("perfil");
        if (perfil != null) {
            for (int i = 0; i < vista.getCmbPerfil().getItemCount(); i++)
                if (vista.getCmbPerfil().getItemAt(i).toString().equals(perfil))
                    vista.getCmbPerfil().setSelectedIndex(i);
        }
        String alerta = p.getProperty("alerta");
        if (alerta != null) vista.getCmbAlerta().setSelectedItem(alerta);
        boolean mostrar = Boolean.parseBoolean(p.getProperty("mostrarTiempo", "false"));
        vista.getChkMostrarTiempo().setSelectedSinAnimar(mostrar);
        vista.getPanelProgreso().setMostrarTiempo(mostrar);
        int vol = VOLUMEN_POR_DEFECTO;
        try { vol = Math.max(0, Math.min(100, Integer.parseInt(p.getProperty("volumen", "" + VOLUMEN_POR_DEFECTO)))); }
        catch (NumberFormatException ex) { /* se deja el volumen por defecto */ }
        if (vol > 0) ultimoVolumenAudible = vol;
        // versiones anteriores tenían una casilla de música: si estaba desactivada, ahora es volumen 0
        if ("false".equals(p.getProperty("musica"))) vol = 0;
        vista.getSldVolumen().setValue(vol);
        musica.setVolumen(vista.getSldVolumen().getValue() / 100f);
    }

    // ---------------------------------------------------------- asistente

    private long ultimoAtajo;

    /** Ctrl + Alt + V: evita que una misma pulsación cuente dos veces (dentro del widget y global). */
    private void atajoAsistente() {
        long ahora = System.currentTimeMillis();
        if (ahora - ultimoAtajo < 350) return;
        ultimoAtajo = ahora;
        agente.alternarEscucha();
    }

    private void instalarAtajo() {
        // 1) dentro del widget (cuando tiene el foco)
        KeyStroke ks = KeyStroke.getKeyStroke(KeyEvent.VK_V, InputEvent.CTRL_DOWN_MASK | InputEvent.ALT_DOWN_MASK);
        vista.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(ks, "hablarAsistente");
        vista.getActionMap().put("hablarAsistente", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { atajoAsistente(); }
        });
        // 2) en todo el sistema, aunque el widget esté en segundo plano o minimizado.
        //    Se instala en otro hilo porque Windows tarda un par de segundos la primera vez.
        Thread hilo = new Thread(() -> {
            String ayuda;
            if (new AtajoGlobal(this::atajoAsistente).instalar()) {
                ayuda = "Atajo global activo: funciona aunque estés en otra aplicación";
            } else {
                AtajoWindows.Estado e = new AtajoWindows(this::atajoAsistente).instalar();
                if (e == AtajoWindows.Estado.ACTIVO)
                    ayuda = "Atajo global activo: funciona aunque estés en otra aplicación";
                else if (e == AtajoWindows.Estado.OCUPADO)
                    ayuda = "Otra aplicación ya usa Ctrl + Alt + V: el atajo funciona solo con el widget enfocado";
                else
                    ayuda = "El atajo funciona con el widget enfocado";
            }
            SwingUtilities.invokeLater(() -> vista.setAyudaAtajo(ayuda));
        }, "instalar-atajo");
        hilo.setDaemon(true);
        hilo.start();
    }

    /** Muestra lo que hace el asistente (null = nada). Puede llamarse desde cualquier hilo. */
    private void mostrarEstadoAsistente(String texto) {
        SwingUtilities.invokeLater(() -> {
            vista.setEstadoAsistente(texto);
            if (texto == null) {
                if (vista.getPanelProgreso().getAviso() != null) vista.getPanelProgreso().limpiarAviso();
            } else {
                vista.getPanelProgreso().mostrarAviso(texto, texto.endsWith("…") ? 0 : 3500);
            }
        });
    }

    // ------------------------------------- acciones que puede hacer el asistente

    @Override
    public void setTiempoNumerico(boolean activar) {
        ejecutar(() -> {
            vista.getChkMostrarTiempo().setSelected(activar);
            vista.getPanelProgreso().setMostrarTiempo(activar);
            guardarPreferencias();
        });
    }

    @Override
    public void setMusica(boolean activar) {
        ejecutar(() -> {
            // la música se controla con el volumen: activarla devuelve el último volumen, quitarla lo deja en 0
            vista.getSldVolumen().setValue(activar ? Math.max(1, ultimoVolumenAudible) : 0);
            guardarPreferencias();
            if (activar && (sesion == null || !sesion.isEnCurso()))
                vista.getPanelProgreso().mostrarAviso("La música suena cuando inicies la sesión", 3000);
        });
    }

    @Override
    public void setVolumen(int porcentaje) {
        ejecutar(() -> vista.getSldVolumen().setValue(Math.max(0, Math.min(100, porcentaje))));
    }

    @Override
    public void cambiarVolumen(int diferencia) {
        ejecutar(() -> vista.getSldVolumen().setValue(
            Math.max(0, Math.min(100, vista.getSldVolumen().getValue() + diferencia))));
    }

    @Override
    public boolean setTema(String texto) {
        return consultar(() -> {
            String t = Interprete.normalizar(texto);
            int indice = -1;
            if (t.contains("calid") || t.contains("calor") || t.contains("naranja")) indice = 0;
            else if (t.contains("calma") || t.contains("lavanda") || t.contains("verde") || t.contains("relaj")) indice = 1;
            else if (t.contains("oscur") || t.contains("noche") || t.contains("dark")) indice = 2;
            if (indice < 0 || indice >= vista.getCmbPerfil().getItemCount()) return false;
            vista.getCmbPerfil().setSelectedIndex(indice);
            return true;
        });
    }

    @Override
    public boolean setTipoSesion(String texto) {
        return consultar(() -> {
            String t = Interprete.normalizar(texto);
            TipoSesion tipo;
            if (t.contains("repaso") || t.contains("prueba") || t.contains("examen")) tipo = TipoSesion.REPASO_PRUEBAS;
            else if (t.contains("laborat")) tipo = TipoSesion.LABORATORIO;
            else if (t.contains("libre") || t.contains("estudio")) tipo = TipoSesion.ESTUDIO_LIBRE;
            else return false;
            vista.getCmbTipo().setSelectedItem(tipo);
            if (sesion != null)
                vista.getPanelProgreso().mostrarAviso("Tipo de sesión: " + tipo + " (al reiniciar)", 3000);
            return true;
        });
    }

    @Override
    public void anotar(String texto) {
        ejecutar(() -> {
            vista.getPanelNotas().agregarTexto(texto);
            guardarNotas();
            vista.getPanelProgreso().mostrarAviso("Nota agregada", 2000);
        });
    }

    @Override
    public String leerNotaAnterior() {
        return consultar(() -> {
            GestorHistorialUCEN.Nota n = gestor.getUltimaNotaAnterior();
            return n == null ? null : "del " + n.fechaTexto() + ". " + n.getTexto();
        });
    }

    @Override
    public String describirEstado() {
        return consultar(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("sesión ");
            if (sesion == null) sb.append("sin iniciar");
            else sb.append(sesion.isEnCurso() ? "en curso" : "en pausa").append(" (").append(sesion.getEtiquetaFase()).append(")");
            sb.append("; tema: ").append(vista.getCmbPerfil().getSelectedItem());
            sb.append("; tipo de sesión: ").append(vista.getCmbTipo().getSelectedItem());
            int vol = vista.getSldVolumen().getValue();
            sb.append("; música: ").append(vol == 0 ? "sin música (volumen 0)" : "volumen " + vol);
            sb.append("; tiempo numérico: ").append(vista.getChkMostrarTiempo().isSelected() ? "visible" : "oculto");
            sb.append("; notas de sesiones anteriores: ").append(gestor.getNotasAnteriores().size());
            return sb.toString();
        });
    }

    // ------------------------------------------------------ ayudas internas

    /** Las acciones del asistente llegan desde otro hilo: se ejecutan en el hilo de la ventana. */
    private void ejecutar(Runnable r) {
        if (SwingUtilities.isEventDispatchThread()) { r.run(); return; }
        try { SwingUtilities.invokeAndWait(r); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    private <T> T consultar(Callable<T> c) {
        final Object[] caja = new Object[1];
        ejecutar(() -> {
            try { caja[0] = c.call(); } catch (Exception e) { throw new RuntimeException(e); }
        });
        @SuppressWarnings("unchecked") T resultado = (T) caja[0];
        return resultado;
    }
}
