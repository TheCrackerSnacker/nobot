# Agent notes

- **Direction is Java.** The target is an in-process MuJoCo Java library plus a separate FRC Java test project containing robot code and model assets. Treat the current Python simulator/client as a transitional proof of concept; don't extend it as the target runtime.
- The checkout contains a composite Gradle build: `example/` is the root build directory; robot Java sources use the standard `frc.robot` package. `nobotcore/` is included via `includeBuild("../nobotcore")` in `example/settings.gradle.kts`. Run builds with the wrappers in those directories. `architecture.md` describes an older external C++/JNI/UDP design; don't treat those details as the current target.
- The model pipeline has separate owners: `config.json` is read by `onshape-to-robot`; `mjcf-overrides.json` is read by `tools/apply_mjcf_overrides.py`; `hardware-map.json` is intended for the Java runtime and is not read by the current Python simulator. Set `joint_properties.default.actuated` to `false` in `config.json` and regenerate the model: the Java core applies torques directly and requires exporter actuators to be absent. `ModelLoader` only validates that requirement; it must not edit/remove actuators from MJCF.
- `uv run python tools/apply_mjcf_overrides.py` is configured as a `post_import_commands` hook for `onshape-to-robot`. It applies joint and relationship attribute overrides to `robot.xml` **in place**; `scene.xml` includes that file.
- XML overrides target exact MJCF names. Relationship matches use the ordered `joint1`/`joint2` pair. Values may be scalars, strings, booleans, arrays (space-separated XML vectors), or `null` to remove an attribute. Keep importer settings in `config.json`, MJCF overrides in `mjcf-overrides.json`, and hardware IDs in `hardware-map.json`; avoid hand-editing generated `robot.xml`.
- Python tooling currently requires Python 3.14 (`.python-version`, `pyproject.toml`). Legacy PoC commands: `uv sync`, `uv run nobot`, and `uv run nobot-client`.
- Focused checks for the current Python tooling: `uv run ruff check src tools`, `uv run ruff format --check src tools`, and `uv run python -m compileall src tools`. There is no automated test suite yet.
- `proto/nobot.proto` is the source for the checked-in Python bindings. Regenerate them with:

  ```powershell
  uv run --group dev python -m grpc_tools.protoc -I proto `
    --python_out=src/nobot/protocol --pyi_out=src/nobot/protocol proto/nobot.proto
  ```
