package asistente;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/**
 * Controla la reproducción de OTRAS aplicaciones de Windows (YouTube en el navegador, Spotify, etc.):
 * reproducir, pausar, siguiente y anterior. No tiene nada que ver con la música relajante de TempoZen.
 *
 * Primero usa los "controles de transporte multimedia del sistema" de Windows 10/11 (los mismos del panel
 * de volumen), que distinguen pausar de reproducir y saben qué está sonando. Si no están disponibles,
 * simula las teclas multimedia del teclado.
 */
public class ControlMultimedia {
    public enum Accion { REPRODUCIR, PAUSAR, SIGUIENTE, ANTERIOR }

    public enum Resultado {
        HECHO,             // lo hizo el control de Windows
        HECHO_CON_TECLAS,  // se simuló la tecla multimedia
        YA_ESTABA,         // pausar algo ya pausado, o reproducir algo que ya suena
        NADA_SONANDO,      // no hay ninguna aplicación con reproducción
        NO_DISPONIBLE,     // no es Windows
        ERROR
    }

    // códigos de salida del script de PowerShell
    static final int SALIDA_HECHO = 0, SALIDA_TECLAS = 10, SALIDA_YA_ESTABA = 11, SALIDA_SIN_SESION = 12;

    /** Convierte lo que dijo el modelo o el usuario ("pausa", "siguiente", "play"…) en una acción. */
    public static Accion desdeTexto(String texto) {
        String t = Interprete.normalizar(texto).trim();
        if (t.isEmpty()) return null;
        if (t.contains("siguiente") || t.contains("proxim") || t.contains("next") || t.contains("adelante") || t.contains("salta")) return Accion.SIGUIENTE;
        if (t.contains("anterior") || t.contains("previ") || t.contains("atras") || t.contains("prev")) return Accion.ANTERIOR;
        if (t.contains("paus") || t.contains("deten") || t.contains("para") || t.contains("stop")) return Accion.PAUSAR;
        if (t.contains("reproduc") || t.contains("play") || t.contains("reanud") || t.contains("continu") || t.contains("sigue")) return Accion.REPRODUCIR;
        return null;
    }

    /** Ejecuta la acción. Tarda un poco (abre PowerShell): llamarlo fuera del hilo de la ventana. */
    public Resultado ejecutar(Accion accion) {
        if (accion == null) return Resultado.ERROR;
        if (!esWindows()) return Resultado.NO_DISPONIBLE;
        int salida;
        try {
            salida = ejecutarPowerShell(script(accion));
        } catch (Exception e) {
            return Resultado.ERROR;
        }
        switch (salida) {
            case SALIDA_HECHO:      return Resultado.HECHO;
            case SALIDA_TECLAS:     return Resultado.HECHO_CON_TECLAS;
            case SALIDA_YA_ESTABA:  return Resultado.YA_ESTABA;
            case SALIDA_SIN_SESION: return Resultado.NADA_SONANDO;
            default:                return Resultado.ERROR;
        }
    }

    /** Frase para decir en voz alta. */
    public static String frase(Accion accion, Resultado r) {
        switch (r) {
            case NO_DISPONIBLE: return "Controlar la música de otras aplicaciones solo funciona en Windows.";
            case ERROR:         return "No pude controlar la reproducción.";
            case NADA_SONANDO:  return "No hay nada reproduciéndose en otra aplicación.";
            case YA_ESTABA:     return accion == Accion.PAUSAR ? "Ya estaba en pausa." : "Ya se está reproduciendo.";
            default:
                switch (accion) {
                    case SIGUIENTE: return "Siguiente canción.";
                    case ANTERIOR:  return "Canción anterior.";
                    case PAUSAR:    return "Reproducción en pausa.";
                    default:        return "Reproduciendo.";
                }
        }
    }

    // ------------------------------------------------------------------ Windows

    protected boolean esWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    /** Corre el script en Windows PowerShell (que trae acceso a las APIs de Windows) y devuelve su código de salida. */
    protected int ejecutarPowerShell(String script) throws Exception {
        String codificado = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        ProcessBuilder pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive",
                "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-EncodedCommand", codificado);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        p.getOutputStream().close();
        // se lee la salida para que el proceso no se bloquee si escribe algo
        Thread lector = new Thread(() -> {
            try { while (p.getInputStream().read() >= 0) { /* se descarta */ } } catch (Exception ignorada) { }
        }, "multimedia-salida");
        lector.setDaemon(true);
        lector.start();
        if (!p.waitFor(10, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            return -1;
        }
        return p.exitValue();
    }

    /** Teclas multimedia virtuales de Windows (VK_MEDIA_*). */
    static int teclaVirtual(Accion a) {
        switch (a) {
            case SIGUIENTE: return 0xB0;   // VK_MEDIA_NEXT_TRACK
            case ANTERIOR:  return 0xB1;   // VK_MEDIA_PREV_TRACK
            default:        return 0xB3;   // VK_MEDIA_PLAY_PAUSE (alterna)
        }
    }

    /** Método de la sesión multimedia de Windows que hace cada acción. */
    static String metodoSesion(Accion a) {
        switch (a) {
            case SIGUIENTE:  return "TrySkipNextAsync";
            case ANTERIOR:   return "TrySkipPreviousAsync";
            case PAUSAR:     return "TryPauseAsync";
            default:         return "TryPlayAsync";
        }
    }

    /**
     * Script de PowerShell 5.1 (el que trae Windows):
     *  1) pide a Windows la sesión multimedia actual (Spotify, el navegador con YouTube, etc.);
     *  2) si pausar/reproducir no cambiaría nada, sale con YA_ESTABA;
     *  3) si no hay control de Windows disponible, simula la tecla multimedia.
     */
    static String script(Accion a) {
        String comprobarEstado = "";
        if (a == Accion.PAUSAR)
            comprobarEstado = "  if ($s.GetPlaybackInfo().PlaybackStatus.ToString() -ne 'Playing') { exit " + SALIDA_YA_ESTABA + " }\n";
        else if (a == Accion.REPRODUCIR)
            comprobarEstado = "  if ($s.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing') { exit " + SALIDA_YA_ESTABA + " }\n";
        return "$ErrorActionPreference = 'Stop'\n"
            + "function Pulsar-Tecla([byte]$vk) {\n"
            + "  Add-Type -Namespace TempoZen -Name Teclado -MemberDefinition '[DllImport(\"user32.dll\")] public static extern void keybd_event(byte bVk, byte bScan, uint dwFlags, System.UIntPtr dwExtraInfo);'\n"
            + "  [TempoZen.Teclado]::keybd_event($vk, 0, 1, [System.UIntPtr]::Zero)\n"
            + "  [TempoZen.Teclado]::keybd_event($vk, 0, 3, [System.UIntPtr]::Zero)\n"
            + "  exit " + SALIDA_TECLAS + "\n"
            + "}\n"
            + "$s = $null\n"
            + "try {\n"
            + "  Add-Type -AssemblyName System.Runtime.WindowsRuntime\n"
            + "  $asTask = [System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {\n"
            + "    $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' } | Select-Object -First 1\n"
            + "  function Esperar($op, [Type]$tipo) {\n"
            + "    $t = $asTask.MakeGenericMethod($tipo).Invoke($null, @($op))\n"
            + "    $null = $t.Wait(5000)\n"
            + "    return $t.Result\n"
            + "  }\n"
            + "  $tipoGestor = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]\n"
            + "  $gestor = Esperar ($tipoGestor::RequestAsync()) $tipoGestor\n"
            + "  $s = $gestor.GetCurrentSession()\n"
            + "} catch { Pulsar-Tecla " + teclaVirtual(a) + " }\n"
            + "if ($s -eq $null) { exit " + SALIDA_SIN_SESION + " }\n"
            + "try {\n"
            + comprobarEstado
            + "  $ok = Esperar ($s." + metodoSesion(a) + "()) ([bool])\n"
            + "  if ($ok) { exit " + SALIDA_HECHO + " }\n"
            + "} catch { }\n"
            + "Pulsar-Tecla " + teclaVirtual(a) + "\n";
    }
}
