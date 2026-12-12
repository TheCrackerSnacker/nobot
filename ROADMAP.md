# Roadmap

## Milestone 1: split FRC configuration and update logic by device

`NobotSimulation` currently owns hardware-map setup, binding creation, and
per-cycle plant/sensor updates for PWM motors, encoders, and limit switches.
Separate these responsibilities into device-specific files so unrelated
bindings and update logic do not share one implementation file.

- Move PWM binding/configuration and motor-update logic out of
  `NobotSimulation.java` into its own file. PWM binding logic should not live in
  the same file as `EncoderBinding`.
- Move encoder binding/configuration and sensor-update logic into an
  encoder-specific file.
- Apply the same separation to limit-switch binding and update logic.
- Keep `NobotSimulation` responsible for coordinating setup, periodic updates,
  reset, and shutdown.
- Preserve the existing hardware-map format and behavior.
- Run the `nobotcore` FRC and simulation tests/builds to verify the refactor.

## Milestone 2: Replace device names with deterministic id

Instead of each device having a special name (used for debugging purposes only) assigned
in the hardware-map.json, we will use the following format to uniquely identify each device.

`joint_name[transport_method#id...]`

For an encoder on channels 1 and 2 on joint arm:

`arm[DIO#1#2]`

For a CAN spark max driving front_left_azimuth on a CANivore with id 4:

`front_left_azimuth[canivore#4]`
