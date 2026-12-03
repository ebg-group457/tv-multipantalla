# Cuadrantes · 2, 3 o 4 pantallas en una (Android TV / Google TV)

App para el televisor (probada para un Walmart **Onn** con Google TV) que divide la pantalla en 2, 3 o 4 cuadros (con 4: plano cartesiano II · I / III · IV) y muestra algo distinto en cada uno al mismo tiempo: **las apps del Onn**, noticieros en vivo de YouTube, YouTube móvil, Mercar, Google Noticias, el clima de Bogotá, un reloj grande o cualquier página web.

![Cuatro cuadrantes](capturas/v2/02_cuatro_cuadros.png)

## Descargar
* Directo (para la app Downloader): `https://ebg-group457.github.io/tv-multipantalla/c.apk`
* Última versión en Releases: `https://github.com/ebg-group457/tv-multipantalla/releases/latest/download/Cuadrantes.apk`

## Instalar en el Onn
1. **Ajustes → Sistema → Acerca de** → baja hasta **Compilación del SO de Android TV** y pulsa OK **7 veces** (sale «Ya eres desarrollador»).
2. Instala **Downloader** (de AFTVnews) desde la Play Store del televisor.
3. **Ajustes → Apps → Seguridad y restricciones → Fuentes desconocidas** → activa **Downloader**.
4. Abre Downloader, en el cuadro de dirección escribe `ebg-group457.github.io/tv-multipantalla/c.apk` y pulsa **Ir**.
5. Cuando termine la descarga, pulsa **Instalar** y luego **Abrir**. Downloader ofrece borrar el archivo descargado: puedes borrarlo.
6. La app aparece en **Tus apps** con el nombre **Cuadrantes**. Para dejarla en la fila de favoritos: mantén OK sobre ella → Mover.

**Actualizar desde la 1.0**: repite el paso 4 (Downloader con la misma dirección) y pulsa Instalar encima de la app existente. No la desinstales: se conservan los ajustes.

## Novedades de la versión 2.0
* **Pantalla de inicio**: al abrir eliges 2 (lado a lado), 3 (uno grande y dos pequeños) o 4 (plano cartesiano). Se recuerda y se cambia después en el menú → «Cuadros en pantalla». Con una elección guardada, entra sola tras 8 s (cualquier flecha cancela).
* **Control sin mantener OK**: **OK corto** abre el menú del cuadro (o «Usar»), también la tecla **Menú**/Info/Guía/Ajustes, o **flecha ▲** en el borde superior. Cada cuadro muestra una etiqueta fija «OK: cambiar».
* **Siempre un cuadro con las apps del Onn**: lista real con íconos, «Inicio del Onn» y apps favoritas ★. Al elegir una app se abre a pantalla completa y **Atrás** vuelve a Cuadrantes. (Ver `investigacion/RESULTADOS.md` para saber por qué no se puede incrustar la app real dentro del cuadro.)
* Actualiza sobre la versión anterior (misma firma): no hay que desinstalar.

## Control remoto
| Tecla | Qué hace |
|---|---|
| Flechas | Elegir cuadro (borde amarillo). ▲ en el borde de arriba abre el menú. |
| OK (un toque) | Abre el menú del cuadro. Allí «Usar este cuadro» activa el borde verde y una flecha que se mueve; OK toca (en el cuadro Onn: abre la app elegida). |
| Menú / Info / Guía / Ajustes | Abre el menú del cuadro. |
| Atrás | Salir del cuadro → volver a ver todos → salir de la app. |
| Play/Pausa | Pausa o reanuda el video del cuadro elegido. |

## Sonido
Solo suena un cuadro: por defecto, el que está elegido; los demás quedan en silencio (se vuelven a silenciar cada segundo). Desde el menú se puede dejar el sonido fijo en un cuadro.

## Compilar
Sin Gradle: `./build.sh` (aapt2 + javac + d8 + apksigner; requiere JDK 17+ y Android SDK build-tools 35 + platform 34). La firma vive fuera del repositorio (`firma/`); las actualizaciones deben firmarse con la misma llave.
