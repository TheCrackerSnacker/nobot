# Java–MuJoCo Bridge Protocol

## Status and scope

This document records the proposed protocol between the FRC robot simulation running in Java and the standalone C++ MuJoCo simulator. The simulator owns a fixed-rate physics clock and publishes state asynchronously; communication is not lockstep with the robot's 20 ms control loop.

Exact port numbers, message schema, physics rate, and watchdog timeout remain implementation choices.

## Design goals

- Keep MuJoCo stepping and motor calculations inside the C++ process.
- Run the physics at a fixed timestep independent of robot-code execution speed.
- Let robot code send motor commands at its own cadence; hold the latest commands between updates.
- Publish sensor and motor-current state after every physics substep; Java uses the latest available snapshot rather than waiting for a corresponding response.
- Pause physics when the robot simulation stops sending keepalives, preserving the paused state until a fresh robot-state datagram arrives or an explicit reset is received.
- Bound debugger-pause side effects: speculative subticks after the last keepalive must not become the retained state after a pause.

## Process roles

### Java robot simulation

- Runs normal FRC robot code and the WPILib/vendor simulation adapters.
- Sends the applied motor voltage after robot-side controller behavior and inversion have been applied.
- Sends keepalives from the progressing robot simulation loop, not from an independent timer thread.
- Receives state snapshots and keeps the newest one in an atomic snapshot/cache.
- Applies cached state to the existing sim objects from the appropriate robot simulation path—for example, `EncoderSim#setDistance` and the existing gyro simulation object. The network receiver must not independently advance or simulate sensors.
- Sends an explicit reset when the robot-side simulation is started or restarted.

### C++ MuJoCo simulator

- Loads the MJCF model and hardware mapping, owns the MuJoCo model/data lifecycle, and runs the fixed-rate physics loop.
- Uses its built-in motor catalog and MuJoCo transmissions to calculate motor current and torque at each physics substep.
- Holds the most recently received voltage setpoint for each configured motor between command updates.
- Publishes motor currents and mechanism/sensor state after each substep.
- Pauses without advancing simulation time if the keepalive lease expires.

## Transport

Use two logical channels over loopback:

1. **Latest-value data channel:** UDP datagrams for Java-to-C++ motor commands/keepalives and C++-to-Java state snapshots. These messages are replaceable state, not a durable event log. A lost packet is superseded by a later command or snapshot.
2. **Reliable control channel:** TCP for startup handshake, hardware-map negotiation or validation, reset, and reset acknowledgements. TCP messages should be length-prefixed if encoded with Protocol Buffers.

There is no separate resume message or resume handshake. A fresh Java-to-C++ robot-state datagram both refreshes the keepalive and resumes a paused simulator; the simulator indicates its running state in subsequent UDP snapshots.

Protocol Buffers are a suitable shared Java/C++ schema. UDP packets must remain small enough to fit in one datagram; do not fragment a state snapshot across multiple UDP packets. Bind the simulator to loopback by default and make ports configurable.

## Message contents

Field names below are conceptual, not a finalized schema.

### Startup handshake

The handshake should identify:

- protocol/schema version;
- robot simulation session ID;
- model and hardware-map identity (for example, a config hash);
- configured motor and sensor endpoints, or a way to validate that both processes loaded the same mapping.

Stable hardware addresses are used during setup: CAN bus/device ID, PWM port, and encoder DIO A/B ports. After setup, messages may use negotiated compact indices instead of repeating addresses.

### Java-to-C++ command/keepalive datagram

Each update contains:

- session ID;
- monotonically increasing robot update/heartbeat sequence;
- motor voltage setpoints keyed by the negotiated motor mapping;
- optional command timestamp or elapsed time for diagnostics.

The voltage values are the robot-side applied values after inversion. Controller current limits remain in the vendor simulation (such as `SparkMaxSim`); the external process returns motor current for the robot-side power-supply simulation.

The simulator holds the last valid setpoints during normal operation. It does not request a new command for each MuJoCo substep.

When paused, the next fresh robot-state datagram contains the session ID, a newer sequence number, and the current motor command snapshot. That ordinary state update resumes the simulator; it is not a distinct packet type. The simulator resumes only for the current session and after validating the fresh update.

### C++-to-Java state snapshot

Each substep snapshot contains:

- session ID and state generation;
- monotonically increasing publication sequence;
- MuJoCo simulation time and paused/running status;
- per-motor current draw;
- configured sensor/mechanism values needed by the Java adapters, such as encoder positions/velocities, gyro state, and robot pose.

Java discards packets from an old session, an older state generation, or an older publication sequence. A Java receiver may drain multiple queued datagrams but should retain only the newest valid snapshot for the robot-side adapter to consume.

Current values are published per substep. Whether the robot-side power-supply model uses the latest current sample or an interval aggregate is a separate detail to settle when implementing the battery model.

## Physics clock and command behavior

The C++ process advances MuJoCo using a fixed timestep (for example, start with 1 ms and validate performance). It uses a monotonic clock for wall-time pacing. The robot loop does not determine the MuJoCo timestep; it only changes voltage setpoints and refreshes the keepalive lease.

While running, the simulator:

1. Checks for new command/keepalive datagrams.
2. Updates the held voltage setpoints when a newer valid command arrives.
3. Computes motor current and torque using the hardcoded motor catalog and current mechanism velocity.
4. Advances exactly one fixed MuJoCo timestep.
5. Publishes the resulting snapshot.

If a step misses its wall-clock deadline, the simulator must not enlarge MuJoCo's timestep to catch up. It should record timing overruns; catch-up policy can be configured separately.

## Keepalive, pause, and cached state

The keepalive is an application-level lease. An open TCP connection alone does not mean the robot program is progressing. Only a newly sequenced keepalive from the robot simulation loop refreshes the lease. Therefore, a debugger breakpoint that suspends that loop eventually causes the lease to expire.

A timeout necessarily has a detection delay: the simulator may compute and publish several speculative subticks after the robot stops. To prevent those steps from becoming the state retained through a pause:

1. Save a checkpoint at each accepted keepalive boundary. The checkpoint must include the MuJoCo integration state and any external motor-model state needed to resume consistently.
2. If the lease expires, stop stepping and stop regular state publication.
3. Restore the most recent checkpoint, freeze simulation time there, and publish one paused-state snapshot with a newer state generation. This invalidates snapshots from speculative subticks after that checkpoint.
4. On resume, require a fresh robot-state datagram with a command/keepalive. Continue from the restored state; do not reset it. The simulator publishes a new-generation UDP snapshot to indicate that it has resumed.

The Java receiver should only update its cached snapshot. It must not write sensor simulation objects from a background network thread. This prevents sensor objects from changing while the robot loop is suspended and ensures the restored paused snapshot is consumed before robot code resumes using simulated sensor values.

The checkpoint strategy bounds retained advancement to the most recent accepted keepalive boundary. Exact zero-substep advancement at the instant a debugger suspends execution is not possible with a timeout alone; that would require an explicit debugger pause hook or per-substep permission from Java, which would couple the physics clock more tightly to robot execution.

## Reset and resume lifecycle

- **Robot simulation startup/restart:** Java sends a reliable `Reset` for a new session and waits for acknowledgement before using sensor state. Reset returns MuJoCo to its initial state, resets simulation time and motor-model state, and invalidates prior-session snapshots.
- **Debugger pause:** The C++ simulator pauses and restores its latest checkpoint after lease expiry. No reset is sent.
- **Debugger resume:** Java sends its next ordinary robot-state datagram over UDP. The simulator resumes from the paused state and publishes a current-generation snapshot over UDP; no separate resume packet or handshake is used.
- **Simulator restart:** C++ reloads the model and waits for handshake/reset before advancing.

Reset should be idempotent for a given session/reset sequence. Packets from previous sessions must not affect the new session.

## Initial protocol constants to validate

- MuJoCo fixed timestep and expected real-time factor;
- Java update cadence and watchdog lease timeout;
- checkpoint frequency (initially, every accepted keepalive);
- UDP port assignments and snapshot/command packet size;
- state fields and current-sample aggregation required by robot-side simulation APIs.
