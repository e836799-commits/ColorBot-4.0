# ColorBot

Bot de accesibilidad para Android que juega al juego de igualar colores.

## Compilar
1. Sube esta carpeta a un repositorio de GitHub.
2. Ve a la pestaña **Actions**, ejecuta "Build APK" (o espera al push).
3. Descarga el artefacto **ColorBot-apk** y pásalo al móvil.

## Instalar (Android 11 o superior)
1. Instala el APK (permite orígenes desconocidos).
2. Ajustes → Aplicaciones → ColorBot → menú ⋮ → **Permitir ajustes restringidos**.
3. Ajustes → Accesibilidad → ColorBot → activar.
4. Abre ColorBot, pulsa **Iniciar bot** y vuelve al juego. Dura 60 s.

## Calibrar (imprescindible)
En `BotService.kt`, bloque `companion object`, ajusta las constantes:
- `LEFT_X/LEFT_Y`: centro del color de tu lado (izquierda).
- `RIGHT_X/RIGHT_Y`: centro del color objetivo (derecha).
- `HUE_Y`, `HUE_X0`, `HUE_X1`: barra superior (tono), y su inicio/fin horizontal.
- `LIGHT_Y`, `LIGHT_X0`, `LIGHT_X1`: barra inferior (brillo).

Son fracciones de la pantalla (0 a 1). Mídelas con una captura en tu móvil.
Si el bot no reacciona, revisa el log con `adb logcat -s ColorBot`.
