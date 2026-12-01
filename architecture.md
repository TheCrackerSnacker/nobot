# Robotics Simulation Architecture

## Purpose

Provide a higher-fidelity FRC simulation while allowing the normal robot code to run against familiar WPILib and vendor simulation APIs. The robot program remains responsible for control logic and robot-side simulation behavior; an external MuJoCo process owns the mechanical plant.

## Decisions

- **Physics engine:** MuJoCo.
- **Robot model source:** Onshape assemblies, exported to MuJoCo MJCF with [`onshape-to-robot`](https://onshape-to-robot.readthedocs.io/en/latest/). Reuse this exporter rather than implementing a general CAD parser.
- **Plant ownership:** MuJoCo owns mechanism and drivetrain dynamics. The Java/WPILib-facing layer is an I/O adapter, not a second plant simulation.
- **Motor models:** A hardcoded motor catalog is built into the simulation program. Each configured motor selects a catalog entry; the simulator calculates current and torque internally at each physics substep.
- **Mechanism gearing:** Gear ratios belong in the MuJoCo model/transmission, not the hardware wiring config.
- **Robot-side responsibilities:** Motor-controller current limits remain in the relevant controller simulation (for example, `SparkMaxSim`). Inversion is applied by robot code before the command is sent to the external simulation. Battery/power-supply simulation remains robot-side and consumes current returned by the external simulation.
- **Sensors:** Robot-side simulation adapters wrap or update the existing WPILib/vendor simulation objects with state returned by MuJoCo. For example, encoder position is written through `EncoderSim#setDistance`; gyro state is similarly copied into the existing gyro simulation object.
- **Hardware mappings:** Configuration describes simulated hardware endpoints and their corresponding model elements. It supports CAN devices, PWM ports, and encoder DIO ports.
- **Joint limits:** Use limits authored in Onshape and exported into MuJoCo joint ranges. Explicit collision geometry is only needed for physical stop geometry beyond a joint travel limit.
- **Simulation timing and bridge:** The C++ process owns a fixed-rate physics clock independent of the robot control loop. UDP carries robot-state datagrams (motor commands and keepalive) to the simulator and per-substep simulation-state snapshots back to Java. TCP is reserved for startup handshake and reset control. A fresh robot-state datagram resumes a paused simulator; there is no separate resume packet.
- **Pause behavior:** A keepalive timeout pauses MuJoCo without resetting it. The simulator restores the latest keepalive checkpoint so subticks advanced after the last keepalive are not retained. Java caches the newest state and applies it from the robot simulation path.

## Components

### 1. Java-facing API and bridge

Expose a Java API patterned after WPILib simulation APIs. It provides the robot program's simulation-facing access to motor commands and sensor state, while preserving the normal robot-code control flow.

JNI connects the Java API to the native bridge. The bridge communicates with the external simulator over configurable loopback ports: UDP carries robot-state datagrams (motor commands and keepalive) and simulation-state snapshots; TCP handles startup handshake and reset/acknowledgement.

The Java receiver retains the newest valid state snapshot. The adapter writes cached state into the original simulation objects from the robot simulation path rather than introducing duplicate sensor models or mutating sensors on the receiver thread. This lets existing robot code continue to read encoders, gyros, and other sensors through its normal APIs.

### 2. External MuJoCo simulation

The simulation process loads the generated MuJoCo model and hardware mapping. It is authoritative for mechanism and drivetrain state.

For each configured motor, it:

1. Receives the motor's applied voltage and keepalive from the robot-side simulation layer over UDP.
2. Uses the hardcoded motor catalog entry and the MuJoCo actuator transmission to calculate motor current and applied torque at each internal physics substep.
3. Advances MuJoCo and obtains the resulting joint/mechanism state.
4. Publishes motor current and sensor/plant state to Java after every substep over UDP.

Motor calculations remain internal to the simulator; there is no robot-program round trip per physics substep. If the keepalive lease expires, the simulator pauses and preserves its latest accepted checkpoint. The next fresh UDP robot-state datagram resumes from that state; an explicit reset is only sent when the robot-side simulation starts or restarts.

### 3. Model importer

Use `onshape-to-robot` to export Onshape assemblies to MJCF. Onshape mate connectors identify degrees of freedom, links, and frames; Onshape joint limits are exported as MuJoCo joint ranges. The generated MJCF contains the mechanical structure, geometry, and transmissions needed by MuJoCo.

The project-specific importer layer should focus on invoking/configuring the exporter and validating or packaging its output with the hardware mapping, rather than rebuilding the CAD-to-kinematics conversion.

## Data flow and timing

```text
FRC robot code
    │ motor commands / applied voltage + keepalive (UDP)
    ▼
WPILib/vendor simulation adapters
    │ Java API → JNI → UDP bridge
    ▼
External MuJoCo process
    │ fixed-rate substeps: motor model + plant dynamics
    │ publishes current + mechanism/sensor snapshots (UDP)
    └──────────────────────────────► JNI → Java state cache
                                           │ update EncoderSim, gyro sim,
                                           │ and other existing sim objects
                                           ▼
                                      FRC robot code reads sensors
```

MuJoCo advances at a fixed timestep using the latest received voltage setpoints, held between robot-side updates. It publishes a state snapshot after every substep; Java uses the newest valid snapshot and updates the existing simulation objects. Returned motor current feeds the robot-side power-supply simulation, which determines voltage for subsequent commands. This is asynchronous latest-state exchange, not request/response lockstep.

The simulator uses an application-level keepalive lease, not TCP connection status, to determine whether robot simulation is progressing. On lease expiry it stops advancing and publishing regular snapshots, restores the last checkpoint, and publishes one paused-state snapshot. Java's next ordinary UDP robot-state datagram (with current command and keepalive) continues from the paused state; a reliable TCP reset is sent only when the robot-side simulation is restarted. See [`bridge-protocol.md`](bridge-protocol.md) for message and lifecycle details.

## Hardware mapping configuration

The mapping config connects simulated controller/sensor endpoints to MuJoCo model elements. It does not duplicate motor constants, gear ratios, or robot-side controller/battery behavior.

Conceptually, it supports entries such as:

- **CAN motor controller:** CAN bus and device ID → motor catalog type and MuJoCo actuator/joint.
- **PWM motor controller:** PWM port → motor catalog type and MuJoCo actuator/joint.
- **Encoder:** DIO A/B ports → MuJoCo joint or sensor whose state supplies the encoder simulation object.

Exact field names and serialization format are implementation details to define with the Java/native protocol.

## Scope boundaries

| Concern | Owner |
| --- | --- |
| Rigid-body and mechanism dynamics | MuJoCo |
| Motor electrical constants and motor torque/current calculations | External simulation's hardcoded motor catalog and runtime |
| Gear ratio/transmission | MuJoCo model |
| CAN/PWM/DIO-to-model-element association | Hardware mapping config |
| Motor inversion | Robot code / robot-side adapter before sending voltage |
| Controller current limits | Vendor controller simulation, such as `SparkMaxSim` |
| Battery voltage and power-supply simulation | Robot-side simulation, using current returned by MuJoCo |
| Encoder scaling and distance representation | Robot-side `EncoderSim` API |
| Gyro and other WPILib sensor simulation objects | Robot-side adapters, populated from MuJoCo state |
| CAD link/joint structure and joint travel limits | Onshape model and `onshape-to-robot` MJCF export |

Friction, damping, and compliance are intentionally out of the initial scope unless later testing shows they are needed.

## References

- [Onshape-to-robot documentation](https://onshape-to-robot.readthedocs.io/en/latest/)
- [Onshape-to-robot MuJoCo exporter](https://onshape-to-robot.readthedocs.io/en/latest/exporter_mujoco.html)
- [Onshape-to-robot assembly and joint-limit conventions](https://onshape-to-robot.readthedocs.io/en/latest/design.html)
- [MuJoCo XML reference: joints](https://mujoco.readthedocs.io/en/stable/XMLreference.html#body-joint)
