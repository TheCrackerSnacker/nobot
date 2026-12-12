# nobot

A full robot physical simulation for FRC. MuJoCo owns the mechanical plant;
a small Python client sends motor voltages over UDP and receives state
snapshots. The Java runtime (see "Java build") is the target; the Python
simulator/client are transitional proof of concept.

## Java build

The Java runtime is organized as a composite Gradle build:

- `example/` is the root build directory; Java robot code uses the standard
  `frc.robot` package.
- `nobotcore/` is the included build, named `nobot`, and is hooked in via
  `includeBuild("../nobotcore")` in `example/settings.gradle.kts`.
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
cd nobotcore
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

## Setup

```powershell
uv sync
```

## Run

Start the simulator:

```powershell
uv run nobot
```

In another terminal, start the drive client:

```powershell
uv run nobot-client
```

The client window must have focus for key input.

| Key | Action |
|---|---|
| W / S | drive forward / backward |
| A / D | turn left / right |
| J / K | run the pinion motor in opposite directions |
| Esc | quit the client |

The pinion motor is limited to 12 V by default. Adjust it with the simulator's
`--pinion-voltage-limit` and the client's `--pinion-voltage` options.

## Model import and runtime mappings

- `config.json` is consumed by `onshape-to-robot` and contains the CAD import
  settings. Set `joint_properties.default.actuated` to `false` there so the
  exporter does not generate MJCF actuators. The Java simulation applies motor
  torque directly and requires a model with no actuators; regenerate
  `robot.xml` after changing the setting. The MuJoCo loader validates this but
  does not edit MJCF.
- `onshape-to-robot` now exports the relation coefficients and solver
  parameters directly, so no MJCF post-processing or manual relation/solver
  overrides are needed. Do not edit generated `robot.xml` by hand.
- `hardware-map.json` is consumed by `NobotSimulation` during desktop
  simulation. It maps PWM motors, encoders, and limit switches to model joints
  using named arrays grouped by device type. Omit unconfigured devices rather
  than setting their ports to `null`. Spark and Talon groups are planned but
  are not supported by the runtime yet. The current Python simulator does not
  consume this file.

Simulator viewer controls:

| Key | Action |
|---|---|
| Space | pause / resume |
| Backspace | reset the robot |

Close the simulator viewer to quit.

## Ports

| Purpose | Default |
|---|---|
| Motor commands | `udp://127.0.0.1:49500` |
| State snapshots | `udp://127.0.0.1:49501` |

Both sides accept command-line overrides:

```powershell
uv run nobot --command-port 49500 --state-port 49501
uv run nobot-client --command-port 49500 --state-port 49501
```

## Protocol

See [`bridge-protocol.md`](bridge-protocol.md) for the message fields, motor
model, and the deferred lifecycle work.

The protobuf schema is `proto/nobot.proto`. Regenerate the checked-in Python
bindings after changing it:

```powershell
uv run --group dev python -m grpc_tools.protoc -I proto `
  --python_out=src/nobot/protocol --pyi_out=src/nobot/protocol proto/nobot.proto
```
