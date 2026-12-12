# nobot

A Java library for in-process MuJoCo robot simulation with a WPILib-facing
integration for FRC projects.

## Java build

The Java runtime is organized as a composite Gradle build:

- `example/` is the root build directory; Java robot code uses the standard
  `frc.robot` package.
- `nobotlib/` is the included build, named `nobot`, and is hooked in via
  `includeBuild("../nobotlib")` in `example/settings.gradle`.
- The included build publishes `:core`, `:frc`, and `:sim` as
  `dev.flanegan.nobot:core`, `dev.flanegan.nobot:frc`, and
  `dev.flanegan.nobot:sim`.

The `:core` artifact contains lightweight shared runtime types. The `:frc`
artifact contains WPILib bindings and depends on `:core`; it compiles against
`:sim` without making MuJoCo a robot runtime dependency. Desktop simulation
adds `:sim`, which uses the `mujoco-java` binding (4.1.0-pre1 from Clojars) and
owns the in-process plant. All three projects use the Java 25 toolchain.

Build commands:

```powershell
cd example
.\gradlew build
```

```powershell
cd nobotlib
.\gradlew test
```

Run the standalone MuJoCo desktop viewer:

```powershell
cd nobotviewer
.\gradlew run
```

It uses MuJoCo's renderer in a GLFW/OpenGL window. Run a hidden three-frame
renderer smoke check with `.\gradlew viewerSmoke` (requires a working desktop
OpenGL context). The viewer is a separate build, so GLFW/OpenGL dependencies do
not enter the core or FRC example.

## Model import and runtime mappings

- `example/nobot/config.json` is consumed by `onshape-to-robot` and contains the CAD import
  settings. Run the exporter with `example/nobot/` as its working/output
  directory. Set `joint_properties.default.actuated` to `false` there so the
  exporter does not generate MJCF actuators. The Java simulation applies motor
  torque directly and requires a model with no actuators; regenerate
  `example/nobot/robot.xml` after changing the setting. The MuJoCo loader
  validates this but does not edit MJCF.
- `onshape-to-robot` now exports the relation coefficients and solver
  parameters directly, so no MJCF post-processing or manual relation/solver
  overrides are needed. Do not edit generated `robot.xml` by hand. Keep it
  together with `scene.xml` and `assets/` in `example/nobot/`.
- `example/nobot/hardware-map.json` is consumed by `NobotSimulation` during
  desktop simulation. It maps PWM motors, encoders, and limit switches to model
  joints using the schema documented in [architecture.md](architecture.md).
  Omit unconfigured devices rather than setting their ports to `null`. Only PWM
  motor mappings are currently supported; Spark and Talon mappings are not
  part of the accepted schema.
- The standalone viewer has an independent model copy in
  `nobotviewer/model/`; keep its `scene.xml`, `robot.xml`, and `assets/` together.

The FRC example runs through WPILib's desktop simulation task. For the
standalone viewer controls, see
[`nobotviewer/README.md`](nobotviewer/README.md).

## Docs
* [roadmap.md](/docs/roadmap.md): The project roadmap
* [architecture.md](/docs/architecture.md): A more detailed description of the project architecture
