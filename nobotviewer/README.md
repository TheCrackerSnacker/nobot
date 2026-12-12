# nobot MuJoCo Viewer

Standalone desktop visualizer. It keeps the simulation in-process and renders
MuJoCo's own `mjvScene` through `mjrContext` in a GLFW/OpenGL window.

From this directory:

```powershell
.\gradlew run
```

By default it loads `../scene.xml` and configures this project's wheel and
pinion motors. A different scene can be selected with `--args`:

```powershell
.\gradlew run --args="--model C:\path\to\scene.xml --no-motors"
```

Controls:

- **W/S**: drive the two wheel motors forward/backward.
- **A/D**: steer.
- **J/K**: run the pinion motor.
- **Space**: pause/resume.
- **Backspace**: reset.
- **Escape**: close the viewer.
- **Left mouse**: orbit; **middle mouse**: pan; **right mouse** or scroll: zoom.

The viewer requires a desktop OpenGL context. The simulation core and its tests
remain headless and do not depend on GLFW or OpenGL.
