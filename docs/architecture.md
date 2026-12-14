# Nobot Architecture

## Purpose

Nobot is an in-process MuJoCo Java library with a WPILib-facing integration for FRC robot projects. During desktop simulation, MuJoCo is the authoritative mechanism plant, while robot code continues to use familiar WPILib device APIs. On the robot, the application uses its normal hardware path and does not require MuJoCo or its native toolchain.

This document describes the intended Java architecture. It supersedes the earlier external C++ process, JNI/UDP bridge, and network protocol design.

## Architectural decisions

- MuJoCo runs in-process in the Java desktop simulation.
- The library is organized as a Gradle multi-project build with separate `core`, `frc`, and `sim` projects. They are projects in one build, not separate Gradle builds or custom source sets.
- The published artifacts are `dev.flanegan.nobot.core`, `dev.flanegan.nobot.frc`, and `dev.flanegan.nobot.sim`.
- `core` contains shared runtime value/configuration types used by both `frc` and `sim`. It has no WPILib or MuJoCo dependency.
- `frc` contains the WPILib-facing `Nobot*` API and adapters, depends on `core` at runtime, and has a compile-time-only dependency on `sim`.
- `sim` contains the MuJoCo-facing `Mujoco*` implementation and depends on `core`, but never on `frc`.
- Robot code selects simulation at its composition boundary using `RobotBase.isSimulation()`. It constructs `NobotSimulation` only for desktop simulation.
- Desktop simulation includes `nobot.frc` and `nobot.sim` on its runtime classpath. The roboRIO/SystemCore deployment includes `nobot.frc` and its lightweight `nobot.core` dependency, but not `nobot.sim` or MuJoCo native libraries.
- The WPILib device scope includes encoders, PWM motor controllers, CAN motor
  controllers (SPARK MAX, SPARK Flex, Talon FX, and Talon FXS), and limit switches.
- `hardware-map.json` is consumed by the Java runtime to associate robot I/O with the MuJoCo model.
- Onshape-to-robot remains the model exporter. Generated MJCF is validated and loaded, not rewritten by `MujocoModelLoader` or hand-edited as part of the import pipeline.

## Gradle projects and artifacts

The `nobot` Gradle build contains three projects:

| Project | Published artifact | Responsibility |
| --- | --- | --- |
| `:core` | `dev.flanegan.nobot.core` | Shared motor configuration and simulation state types used at runtime by both other projects. Has no WPILib or MuJoCo dependency. |
| `:frc` | `dev.flanegan.nobot.frc` | WPILib integration, hardware-map-driven setup, and `Nobot*` types, including `NobotSimulation`. Depends on `:core` at runtime and `:sim` at compile time only. |
| `:sim` | `dev.flanegan.nobot.sim` | In-process MuJoCo implementation, model loading, simulation state, and `Mujoco*` types. Depends on `:core`; has no WPILib dependency and does not depend on `:frc`. |

Each project has its own build script and standard Java `main` source set. The multi-project build gives the artifacts explicit dependency boundaries while keeping them in one repository, build, and release version.

The dependency direction is intentionally:

```text
frc --compile-only--> sim
frc --api/runtime----> core
sim --api/runtime----> core
```

`core` is the shared boundary: it owns the runtime types that both WPILib integration and MuJoCo implementation need. This allows `sim` to use shared types without depending on any `frc` classes. `frc` depends on `core` at compile time and runtime; this dependency is expected on the robot because `core` contains shared Java types, not MuJoCo or native libraries. `frc` compiles against `sim` to implement the simulation facade, but does not require it at robot runtime. `sim` brings in MuJoCo and its native runtime only for desktop simulation.

`NobotSimulation` connects directly to the `sim` API. The compile-only `frc` → `sim` dependency must not become a runtime dependency of the robot artifact.

## Layers

### Core: shared runtime types

The core layer owns Java-only shared value types needed by both the FRC integration and simulation implementation. Current examples include motor configuration/state, joint state, and body pose. FRC-specific hardware-map records and parsing live in `frc`.

Core must remain free of WPILib and MuJoCo types and dependencies so it can be used by both sibling projects and included in robot deployments.

### FRC: `Nobot*`

The FRC layer translates between robot-facing WPILib and vendor simulation APIs and the MuJoCo implementation. Robot code should continue to command motor controllers and read sensors through its normal APIs.

Built-in device processors create PWM motor, CAN motor, encoder, and limit
switch devices. Each device owns its WPILib simulation connector and implements
the common input, sensor, reset, and MuJoCo-binding lifecycle. CAN motor
processors bind the application's existing vendor controller object, apply its
simulated output to the plant, and update its simulated rotor sensors.

Register application-owned CAN controllers once using the generic entry point:

```java
nobotSimulation.register(sparkMax, talonFX);
```

The registry chooses the closest compatible processor class; tied matches,
duplicate registrations, and unmatched AIDs fail. Every configured CAN motor
must be registered before `periodic()` runs. Controller objects remain owned
and closed by the robot application. Port-based devices are configured and
simulated directly from their IO addresses, so they do not require runtime
registration.

The FRC artifact compiles against REVLib and Phoenix 6 Java APIs using
compile-only dependencies; it does not bundle vendor Java or native runtime
libraries. Robot projects using these adapters must include the relevant vendor
libraries as usual. The MuJoCo runtime remains confined to desktop simulation.
Thriftybot Nova is intentionally not included: this repository has no Nova
vendordep or well-defined controller simulation API to bind to the plant.

### Simulation: `Mujoco*`

The simulation project uses shared configuration and state types from core with the in-process MuJoCo Java API. It owns model loading, plant state, and MuJoCo-specific operations. It has no dependency on WPILib or `frc`; all types it shares with the FRC layer belong in core.

### `NobotSimulation`

`NobotSimulation` is the FRC-facing owner of desktop simulation setup and lifecycle. It accepts the hardware-map path and a processor registry, reads and validates the mapping, creates the MuJoCo plant from configured device motor requirements, and provides each device with a `MujocoMap` compatibility facade. It dispatches input, sensor, reset, and shutdown operations to configured devices. The robot application calls `periodic()` from its simulation loop; Nobot does not create a separate update thread. Callers must close it when the desktop simulation ends.

The robot application selects this path at startup:

```java
if (RobotBase.isSimulation()) {
    // Construct and retain NobotSimulation for the simulation lifecycle.
}
```

The selection belongs at the application boundary rather than being repeated throughout device implementations. `NobotSimulation` is only constructed when running the desktop simulation.

## Runtime and dependency boundaries

```text
Robot deployment
  robot application ──> nobot.frc ──> nobot.core
  (no nobot.sim or MuJoCo native runtime)

Desktop simulation
  robot application ──> nobot.frc
                    ├─> nobot.core
                    └─> nobot.sim ──> nobot.core + MuJoCo native runtime
```

The `nobot.frc` artifact intentionally brings the shared `nobot.core` types onto the robot runtime. It must not bring in `nobot.sim` transitively. The ordinary robot path must not eagerly initialize the simulation provider or require MuJoCo classes merely to start.

The desktop simulation runtime includes `nobot.sim` and its MuJoCo native dependencies. `NobotSimulation` is only constructed when `RobotBase.isSimulation()` selects the desktop simulation path.

## Hardware mapping

`example/nobot/hardware-map.json` is runtime configuration for the FRC example.
`NobotSimulation` resolves `scene_path` relative to the map file and delegates
each entry in `devices` to the processor selected by `type`. The hardware map is
separate from the Onshape-to-robot exporter configuration and is not consumed by
the exporter.

The top-level document contains `schema_version`, `scene_path`, and a `devices`
array. Each device entry contains `type`, `avionics`, and processor-specific
`data`. Schema version 4 introduced this entry format; the loader accepts
version 4 and later when they retain the same common envelope. AID replaces the
former `DeviceId` and is resolved from `type` plus a transport-specific
`avionics` address. [`device.schema.json`](device.schema.json) documents the
device-entry structure, and [`aid.schema.json`](aid.schema.json) documents the
address forms.

For example, a CAN motor uses the processor type as its device type, while its
motor profile and MuJoCo joint remain simulation data:

```json
{
  "type": "sparkmax",
  "avionics": {
    "transport": "can",
    "canbus": "canivore",
    "id": 4
  },
  "data": {
    "joint": "front_left_azimuth",
    "motor": "neo"
  }
}
```

Supported built-in processor types are `pwm_motor`, `sparkmax`, `sparkflex`,
`talon_fx`, `talon_fxs`, `encoder`, and `limit_switch`. CAN AIDs require
`canbus` and `id`; I2C requires `i2cbus` and `id`; USB uses `port`; IO uses
one `port`. PWM motors, encoders, and limit switches each use a single IO port.

Motor `data` requires `joint` and `motor`. The motor profile can be a built-in
identifier or a custom object requiring `stall_amps`, `stall_torque_Nm`,
`free_speed_amps`, and `free_speed_rpm`; optional `reference_volts` defaults to
12 V. `MotorDynamics.resolve(String)` resolves built-in identifiers, and
`MotorDynamics.custom(...)` creates a profile from datasheet values. Encoder
`data` requires `joint` and `distance_per_joint_unit`. Limit-switch `data`
requires `joint`, `threshold_position`, `trigger_when` (`at_or_below` or
`at_or_above`), and `active_value`.

The AID's device type distinguishes processor identity, but hardware-map
validation also rejects duplicate physical endpoints across types. IO address
overlap is checked across ports. Encoder distance and rate derive from the
mapped joint position and velocity using
`distance_per_joint_unit`; limit-switch thresholds use the corresponding
MuJoCo joint coordinate. The map describes wiring and associations; it should
not duplicate mechanical gearing or mutate the MJCF. The checked-in map
currently has an empty `devices` array.

## Model pipeline

Onshape assemblies are exported to MuJoCo MJCF with [`onshape-to-robot`](https://onshape-to-robot.readthedocs.io/en/latest/). The FRC example's model bundle is in `example/nobot/`: it contains the exporter config, hardware map, scene, generated robot model, and mesh assets. The standalone viewer intentionally keeps an independent runtime model copy in `nobotviewer/model/`. The generated model is loaded by the `sim` project; `scene.xml` includes the generated robot model.

Exporter and model constraints:

- Set `joint_properties.default.actuated` to `false` in `example/nobot/config.json` so generated actuators are absent; the Java simulation applies torques directly.
- `MujocoModelLoader` validates that requirement. It must not remove or edit actuators in the MJCF.
- Do not reintroduce manual relation-coefficient or solver-parameter overrides, or a post-import MJCF mutation step.
- Do not hand-edit generated `example/nobot/robot.xml`; change the source assembly or exporter configuration and regenerate it. Keep `scene.xml` and `assets/` beside it. Update the viewer's independent model copy when changing the model.
- Use joint limits authored in Onshape and exported into MuJoCo.

## Ownership boundaries

| Concern | Owner |
| --- | --- |
| Shared runtime types and configuration | `core` |
| Rigid-body, mechanism, and drivetrain dynamics | MuJoCo implementation in `sim` |
| WPILib device APIs and simulation objects | `frc` / robot application |
| PWM/CAN motor, encoder, and limit-switch mapping | `hardware-map.json` and FRC layer |
| CAD structure and joint limits | Onshape model and onshape-to-robot export |
| Robot-side control logic and real hardware operation | Robot application and WPILib |
| Choosing desktop simulation versus real operation | Robot application startup (`RobotBase.isSimulation()`) |
| MuJoCo runtime dependencies | `sim` and desktop simulation runtime only |

## Not in scope for this architecture

- An external C++ simulator process.
- JNI/UDP/TCP communication between Java and a separate simulator.
- Shipping MuJoCo or its native toolchain to the roboRIO/SystemCore.
- A Python simulator/client as the target runtime.
- Supporting device types beyond encoders, PWM/CAN motor controllers, and limit switches.

## References

- [Onshape-to-robot documentation](https://onshape-to-robot.readthedocs.io/en/latest/)
- [Onshape-to-robot MuJoCo exporter](https://onshape-to-robot.readthedocs.io/en/latest/exporter_mujoco.html)
- [Onshape-to-robot assembly and joint-limit conventions](https://onshape-to-robot.readthedocs.io/en/latest/design.html)
- [MuJoCo XML reference: joints](https://mujoco.readthedocs.io/en/stable/XMLreference.html#body-joint)
