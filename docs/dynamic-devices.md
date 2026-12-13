# Dynamic Devices

**Status: design proposal.** This document describes a possible evolution of the
FRC device architecture. It does not describe the current implementation; see
[architecture.md](architecture.md) for the current behavior.

## Motivation

The current implementation separates behavior by device category into
`PwmMotorBindings`, `CanMotorBindings`, `EncoderBindings`, and
`LimitSwitchBindings`. `NobotSimulation` owns those managers and coordinates
their update loops. `HardwareMapLoader` knows the JSON shape of every device.
Adding a device therefore tends to require edits in several central classes.

The proposed design moves per-device configuration and simulation behavior into
registered device implementations. A unified manager loads, stores, and invokes
heterogeneous devices polymorphically.

## Concepts

Keep three responsibilities distinct:

- **Device type/provider:** registers a stable type string, parses that type's
  configuration, and creates its runtime device.
- **Device:** owns one configured device instance and its simulation adapter.
  It implements the device-specific lifecycle and update behavior.
- **Device manager:** owns all configured devices, performs cross-device
  validation, dispatches externally-owned hardware objects to processors, and
  advances devices in the correct simulation phases.

A type/provider may also supply a **processor** for matching an externally
created vendor object to a configured Nobot device. This keeps controller
recognition and attachment out of `NobotSimulation` without making the runtime
device responsible for parsing the entire hardware map.

The API could use typed configuration and device classes while allowing the
manager to store heterogeneous instances:

```java
interface DeviceType<C extends DeviceConfig, D extends Device<C>> {
  String id();
  C loadConfig(JsonNode config);
  D create(C config, DeviceContext context);
}

interface Device<C extends DeviceConfig> {
  DeviceId id();
  void applyInputs(DeviceContext context);
  void updateSensors(DeviceContext context, double elapsedSeconds);
  void reset(DeviceContext context);
}
```

These signatures are illustrative. The registry may combine `DeviceType` and
processor metadata in one provider, or keep parsing and external-object
processing as separate interfaces. At runtime the manager will necessarily
handle an erased collection such as `List<Device<?>>`.

## Type registration and configuration

Register device types before loading device entries. Prefer an explicitly
constructed registry over static self-registration so initialization order,
tests, and supported providers are deterministic. Registration should reject
duplicate type IDs.

The loader retains responsibility for the common document envelope, schema
version, and source location. For each device entry it reads the `type` string,
looks up the matching registered provider, and delegates parsing of the
type-specific fields. The provider returns a typed config; unknown type IDs,
missing fields, invalid values, and unknown fields should produce errors that
include the device index and type.

A future schema could use a single `devices` array:

```json
{
  "schema_version": 4,
  "scene_path": "scene.xml",
  "devices": [
    {
      "type": "spark_max",
      "bus_name": "canivore",
      "device_id": 4,
      "joint_name": "front_left_azimuth",
      "motor": "neo"
    },
    {
      "type": "alternate_encoder",
      "dio_a": 0,
      "dio_b": 1,
      "joint_name": "arm",
      "distance_per_joint_unit": 0.125
    }
  ]
}
```

Here `type` selects the hardware/device implementation. The motor profile
(`motor`) remains a separate concept describing motor dynamics, not the
controller type. Stable IDs should be explicit and unambiguous—for example,
`spark_max`, `spark_flex`, `talon_fx`, `talon_fxs`, and `alternate_encoder`.
Exact names are a design choice; using separate IDs avoids asking a provider to
guess which Spark API the config means.

Provider-owned config records can replace many of the per-category
`*Document` records. A common document/envelope type may still be useful for
schema validation, error reporting, and resolving `scene_path`.

## Simulation object ownership

Each device should create and own the simulation adapter appropriate to its
configuration:

- PWM motor devices can create `PWMMotorControllerSim` from the configured PWM
  port.
- Encoder devices can create `EncoderSim` from their configured DIO channels.
- Limit-switch devices can create `DIOSim` from their configured DIO port.
- These port-addressed devices are constructed and updated from configuration;
  callers do not need to pass their robot-code counterparts to the manager.

CAN devices also start from their configured bus and device ID, but vendor
simulation adapters generally need the application's existing controller
object. The application continues to own and construct that object. A
type-specific processor matches the object to the configured CAN device and
attaches it; the device then owns the corresponding vendor simulation adapter.
For example, a Spark device can create its Spark simulation adapter after it is
given the matching `SparkMax` or `SparkFlex` object.

Avoid creating a second vendor controller merely from a CAN ID: it could
duplicate the controller already owned and configured by robot code.

## External object registration

Use one registration entry point for externally-owned objects:

```java
simulation.register(sparkMax, talonFX);
simulation.register(controllers); // Object[]
```

Java varargs allow both individual objects and an `Object[]`. Registration is a
one-time setup operation; once registration is complete, `periodic()` updates
all configured devices automatically.

The manager dispatches each object to its registered processors. Dispatch
should:

1. Require exactly one processor to accept each object.
2. Extract the object's device address and find the matching configured
   device.
3. Verify the configured device type and controller object are compatible.
4. Reject unmatched addresses and duplicate bindings.
5. Validate the full input batch before binding, so a bad object does not leave
   a partially registered batch.

Unsupported objects, ambiguous processor matches, and configured CAN devices
that have not been registered should fail clearly rather than being silently
ignored. Registration should be completed before the first `periodic()` call;
the manager can reject later registrations to keep iteration predictable.

## Initialization and update phases

Motor devices contribute their shared motor/joint requirements to the MuJoCo
plant, so device construction cannot be a single unrestricted step. Use a
two-phase setup:

1. Construct the device-type registry.
2. Parse and validate device configs through the registered providers.
3. Collect motor/plant requirements from the parsed configs.
4. Create the `MujocoSimulation`.
5. Create runtime device instances with a `DeviceContext` containing the plant
   and other shared services.
6. Let devices create port-based simulation adapters.
7. Register externally-owned CAN controller objects.

The manager should preserve the simulation's phase ordering:

```text
devices.applyInputs()
plant.advance(elapsedSeconds)
devices.updateSensors(elapsedSeconds)
```

Each device implements only the work relevant to it in each phase. Reset and
shutdown are similarly dispatched to devices, while the manager remains
responsible for advancing and closing the plant.

## Boundaries and validation

Keep device types and processors in `nobot.frc`, where WPILib and vendor APIs
belong. `nobot.core` should remain free of WPILib and MuJoCo types;
`nobot.sim` should remain independent of `nobot.frc`; and MuJoCo should remain
compile-only from the FRC artifact's perspective. Vendor APIs used by the
processors should not become runtime dependencies of the library.

The manager or a shared validation layer should continue checking conflicts
across devices, including duplicate PWM ports, CAN endpoints, and DIO channels.
Device-local validation belongs in each provider/config (for example, a
non-negative port or valid motor profile).

## Migration approach

If adopted, this design changes the hardware-map shape and should use a new
schema version. Migrate the current `motors.pwm`, `motors.can`, `encoders`, and
`limit_switches` entries into `devices` entries with registered type IDs.
Preserve deterministic device identities and motor-profile semantics. Document
whether old schema versions are rejected or migrated.

A low-risk implementation sequence is:

1. Add the registry/provider and manager lifecycle abstractions without
   changing behavior.
2. Move one simple port-based device, such as a limit switch, into a
   self-contained device implementation.
3. Move encoder and PWM devices and verify update ordering.
4. Move CAN processors/devices and replace the typed `bindSparkMax`,
   `bindSparkFlex`, `bindTalonFX`, and `bindTalonFXS` calls with
   `register(Object...)`.
5. Introduce the unified config array and schema migration after the runtime
   design is validated.

Tests should cover provider registration and duplicate IDs, parsing by `type`,
unknown types and invalid fields, deterministic identity derivation,
cross-device address collisions, external-object dispatch and binding errors,
batch registration atomicity, lifecycle ordering, and the existing runtime
dependency boundaries.
