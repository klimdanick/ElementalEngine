# Elemental Surge

A top-down arena game built on ElementalEngine V4. You are an elemental orb; ram wisps with the element that beats theirs.

**Water > Fire > Earth > Air > Water**

- Beat a wisp's element: you absorb it (score, combo, surge charge).
- Its element beats yours: you take damage.
- Otherwise: you bounce off each other.

Each element handles differently: Fire is quick, Water drifts, Earth is heavy and shoves wisps aside, Air is light and fast.

## Controls

| Key | Action |
| --- | --- |
| WASD / arrows | Move |
| 1–4, Q / E | Pick / cycle element |
| Space | Dash |
| Shift or F | Surge (when the meter is full): absorbs every wisp nearby |
| P / Esc | Pause |
| F3 | Engine FPS graph |

## Running

| Platform | Command |
| --- | --- |
| macOS / Linux | `./run-surge.sh` |
| Windows (PowerShell) | `powershell -ExecutionPolicy Bypass -File run-surge.ps1` |
| Any IDE with Maven | run `Surge.ElementalSurge` from `src/test/java` |

The scripts need JDK 21+ and an internet connection on first run (they download LWJGL and JOML into `lib/`).

The game code works around a few engine limitations without changing the engine: it requests an OpenGL 3.3 core context and disables the Retina framebuffer before the window is created, re-enables vsync, enables sticky keys, pauses while the window is minimised (E2's input code divides by the window size, which is 0 when minimised on Windows), and draws everything with shapes because the sprite batch is slow when switching textures.
