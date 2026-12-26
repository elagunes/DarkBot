# DarkBot en Linux y macOS

Esta guía describe qué se puede ejecutar de forma nativa, cómo arrancar el bot en Linux y macOS, y cómo correr **DarkBot completo** (`DarkTanos.so` + `libdo_lib.so`) en un Mac con Apple Silicon (M1 y posteriores) mediante Docker `linux/amd64` y noVNC.

Los binarios nativos del juego **no se incluyen** en este repositorio. Hay que copiarlos desde la *full-release* oficial.

## Qué funciona en cada plataforma

| Entorno | API por defecto | Cliente de juego | DarkBackpage | Notas |
| --- | --- | --- | --- | --- |
| Windows x64 | `KEKKA_PLAYER` | Sí, con las DLL de la full-release | `backpage-win-x64.zip` | Comportamiento original |
| Linux x86_64 | `TANOS_API` | Sí, con `DarkTanos.so` y `libdo_lib.so` | `backpage-linux-x64.zip` | Soporte nativo completo |
| Linux arm64 | `TANOS_API` (las `.so` oficiales son x64) | No nativo | Solo si aparece un asset arm64; hoy no hay | Usar Docker `linux/amd64` |
| macOS Intel | `BACKPAGE_ONLY` | No hay `.dylib` publicados | `backpage-mac-x64.zip` (bundle `.app`) | Cliente de hangar / backpage |
| macOS Apple Silicon | `BACKPAGE_ONLY` | No hay nativos arm64 ni x64 para macOS | `backpage-mac-x64.zip` bajo Rosetta 2 | Bot completo: Docker + noVNC |

En macOS **no** se selecciona `KEKKA_PLAYER` (API de Windows). Si faltan nativos de juego, el bot informa de ello y usa `BACKPAGE_ONLY`.

`DarkBackpage` v1.3.4 publica:

- `backpage-linux-x64.zip` → ejecutable `dark_backpage`
- `backpage-mac-x64.zip` → `dark_backpage.app/Contents/MacOS/dark_backpage`
- `backpage-win-x64.zip` → `dark_backpage.exe`

No hay asset arm64. En un Mac M1, DarkBot descarga el zip `mac-x64` y macOS lo ejecuta con Rosetta 2 si está instalado (`softwareupdate --install-rosetta`).

## Requisitos comunes

- Java 64-bit **11, 17 o 21**
- La *full-release* de DarkBot (Discord oficial) descomprimida en una carpeta de trabajo
- Red para descargar `verifier.jar`, `DefaultPlugin.jar` y, en Linux, las `.so` si faltan

No subas al repositorio `.dll`, `.so`, `.ocx`, `.exe` ni `config.json` con credenciales.

## Arranque nativo en Linux x86_64

1. Compila o copia `DarkBot.jar` junto a `darkbot.sh`.
2. Copia `lib/DarkTanos.so` y `lib/libdo_lib.so` de la full-release a `./lib`.
3. Ejecuta:

```bash
chmod +x darkbot.sh
./darkbot.sh
```

El script comprueba Java 11/17/21, usa X11 y, en sesiones Wayland, fuerza `GDK_BACKEND=x11` porque DarkTanos/Electron esperan X11/XWayland.

`TANOS_API` sigue siendo la API por defecto en Linux.

## Arranque nativo en macOS

1. Instala un JDK 11/17/21 (Temurin o el del sistema).
2. En Apple Silicon, instala Rosetta 2 si vas a abrir DarkBackpage.
3. Arranca con doble clic en `DarkBot.command` o desde Terminal:

```bash
chmod +x darkbot.sh DarkBot.command
./darkbot.sh
```

En macOS la API por defecto es `BACKPAGE_ONLY`. Eso permite login y tareas de backpage, **sin** movimiento de nave ni lectura de memoria del cliente Flash/Electron del juego. No existen `DarkTanos.dylib` ni equivalentes en el `libs.json` oficial.

## Bot completo en Mac M1 (Docker linux/amd64 + noVNC)

Las librerías `DarkTanos.so` y `libdo_lib.so` son ELF Linux x86_64. En Apple Silicon se ejecutan dentro de un contenedor `linux/amd64` (Docker Desktop, OrbStack u otro runtime con Rosetta/QEMU). La interfaz se ve en el navegador.

### 1. Preparar la carpeta de trabajo

Desde la raíz del repositorio:

```bash
mkdir -p run/lib run/plugins run/logs
```

Copia desde la **full-release Linux** (o desde la full-release y el gist de librerías) estos archivos, **sin** añadirlos a git:

```text
run/lib/DarkTanos.so
run/lib/libdo_lib.so
run/lib/verifier.jar          # opcional; el bot puede descargarlo
run/plugins/DefaultPlugin.jar # opcional; el bot puede descargarlo
```

Si ya tienes un `config.json` de una instalación anterior, colócalo en `run/config.json`.

### 2. Contraseña VNC

No hay credenciales fijas en el repositorio. Define una contraseña local:

```bash
export VNC_PASSWORD='elige-una-clave'
```

Si `VNC_PASSWORD` está vacía, el contenedor genera una clave de sesión y la escribe en el log.

### 3. Construir y arrancar

```bash
docker compose up --build
```

Compose fuerza `platform: linux/amd64`. En Docker Desktop activa *Use Rosetta for x86_64/amd64 emulation* si está disponible.

### 4. Abrir la interfaz

- noVNC: [http://localhost:6080/vnc.html?resize=scale](http://localhost:6080/vnc.html?resize=scale)
- VNC opcional: `127.0.0.1:5900`

`resize=scale` ajusta el escritorio remoto al tamaño del navegador. Sin ese parámetro, noVNC muestra el framebuffer a tamaño real y puede hacer falta desplazarse.

Los puertos se publican solo en localhost.

### 5. Volúmenes persistentes

`./run` se monta en `/data`, que es el directorio de trabajo del bot. Ahí viven:

- `config.json`
- `plugins/`
- `lib/`
- `logs/`

Así puedes actualizar esos archivos en el Mac y el contenedor los ve al momento. Los binarios cerrados permanecen fuera de git (`/run`, `/lib` y `/plugins` están en `.gitignore`).

## Compilar

```bash
./gradlew build proguard test
```

El JAR ofuscado/procesado queda en `build/DarkBot.jar`.

## Solución de problemas

- **API failed to load en macOS:** deja `BROWSER_API` en `BACKPAGE_ONLY` o usa Docker para `TANOS_API`.
- **DarkBackpage no arranca en M1:** instala Rosetta 2; el zip oficial es x64.
- **Pantalla negra en noVNC:** espera a que Xvfb y Openbox estén arriba; revisa `docker compose logs`.
- **Faltan `.so`:** el entrypoint avisa si `lib/DarkTanos.so` o `lib/libdo_lib.so` no están en `./run/lib`.
- **Wayland:** asegúrate de tener XWayland y `DISPLAY` definido si DarkTanos no abre ventana.
