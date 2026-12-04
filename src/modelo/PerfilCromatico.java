package modelo;

import java.awt.Color;

/**
 * Tema de colores con estilo Apple (macOS / iOS actuales): vidrio translúcido, grises del sistema
 * y colores de acento del sistema. El paso del tiempo se muestra con un degradado entre colorInicio y colorFin.
 */
public class PerfilCromatico {
    // colores del sistema de Apple
    public static final Color AZUL_CLARO = new Color(0, 122, 255);       // systemBlue (modo claro)
    public static final Color AZUL_OSCURO = new Color(10, 132, 255);     // systemBlue (modo oscuro)
    public static final Color VERDE = new Color(52, 199, 89);            // systemGreen
    public static final Color NARANJA = new Color(255, 159, 10);         // systemOrange
    public static final Color ROJO_CERRAR = new Color(255, 95, 87);      // botón cerrar de las ventanas de macOS
    public static final Color AMARILLO_NOTAS = new Color(255, 204, 0);   // systemYellow (app Notas)
    public static final Color CELESTE = new Color(90, 200, 250);         // systemTeal

    private final String nombre;
    private Color colorInicio;           // color de la barra al empezar un bloque
    private Color colorFin;              // color de la barra al terminarlo
    private boolean esOscuro;
    private boolean esAltoContraste;
    private final Color tinteVentanaA;   // tinte del vidrio (esquina superior izquierda)
    private final Color tinteVentanaB;   // tinte del vidrio (esquina inferior derecha)

    public PerfilCromatico(String nombre, Color colorInicio, Color colorFin, boolean oscuro,
                           Color tinteVentanaA, Color tinteVentanaB) {
        this.nombre = nombre;
        this.colorInicio = colorInicio;
        this.colorFin = colorFin;
        this.esOscuro = oscuro;
        this.tinteVentanaA = tinteVentanaA;
        this.tinteVentanaB = tinteVentanaB;
    }

    /** Color de la barra según el progreso p (0.0 = inicio, 1.0 = fin). */
    public Color obtenerColorActual(double p) {
        return mezclar(colorInicio, colorFin, Math.max(0, Math.min(1, p)));
    }

    /** Variante de alto contraste (no aparece en el menú, se conserva del diseño original). */
    public void activarAltoContraste() {
        esAltoContraste = true;
        esOscuro = true;
        colorInicio = new Color(255, 214, 10);
        colorFin = new Color(255, 214, 10);
    }

    // ------------------------------------------------------------ paleta

    public boolean esOscuro()          { return esOscuro; }
    public boolean isAltoContraste()   { return esAltoContraste; }
    public String getNombre()          { return nombre; }

    /** Vidrio de la ventana (con transparencia). */
    public Color vidrioA()  { return alfa(tinteVentanaA, esOscuro ? 228 : 222); }
    public Color vidrioB()  { return alfa(tinteVentanaB, esOscuro ? 228 : 222); }
    /** Borde fino del vidrio. */
    public Color bordeVentana()   { return esOscuro ? new Color(255, 255, 255, 34) : new Color(255, 255, 255, 210); }
    public Color bordeExterior()  { return esOscuro ? new Color(0, 0, 0, 140) : new Color(0, 0, 0, 22); }

    /** Cápsula de la barra del tiempo. */
    public Color capsula()        { return esOscuro ? new Color(0, 0, 0, 105) : new Color(0, 0, 0, 20); }
    /** Tarjeta del panel de ajustes. */
    public Color tarjeta()        { return esOscuro ? new Color(0, 0, 0, 70) : new Color(0, 0, 0, 13); }
    /** Campos (listas desplegables). */
    public Color campo()          { return esOscuro ? new Color(255, 255, 255, 34) : new Color(255, 255, 255, 235); }
    public Color campoHover()     { return esOscuro ? new Color(255, 255, 255, 48) : new Color(255, 255, 255, 255); }

    public Color texto()          { return esOscuro ? new Color(245, 245, 247) : new Color(29, 29, 31); }
    public Color textoSecundario(){ return esOscuro ? new Color(152, 152, 157) : new Color(110, 110, 115); }
    public Color textoDesactivado(){ return esOscuro ? new Color(99, 99, 102) : new Color(174, 174, 178); }

    public Color acento()         { return esAltoContraste ? new Color(255, 214, 10) : (esOscuro ? AZUL_OSCURO : AZUL_CLARO); }
    public Color textoSobreAcento(){ return esAltoContraste ? Color.BLACK : Color.WHITE; }

    /** Botones redondos (notas, ajustes, minimizar) y botones secundarios. */
    public Color botonRedondo()   { return esOscuro ? new Color(255, 255, 255, 38) : new Color(255, 255, 255, 245); }
    public Color botonSecundario(){ return esOscuro ? new Color(255, 255, 255, 40) : new Color(255, 255, 255, 245); }
    public Color botonDesactivado(){ return esOscuro ? new Color(255, 255, 255, 16) : new Color(255, 255, 255, 120); }
    public Color icono()          { return esOscuro ? new Color(235, 235, 240) : new Color(29, 29, 31); }

    /** Interruptor apagado (gris del sistema) y control deslizante. */
    public Color interruptorApagado() { return esOscuro ? new Color(120, 120, 128, 110) : new Color(120, 120, 128, 70); }
    public Color pistaSlider()        { return esOscuro ? new Color(255, 255, 255, 40) : new Color(0, 0, 0, 30); }

    /** Relleno de la barra del tiempo (lo que queda), con transparencia. */
    public Color obtenerColorBarra(double p) { return alfa(obtenerColorActual(p), esOscuro ? 150 : 135); }

    /** Notas: hoja amarilla en claro, hoja oscura con cabecera amarilla en oscuro. */
    public Color notasCabecera()  { return esOscuro ? new Color(64, 54, 18, 235) : new Color(255, 224, 102, 245); }
    public Color notasTitulo()    { return esOscuro ? new Color(255, 214, 10) : new Color(58, 45, 0); }
    public Color notasPapel()     { return esOscuro ? new Color(30, 30, 30, 235) : new Color(255, 248, 214, 245); }
    public Color notasRenglon()   { return esOscuro ? new Color(255, 255, 255, 22) : new Color(200, 170, 70, 80); }
    public Color notasMargen()    { return esOscuro ? new Color(255, 69, 58, 120) : new Color(255, 90, 80, 120); }
    public Color notasTinta()     { return esOscuro ? new Color(242, 242, 247) : new Color(58, 45, 10); }
    public Color notasPie()       { return esOscuro ? new Color(152, 152, 157) : new Color(110, 95, 50); }

    @Override
    public String toString() { return nombre; }

    /** Temas del menú. El primero (tonos cálidos) es el que se usa por defecto. */
    public static PerfilCromatico[] perfilesPredefinidos() {
        return new PerfilCromatico[] {
            new PerfilCromatico("Tonos cálidos",
                new Color(255, 179, 64), new Color(255, 105, 97), false,
                new Color(255, 246, 238), new Color(242, 242, 248)),
            new PerfilCromatico("Calma",
                new Color(99, 230, 190), new Color(125, 122, 255), false,
                new Color(238, 248, 246), new Color(240, 242, 252)),
            new PerfilCromatico("Modo oscuro",
                new Color(191, 90, 242), new Color(94, 92, 230), true,
                new Color(58, 52, 52), new Color(40, 40, 48))
        };
    }

    // ------------------------------------------------------------ utilidades

    public static Color alfa(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    public static Color mezclar(Color a, Color b, double t) {
        return new Color((int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                         (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                         (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                         (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }
}
