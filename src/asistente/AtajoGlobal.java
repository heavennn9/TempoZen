package asistente;

import javax.swing.SwingUtilities;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Atajo de teclado GLOBAL (Ctrl + Alt + V), que funciona aunque otra aplicación tenga el foco.
 * Java no puede hacerlo solo: necesita la librería JNativeHook (un .jar). Si el .jar no está,
 * esta clase simplemente no hace nada y el atajo funciona solo con el widget enfocado.
 * Se usa por reflexión para que el proyecto compile igual sin la librería.
 */
public class AtajoGlobal {
    private static final int VC_V = 0x002F;
    private static final int[] CTRL = {0x001D, 0x0E1D};
    private static final int[] ALT = {0x0038, 0x0E38};

    private final Runnable accion;
    private boolean ctrl, alt, vPulsada;

    public AtajoGlobal(Runnable accion) { this.accion = accion; }

    /** @return true si el atajo global quedó instalado. */
    public boolean instalar() {
        for (String base : new String[] {"com.github.kwhat.jnativehook", "org.jnativehook"}) {
            try {
                Class<?> pantalla = Class.forName(base + ".GlobalScreen");
                final Class<?> oyente = Class.forName(base + ".keyboard.NativeKeyListener");
                final Class<?> evento = Class.forName(base + ".keyboard.NativeKeyEvent");
                final Method codigo = evento.getMethod("getKeyCode");
                Logger.getLogger(base).setLevel(Level.OFF);
                Logger.getLogger("").getHandlers();   // el registro de JNativeHook es muy verboso
                pantalla.getMethod("registerNativeHook").invoke(null);
                Object proxy = Proxy.newProxyInstance(oyente.getClassLoader(), new Class<?>[] {oyente},
                    new InvocationHandler() {
                        @Override
                        public Object invoke(Object p, Method m, Object[] args) throws Throwable {
                            String n = m.getName();
                            if (n.equals("hashCode")) return System.identityHashCode(p);
                            if (n.equals("equals")) return p == args[0];
                            if (n.equals("toString")) return "AtajoGlobal";
                            if (args != null && args.length == 1 && evento.isInstance(args[0])) {
                                int c = (Integer) codigo.invoke(args[0]);
                                if (n.equals("nativeKeyPressed")) alPulsar(c);
                                else if (n.equals("nativeKeyReleased")) alSoltar(c);
                            }
                            return null;
                        }
                    });
                pantalla.getMethod("addNativeKeyListener", oyente).invoke(null, proxy);
                return true;
            } catch (Throwable e) {
                // no está la librería (o no se pudo registrar): se prueba con el siguiente nombre
            }
        }
        return false;
    }

    private synchronized void alPulsar(int c) {
        if (esUno(c, CTRL)) ctrl = true;
        else if (esUno(c, ALT)) alt = true;
        else if (c == VC_V && ctrl && alt && !vPulsada) {
            vPulsada = true;
            SwingUtilities.invokeLater(accion);
        }
    }

    private synchronized void alSoltar(int c) {
        if (esUno(c, CTRL)) ctrl = false;
        else if (esUno(c, ALT)) alt = false;
        else if (c == VC_V) vPulsada = false;
    }

    private static boolean esUno(int c, int[] lista) {
        for (int x : lista) if (x == c) return true;
        return false;
    }
}
