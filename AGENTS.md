# Agent notes

- **Direction is Java.** The target is an in-process MuJoCo Java library plus a separate FRC Java test project containing robot code and model assets. Treat the current Python simulator/client as a transitional proof of concept; don't extend it as the target runtime.
- The checkout contains Gradle builds for the FRC example (`example/`, Java package `frc.robot`), the multi-project Java library build (`nobotcore/`, Gradle build name `nobot`), and the separate desktop viewer (`nobotviewer/`). The example and viewer include the library build via `includeBuild("../nobotcore")`. The library build contains `:core`, `:frc`, and `:sim`; the FRC example uses `:frc` on robot runtime and adds `:sim` only to desktop simulation. Keep GLFW/OpenGL dependencies in `nobotviewer`. Run builds with the wrappers in those directories.
- `config.json` is read by `onshape-to-robot`; `hardware-map.json` is consumed by the Java runtime and is not read by the current Python simulator. Set `joint_properties.default.actuated` to `false` in `config.json` and regenerate the model: the Java simulation applies torques directly and requires exporter actuators to be absent. `MujocoModelLoader` only validates that requirement; it must not edit/remove actuators from MJCF.
- `onshape-to-robot` now exports relation coefficients and solver parameters directly. Do not reintroduce manual relationship/solver overrides or a post-import MJCF mutation step; avoid hand-editing generated `robot.xml`. `scene.xml` includes that generated file.
- Python tooling currently requires Python 3.14 (`.python-version`, `pyproject.toml`). Legacy PoC commands: `uv sync`, `uv run nobot`, and `uv run nobot-client`.
- Focused checks for the current Python tooling: `uv run ruff check src tools`, `uv run ruff format --check src tools`, and `uv run python -m compileall src tools`. There is no automated test suite yet.
- `proto/nobot.proto` is the source for the checked-in Python bindings. Regenerate them with:

  ```powershell
  uv run --group dev python -m grpc_tools.protoc -I proto `
    --python_out=src/nobot/protocol --pyi_out=src/nobot/protocol proto/nobot.proto
  ```
