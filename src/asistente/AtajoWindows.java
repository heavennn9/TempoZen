package asistente;

import javax.swing.SwingUtilities;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Atajo GLOBAL Ctrl + Alt + V en Windows, sin librerías externas.
 *
 * Java no puede escuchar el teclado cuando su ventana no tiene el foco. Por eso esta clase abre
 * un pequeño proceso de PowerShell (oculto) que registra el atajo en Windows con RegisterHotKey,
 * la misma función que usan las aplicaciones normales. Cada vez que se presiona el atajo, ese
 * proceso escribe una línea "V" y Java la lee. Funciona con el widget en segundo plano,
 * minimizado o con los menús cerrados.
 *
 * El proceso se cierra solo cuando TempoZen se cierra (revisa cada segundo si sigue abierto).
 */
public class AtajoWindows {

    /** Cómo quedó el atajo. */
    public enum Estado { ACTIVO, OCUPADO, NO_DISPONIBLE }

    private final Runnable accion;
    private Process proceso;

    public AtajoWindows(Runnable accion) { this.accion = accion; }

    public static boolean esWindows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    /**
     * Instala el atajo. Espera como máximo unos segundos a que Windows confirme.
     * @return ACTIVO, OCUPADO (otra aplicación ya usa Ctrl+Alt+V) o NO_DISPONIBLE.
     */
    public Estado instalar() {
        if (!esWindows()) return Estado.NO_DISPONIBLE;
        try {
            String codificado = Base64.getEncoder().encodeToString(script(pidPropio()).getBytes(StandardCharsets.UTF_16LE));
            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden", "-EncodedCommand", codificado);
            pb.redirectErrorStream(true);
            proceso = pb.start();
            proceso.getOutputStream().close();
            Runtime.getRuntime().addShutdownHook(new Thread(this::detener));

            BufferedReader lector = new BufferedReader(new InputStreamReader(proceso.getInputStream(), StandardCharsets.UTF_8));
            final Estado[] resultado = {null};
            final Object aviso = new Object();
            Thread hilo = new Thread(() -> {
                try {
                    String linea;
                    while ((linea = lector.readLine()) != null) {
                        linea = linea.trim();
                        if (linea.equals("V")) SwingUtilities.invokeLater(accion);
                        else if (linea.equals("LISTO") || linea.equals("OCUPADO")) {
                            synchronized (aviso) {
                                resultado[0] = linea.equals("LISTO") ? Estado.ACTIVO : Estado.OCUPADO;
                                aviso.notifyAll();
                            }
                        }
                    }
                } catch (Exception ignorada) {
                    // el proceso terminó
                }
                synchronized (aviso) {
                    if (resultado[0] == null) resultado[0] = Estado.NO_DISPONIBLE;
                    aviso.notifyAll();
                }
            }, "atajo-global");
            hilo.setDaemon(true);
            hilo.start();

            synchronized (aviso) {
                long limite = System.currentTimeMillis() + 15000;   // la primera vez Windows compila el ayudante
                while (resultado[0] == null && System.currentTimeMillis() < limite)
                    aviso.wait(Math.max(1, limite - System.currentTimeMillis()));
            }
            if (resultado[0] != Estado.ACTIVO) detener();
            return resultado[0] == null ? Estado.NO_DISPONIBLE : resultado[0];
        } catch (Exception e) {
            detener();
            return Estado.NO_DISPONIBLE;
        }
    }

    public void detener() {
        if (proceso != null) {
            proceso.destroy();
            proceso = null;
        }
    }

    private static long pidPropio() {
        String nombre = ManagementFactory.getRuntimeMXBean().getName();   // "1234@equipo"
        try {
            return Long.parseLong(nombre.substring(0, nombre.indexOf('@')));
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** Script de PowerShell 5.1 con una pequeña clase en C# que llama a RegisterHotKey. */
    static String script(long pidJava) {
        return "$ErrorActionPreference = 'Stop'\n"
            + "$src = @'\n"
            + "using System;\n"
            + "using System.Diagnostics;\n"
            + "using System.Runtime.InteropServices;\n"
            + "using System.Threading;\n"
            + "public static class AtajoTempoZen {\n"
            + "    [StructLayout(LayoutKind.Sequential)]\n"
            + "    public struct MSG { public IntPtr hwnd; public uint message; public IntPtr wParam; public IntPtr lParam; public uint time; public int x; public int y; }\n"
            + "    [DllImport(\"user32.dll\")] static extern bool RegisterHotKey(IntPtr hWnd, int id, uint mods, uint vk);\n"
            + "    [DllImport(\"user32.dll\")] static extern bool UnregisterHotKey(IntPtr hWnd, int id);\n"
            + "    [DllImport(\"user32.dll\")] static extern int GetMessage(out MSG msg, IntPtr hWnd, uint min, uint max);\n"
            + "    public static void Run(int pid) {\n"
            + "        // si TempoZen se cierra, este proceso también\n"
            + "        Thread vigia = new Thread(delegate() {\n"
            + "            while (true) {\n"
            + "                Thread.Sleep(1000);\n"
            + "                if (pid <= 0) continue;\n"
            + "                try { if (Process.GetProcessById(pid).HasExited) Environment.Exit(0); }\n"
            + "                catch (ArgumentException) { Environment.Exit(0); }\n"
            + "            }\n"
            + "        });\n"
            + "        vigia.IsBackground = true;\n"
            + "        vigia.Start();\n"
            + "        // MOD_ALT 0x1 | MOD_CONTROL 0x2 | MOD_NOREPEAT 0x4000, tecla V = 0x56\n"
            + "        if (!RegisterHotKey(IntPtr.Zero, 1, 0x1 | 0x2 | 0x4000, 0x56)) {\n"
            + "            Console.WriteLine(\"OCUPADO\");\n"
            + "            Console.Out.Flush();\n"
            + "            return;\n"
            + "        }\n"
            + "        Console.WriteLine(\"LISTO\");\n"
            + "        Console.Out.Flush();\n"
            + "        MSG m;\n"
            + "        while (GetMessage(out m, IntPtr.Zero, 0, 0) > 0) {\n"
            + "            if (m.message == 0x0312) { Console.WriteLine(\"V\"); Console.Out.Flush(); }   // WM_HOTKEY\n"
            + "        }\n"
            + "        UnregisterHotKey(IntPtr.Zero, 1);\n"
            + "    }\n"
            + "}\n"
            + "'@\n"
            + "Add-Type -TypeDefinition $src\n"
            + "[AtajoTempoZen]::Run(" + pidJava + ")\n";
    }
}
