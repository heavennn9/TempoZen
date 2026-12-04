# TempoZen

Widget de temporizador de estudio (pomodoro) en **Java Swing**, hecho con arquitectura **MVC** para el Proyecto de Programación Orientada a Objetos 2026 (Universidad Central, Línea C: Universidad para todos).

**Integrantes:** Vicente Millaqueo, David Fuentes

![Logo](logo_tempozen.png)

## Qué hace
- Widget pequeño, transparente y sin bordes, que flota sobre las demás ventanas.
- El tiempo se muestra como una cápsula de color que se vacía de a poco (el tiempo numérico es opcional).
- Ciclos de enfoque y descanso: estudio libre (25/5), repaso para pruebas (45/10) y laboratorio (50/10).
- Tres temas: tonos cálidos, calma y modo oscuro.
- Notas por sesión, guardadas con fecha y hora, con historial.
- Música relajante con volumen ajustable (en 0 no suena).
- Asistente de voz local opcional (LFM3-Audio con llama.cpp) con `Ctrl + Alt + V`.

## Capturas
| Compacto | Configuración | Notas |
|---|---|---|
| ![](capturas_ejemplo/1_compacto.png) | ![](capturas_ejemplo/2_configuracion.png) | ![](capturas_ejemplo/4_notas_con_texto.png) |

## Descarga rápida
**[TempoZen_NetBeans.zip](TempoZen_NetBeans.zip)** contiene el proyecto completo listo para NetBeans: descárgalo, descomprímelo y ábrelo con *File → Open Project*.

## Cómo ejecutarlo
1. Abrir NetBeans → **File → Open Project** → seleccionar esta carpeta.
2. Ejecutar con **Run** (F6). Requiere Java 8 o superior; no usa librerías externas.

Las notas y preferencias se guardan en la carpeta `datos/` (no se sube al repositorio).
Las instrucciones completas, incluido el asistente de voz, están en [LEEME.txt](LEEME.txt).

## Estructura
```
src/
├── Main.java
├── modelo/        SesionEstudio, SesionPomodoroUCEN, TipoSesion, PerfilCromatico, GestorHistorialUCEN
├── vista/         VentanaPrincipal, VistaPrincipal, PanelProgreso, PanelNotas, componentes estilo Apple…
├── controlador/   ControladorTemporizador, DetectorPulsos
└── asistente/     AgenteAsistente, ClienteLlama, Interprete, Voz, Grabadora, ControlMultimedia…
```

## Uso de IA
El desarrollo contó con apoyo de Claude (Anthropic). El asistente de voz del programa usa el modelo LFM3-Audio (Liquid AI), que corre localmente con llama.cpp.
