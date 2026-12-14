# Dynamic Devices

This document describes the dynamic device architecture used by the FRC module.

## Avionics ID (AID)

An AID identifies a configured device by its device type and transport-specific
avionics address. `type` selects the device processor. The address is described
by `avionics` and resolved centrally according to
[`aid.schema.json`](aid.schema.json).

An AID uses the form `device_type[transport:address]`. The transport owns the
address format; for example, CAN addresses combine the bus and device ID with a
dot. A Spark MAX on CAN bus `canivore`, device ID `67`, has the human-readable
AID `sparkmax[can:canivore.67]`.

The device's simulation configuration is separate from its avionics identity:

```jsonc
{
  "schema_version": 4,
  "scene_path": "scene.xml",
  "devices": [
    {
      "type": "sparkmax",
      "avionics": {
        "transport": "can",
        "canbus": "canivore",
        "id": 67
      },
      "data": {
        "joint": "arm",
        "motor": "neo"
      }
    }
  ]
}
```

Each `devices` entry has a processor `type`, an `avionics` address, and
processor-specific `data`. For a motor device, `data` identifies the MuJoCo
joint and motor profile. AID replaces the former `DeviceId`; simulation
addresses such as the joint remain separate configuration.

The AID schema supports `can`, `i2c`, `usb`, and `io` transports. An IO address
uses one `port`, including for encoders.

Hardware-map examples may use JSONC comments. The loader enables Jackson's
Java-style comment support.

The loader requires `schema_version` 4 or newer and parses the common document
envelope (`scene_path` and `devices`) and device-entry contract. This permits
forward-compatible version numbers while still rejecting entries that do not
match the known structure. `device.schema.json` validates a device entry's
common fields and references `aid.schema.json` to validate its avionics address;
document-level version handling remains the loader's responsibility.

## Device processors

A device processor defines how a configured device type is parsed and how
runtime vendor objects of that type are identified and bound.

```java
public interface NobotProcessor<T> {
  String getTypeName();
  default Class<T> getDeviceClass() { return null; } // config-only device types
  default AvionicsID getDeviceAID(T device) {
    throw new UnsupportedOperationException();
  }
  NobotDevice<T> loadJson(JsonNode data, AvionicsID aid);
}
```

Processors are registered explicitly with `NobotProcessorRegistry`; duplicate
type names are errors. Applications can extend the built-ins with
`NobotProcessorRegistry.builtinsWith(...)`. The hardware-map loader uses
`type` to select a processor, then asks the central AID resolver to resolve
the entry's `avionics` fields. The resolved AID is the key for the configured
`NobotDevice`; the processor parses `data` and creates that device. Unknown
processor types and invalid configuration are errors.

When an application-owned vendor device registers with
`NobotSimulation.register(Object...)`, the simulation considers processors with
a non-null `getDeviceClass()` that can accept that object's runtime class. A
registered class is compatible when it is assignable from the runtime class.
The closest compatible class or interface in the type hierarchy wins. If
multiple processors tie for the closest match, registration fails with an
ambiguity error.

There is no processor fallback. If the selected processor cannot resolve the
runtime object's AID, or no configured `NobotDevice` exists for that AID,
registration fails rather than trying a less-specific processor.

Config-only devices, such as PWM motors, encoders, and limit switches, have no
runtime class and do not need registration. CAN motor devices require their
application-owned vendor controller to be registered before the first
simulation update.

## `NobotDevice` and MuJoCo binding

Each `NobotDevice` owns the device-specific simulation behavior, including any
vendor simulation connector it needs. It should avoid duplicating state already
owned by the vendor simulation API or MuJoCo.

```java
public interface NobotDevice<T> {
  AvionicsID aid();
  default List<MotorConfig> motorConfigs() { return List.of(); }
  void bindToMujoco(MujocoMap mujocoMap);
  default void bind(T device) {}
  default boolean requiresRuntimeBinding() { return false; }
  default void reset() { updateSensors(0.0); }
  void applyInputs();
  void updateSensors(double elapsedSeconds);
}
```

`motorConfigs()` declares the plant motors needed before the MuJoCo simulation
is created. `MujocoMap` is a compatibility layer between devices and the
MuJoCo model. The simulation provides a `MujocoMap` to each configured
`NobotDevice` through `bindToMujoco()`. Devices explicitly bind to the
actuators or other model elements they need through this abstraction; they do
not receive the raw MuJoCo model. The compatibility layer may be removed in a
later refactor.

`bind(T)` attaches the application-owned runtime object when required.
`requiresRuntimeBinding()` distinguishes those devices from config-only
devices. Reset and periodic work are dispatched to every configured device.

The simulation update order remains:

1. Apply device inputs to the plant.
2. Advance MuJoCo.
3. Update device sensors from the plant.

## Notes

This framework moves away from a rigid FRC/MuJoCo separation. A general-purpose
simulation framework may no longer be realistic. Significant refactoring may
be needed as the project approaches v1.0, potentially including merging
modules.

Keeping C++ dependencies out of the roboRIO runtime remains important. No
immediate module restructuring is part of this proposal.
