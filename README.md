# Cuadrantes · cuatro pantallas en una (Android TV / Google TV)

App para el televisor (probada para un Walmart **Onn** con Google TV) que divide la pantalla en cuatro cuadrantes, como un plano cartesiano (II · I / III · IV), y muestra algo distinto en cada uno al mismo tiempo: noticieros en vivo de YouTube, YouTube móvil, Mercar, Google Noticias, el clima de Bogotá, un reloj grande o cualquier página web.

![Cuatro cuadrantes](capturas/01_cuatro_cuadrantes.png)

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

## Control remoto
| Tecla | Qué hace |
|---|---|
| Flechas | Elegir cuadro (borde amarillo). En pantalla completa pasan al siguiente cuadro. |
| OK | Usar el cuadro: borde verde y una flecha que se mueve con las flechas; OK toca. Al llegar al borde, la página se desplaza. |
| Mantener OK (o Menú) | Menú del cuadro: accesos rápidos, buscar en YouTube, pegar enlace o dirección, vista 1 / 2 / 4, sonido, recargar, letra más grande, abrir en YouTube móvil. |
| Atrás | Salir del cuadro → volver a los cuatro → salir de la app (dos veces). |
| Play/Pausa | Pausa o reanuda el video del cuadro elegido. |

## Sonido
Solo suena un cuadro: por defecto, el que está elegido; los demás quedan en silencio (se vuelven a silenciar cada segundo). Desde el menú se puede dejar el sonido fijo en un cuadro.

## Compilar
Sin Gradle: `./build.sh` (aapt2 + javac + d8 + apksigner; requiere JDK 17+ y Android SDK build-tools 35 + platform 34). La firma vive fuera del repositorio (`firma/`); las actualizaciones deben firmarse con la misma llave.
