# Image & Video Viewer — JavaFX

A fast image and video viewer for Windows, built with JavaFX — VLC-powered playback, RAW/HEIC support, Whisper subtitle generation, and translation.

<p align="center"><img src="docs/screenshot.png" width="850" alt="Image & Video Viewer"></p>

## ▶ Just want to use it?

**[⬇ Download the latest release](https://github.com/JP-Discoveries/Image-Video-Viewer/releases/latest)** (Windows 64-bit) — no installation, no Java, no Python.

Extract the `win-x64` zip anywhere and run **`Image Video Viewer.exe`**. The portable build
bundles everything: the JRE + JavaFX, VLC, ffmpeg, ImageMagick (RAW/HEIC), and a self-contained
Python runtime for Whisper caption generation and Argos subtitle translation.

**This is the recommended way to run the app.** Everything below is for **developers who want to
build from source**.

---

## 🛠 Building / running from source

*For developers only — if you just want to run the app, download the release above.*

### Quick start (Windows)

1. **`install.cmd`** — run once. Installs a JDK 21 if you don't already have one, then builds the app.
2. **`Run.bat`** — launches the app.

No separate Maven install is needed: the project ships the **Maven Wrapper** (`mvnw` / `mvnw.cmd`),
which downloads the correct Maven version automatically on first build.

### Requirements

| Tool | Version | Notes |
|------|---------|-------|
| JDK  | 17 or later (21 recommended) — [Adoptium](https://adoptium.net/) | `install.cmd` can install this for you |
| VLC  | 3.x 64-bit — [videolan.org](https://www.videolan.org/) | Optional — broadens video format support |

JavaFX, Maven, and all other Java dependencies download automatically on first build.

### Manual build / run

```bash
./mvnw javafx:run     # run the app from source
./mvnw package        # build the fat JAR
```

---

## Project Structure

```
JavaFX/
├── pom.xml                         Maven build (JavaFX 21, VLCJ 4, Jackson 2.17)
├── Run.bat                         Launch shortcut
├── Build.bat                       Build fat-JAR
└── src/main/
    ├── java/com/imageviewer/
    │   ├── module-info.java        JPMS module descriptor
    │   ├── App.java                JavaFX Application entry point
    │   ├── MainWindow.java         Main stage / layout / keyboard / DnD
    │   ├── MediaPane.java          Image zoom+pan & video player (VLCJ + JavaFX)
    │   ├── ThumbnailPanel.java     Virtual thumbnail sidebar (async loading)
    │   ├── ThumbnailBrowserDialog.java  Grid-based full thumbnail browser
    │   ├── FolderBrowserDialog.java     Folder picker + Quick Access (favorites/recent)
    │   ├── ThemeManager.java       CSS theme switching (7 themes)
    │   ├── AppConfig.java          JSON config (~/.image_viewer/config_java.json)
    │   ├── MediaFile.java          Model (path + type + cached thumbnail)
    │   └── TranslationService.java Argos Translate bridge for subtitle translation
    └── resources/com/imageviewer/css/
        ├── dark.css
        ├── light.css
        ├── blue.css
        ├── nord.css
        ├── dracula.css
        ├── monokai.css
        └── highcontrast.css
```

---

## Features

### Image Viewing
- **Formats:** JPG, PNG, BMP, TIFF, ICO, WebP, animated GIF
- **RAW camera files:** CR2/CR3, NEF/NRW, ARW/SRF/SR2, DNG, RAF, ORF, RW2, PEF, RWL, X3F — decoded via ImageMagick
- **HEIC/HEIF:** Apple photo format via ImageMagick (requires libheif support in your ImageMagick build)
- Scroll-wheel zoom (5% – 3200%), centred on cursor
- Middle-button or right-button drag to **pan**
- **Fit**, **Fill**, **Actual size (1:1)** modes
- **Rotate** 90° left and right
- **Alpha transparency**: PNG/WebP alpha renders over a checkerboard background
- **Image prefetching**: next image loaded in background for instant navigation

### Video Playback
- **VLCJ (VLC)**: MP4, MKV, AVI, MOV, WebM, WMV, FLV, TS/MTS/M2TS, HEVC/H.265, VP9, and all other formats VLC supports
- **JavaFX MediaPlayer** fallback when VLC is not available
- **Alpha video**: VP9-alpha WebM and ProRes 4444/Animation .mov rendered with FFmpeg BGRA pipe over checkerboard
- **Seek bar** with click-to-seek and drag
- **Play / Pause**, skip ±10 s, restart (⏮)
- **Volume slider** + **Mute** toggle
- **Loop mode** toggle (🔁)
- Auto-hiding control overlay (fades after inactivity)
- Click video to play/pause
- **Seek-to-timestamp** dialog for precise navigation
- **Audio badge**: colored dot on video thumbnails (green = has audio)

### Subtitles & Translation
- Loads `.srt` and `.vtt` files from the same directory or a `subtitles/` subfolder
- **Whisper CC generation**: transcribe audio to subtitles via local Whisper CLI
- **Subtitle translation**: translate CC to any language via Argos Translate (requires `pip install argostranslate`)

### Navigation
| Key | Action |
|-----|--------|
| ← / → | Prev / Next file |
| Page Up / Down | Prev / Next file |
| Home / End | First / Last file |
| Space | Play / Pause video |
| + / − | Zoom in / out |
| 0 | Zoom to fit |
| R | Rotate right 90° |
| L | Rotate left 90° |
| F / F11 | Toggle full-screen |
| T | Cycle theme |
| C | Toggle compare mode |
| O / Ctrl+O | Open folder |
| Ctrl+S | Slideshow toggle |
| Escape | Exit full-screen |
| ? | Keyboard shortcuts help |

### Compare Mode (⚔)
- Side-by-side SplitPane with independent panes
- **Alt+click** a thumbnail to load into the compare pane
- **Alt+← / →** navigates the compare pane independently

### Slideshow
- **Ctrl+click** thumbnails to add to queue (orange numbered badge)
- Plays queued files (or all files if queue is empty)
- Configurable interval (seconds) via spinner
- Progress bar shows time until next slide
- **Video-aware**: waits for video to finish before advancing

### Folder Browsing
- Open folder via toolbar or **Ctrl+O** / **O**
- **Drag & drop** folders or individual files onto the window
- Recursive scan (skips `thumbnails/`, `subtitles/`, `.cache` subdirectories)
- **Thumbnail Browser** (grid dialog): browse all files in a 4-column virtualized grid with filter and sort
- **File system watcher**: auto-rescans folder when files are added or removed
- Restores the last opened folder on startup

### Quick Access
- **Favorites** (⭐): star folders for one-click access
- **Recent folders** (🕐): automatically tracked
- Accessible from the left panel in the Folder Browser dialog

### Themes
13 built-in CSS themes. Press **T** or click 🎨 to cycle, or pick from the Settings dialog (⚙):

| Theme | Description |
|-------|-------------|
| Dark | Charcoal background, blue accent (default) |
| Light | White background, dark text |
| Blue | Navy background, blue tones |
| Nord | Arctic blue-gray palette |
| Dracula | Purple/pink on dark background |
| Monokai | Warm dark, vivid green accent |
| High Contrast | Pure black, bold yellow/cyan accents |
| Solarized Dark | Warm muted teal — easy on the eyes |
| Solarized Light | Warm cream background, same palette |
| Gruvbox | Retro earthy orange on dark brown |
| One Dark | Blue-gray (Atom/VSCode style) |
| Catppuccin | Soft lavender pastels on dark |
| Tokyo Night | Deep midnight blue-purple |

### Image Transitions
Configurable transition between images (Settings ⚙):
- **None** (instant)
- **Fade** (cross-fade)
- **Dip to Black** (fade out, fade in)

### Config Persistence
Settings saved to `~/.image_viewer/config_java.json`:
- Window size & position
- Last opened folder + recent folders
- Favourite folders
- Theme, volume, slideshow interval
- Transition mode, sidebar collapsed state

---

## Optional Dependencies

| Dependency | Purpose | Install |
|-----------|---------|---------|
| VLC 3.x (64-bit) | Broad video format support | [videolan.org](https://www.videolan.org/) |
| ImageMagick | RAW camera file decoding + HEIC/HEIF | [imagemagick.org](https://imagemagick.org/) (Windows build with libheif for HEIC) |
| Whisper CLI | Automatic subtitle generation | `pip install openai-whisper` |
| argostranslate | Subtitle translation | `pip install argostranslate` |

All optional — the viewer works without them (with reduced format support).

---

## Building a Distribution

```bash
# Fat JAR (still requires JRE with JavaFX on module-path)
./mvnw package
# Output: target/image-video-viewer-1.0.0-fat.jar
```

### Self-contained Windows app-image (jpackage)

The portable build bundles a JRE, JavaFX, VLC, ffmpeg, ImageMagick, and a
fully self-contained Python runtime (faster-whisper + Argos Translate + a
pre-downloaded Whisper model). The release/packaging scripts live in
[`packaging/`](packaging/). Run these from the project root on Windows:

```powershell
./mvnw package                          # build the fat JAR + stage JavaFX modules
./packaging/stage_and_package.ps1       # bundle VLC/ffmpeg/ImageMagick, run jpackage
./packaging/build_portable_python.ps1   # add the embeddable Python + Whisper/Argos + model
./packaging/repackage_only.ps1          # re-run jpackage to fold Python into the app-image
# Output: target/Image Video Viewer/  (run "Image Video Viewer.exe")
```

There are also `packaging/Build_App.bat` (one-shot portable app-image) and
`packaging/Package_MSI.bat` + `packaging/Setup_WiX.bat` (Windows `.msi` installer).

`build_portable_python.ps1` uses the python.org **embeddable** distribution, so
the bundled Python is relocatable and works on machines with no Python installed.
The native tools (VLC, ffmpeg, ImageMagick) are bundled from this build machine,
so install them first to include them.

---

## License

Licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE).

GPLv3 is used because the app links against and redistributes
[VLCJ](https://github.com/caprica/vlcj), which is GPLv3-licensed.
