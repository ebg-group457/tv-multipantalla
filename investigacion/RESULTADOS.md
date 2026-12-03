# ¿Se puede meter el Onn (su pantalla de inicio o sus apps) DENTRO de un cuadrante?

**Respuesta corta: no, no con una app normal instalada por sideload y sin root.** Se probó en un emulador de Android 12 para TV (imagen AOSP, x86). Lo que se hizo en su lugar: un cuadro «Apps del Onn» que es un lanzador propio (lista las apps reales con sus íconos; al elegir una se abre a pantalla completa y «Atrás» vuelve a Cuadrantes).

Código de las pruebas: `investigacion/lab/` (app `co.ebg.lab`). Los resultados salen en logcat con la etiqueta `LAB`.

## Pruebas y resultados
| # | Qué se intentó | Resultado |
|---|---|---|
| E1 | Funciones del sistema (`hasSystemFeature`) | multi-ventana = sí; actividades en pantallas secundarias = sí; picture-in-picture = **no** en esta imagen de emulador; freeform = no; split-screen = no |
| E2 | `ActivityView`, `TaskView`, `wm.shell.TaskView` (la pieza del sistema que sí permite incrustar una app dentro de una vista) | `ClassNotFoundException` / oculta: no está disponible para apps normales |
| E3 | Crear 4 variantes de `VirtualDisplay` (ids 2–6) y lanzar en ellas con `ActivityOptions.setLaunchDisplayId(N)`: la propia actividad, la propia con `allowEmbedded=true`, el HOME del Onn (`com.google.android.apps.tv.launcherx/.home.HomeActivity`), Ajustes (`com.android.tv.settings`), Play Store y YouTube TV | **Todos** fallan con `SecurityException: Permission Denial` (incluso lanzar la propia app en su propia pantalla virtual) |
| E4 | Censo de actividades con `allowEmbedded` | 0 de 838 actividades; 6 apps de TV con lanzador, ninguna incrustable; el HOME tiene `allowEmbedded=false` |
| E6 | Superposición (`SYSTEM_ALERT_WINDOW`) y captura de pantalla (MediaProjection) | `canDrawOverlays=false` (hay que concederlo a mano y solo dibuja ENCIMA, no coloca una app dentro de un cuadro); MediaProjection existe pero muestra un diálogo de permiso, solo da imagen (sin control) y los videos protegidos salen en negro |
| Control | El mismo lanzamiento en la pantalla 0 (la real) | Funciona: la propia actividad y Ajustes se abren a pantalla completa. Es decir, el problema no es la app sino el destino «pantalla virtual / panel» |

## Por qué no se puede
* Android solo deja que una app ponga OTRA app dentro de una vista si es del sistema (permiso `ACTIVITY_EMBEDDING` / `MANAGE_ACTIVITY_TASKS`, firma de plataforma) o si la app anfitriona hospeda actividades que se declararon `allowEmbedded`; ninguna app del Onn lo declara.
* Las pantallas virtuales solo aceptan lanzar apps propias del lanzador del sistema; para una app normal da `SecurityException`.
* Picture-in-picture solo lo puede pedir la propia app que se reproduce, no la anfitriona; y el Onn ya tiene sus propias reglas (una sola ventana flotante).
* Lo único que lo permitiría es root, firmar con la llave de la plataforma o `adb shell` con permisos de sistema: queda fuera, por la regla de no tocar el sistema.

## Lo implementado (versión honesta más cercana)
* Cuadro «Apps del Onn» (siempre hay al menos uno a la vista; se garantiza al cambiar cuadros y contenido).
* Lista real con `PackageManager` (apps de TV primero, luego las demás) con su banner o ícono; primera ficha «Inicio del Onn» (abre el HOME real).
* Elegir una app: se abre a pantalla completa; **Atrás** vuelve a Cuadrantes (la pantalla de Cuadrantes queda como estaba).
* Favoritas: ficha «Fijar favoritas ★» → marca con OK las apps que se quieren arriba (se guardan).
* Limitación: mientras una app del Onn está abierta ocupa toda la pantalla; los otros cuadros no se ven (los videos de YouTube se detienen o siguen según el sistema).
