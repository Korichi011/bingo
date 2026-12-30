# Bingo con amigos (Fabric, Minecraft Java 26.2)

**Estado:** el código no se ha compilado ni probado. Si la compilación falla, copia el error y pásalo para corregirlo.

## Compilar el .jar
Opción A, sin instalar nada: crea un repositorio en GitHub, sube el contenido de esta carpeta
(incluida `.github`, que puede estar oculta), abre la pestaña Actions y descarga el artefacto `bingo-mod`.

Opción B, en tu PC: instala JDK 25 y Gradle 9.5.1 y ejecuta `gradle build` en esta carpeta.
El mod queda en `build/libs/`.

## Instalar
Solo el anfitrión: Fabric Loader para 26.2, y en `mods/` Fabric API, Essential y `bingo-1.0.0.jar`.
Tus amigos solo necesitan Essential para unirse (no hace falta que tengan el bingo).
Abre tu mundo, hostéalo con Essential e invítalos.

## Jugar
| Comando | Qué hace | Quién |
|---|---|---|
| `/bingo` | Ver la cartilla | Todos |
| `/bingo equipo rojo/azul/verde/amarillo` | Elegir equipo antes de empezar | Todos |
| `/bingo menu` | Ajustes y botón de empezar | Anfitrión |
| `/bingo iniciar` / `parar` | Empezar o detener | Anfitrión |
| `/bingo tiempo <min>` | Tiempo exacto (0 = sin límite) | Anfitrión |
| `/bingo recargar` | Releer `config/bingo.json` | Anfitrión |

## Opciones
- Modos: ITEMS, LOGROS, MOBS, MIXTO. Dificultad: FACIL, NORMAL, DIFICIL.
- Cartilla de 3x3 a 6x6.
- Victoria: LINEA (una o varias), CARTILLA (completa) o PUNTOS (más casillas al acabar el tiempo).
  Si se acaba el tiempo en cualquiera de ellas, gana quien tenga más casillas (desempate por líneas).
- Individual, cooperativo o 2-4 equipos. Lockout.
- Limpiar inventario, reiniciar logros, keep inventory, visión nocturna, dispersión.
- `excluidos` en `bingo.json` quita retos concretos.

## A tener en cuenta
- Los mobs cuentan si das el golpe final (cuerpo a cuerpo o proyectil). Caídas, lava o mascotas no cuentan.
- La partida no se guarda al cerrar el mundo.
- "Limpiar inventario" y "Reiniciar logros" borran cosas de forma permanente. Vienen desactivadas.
- Keep inventory cambia la regla del mundo y se queda así después de la partida.
