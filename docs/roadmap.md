# Roadmap

## 1.0

### Milestone 1: split FRC configuration and update logic by device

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
- Run the `nobotlib` FRC and simulation tests/builds to verify the refactor.


### Milestone 2: Replace device names with deterministic id

Instead of each device having a special name (used for debugging purposes only)
assigned in the hardware-map.json, we will use the following format to
uniquely identify each device.

`device_type[transport:address]`

For an encoder on channels 1 and 2 on joint arm:

`encoder[io:1.2]`

For a CAN spark max driving front_left_azimuth on a CANivore with id 4:

`sparkmax[can:canivore.4]`


### Milestone 3: Improve motor simulation

Replace motor dynamics `torque = k*voltage` with `torque = (K_t/R)(V - K_e * omega)`
K_t is the torque constant.
R is the motor resistance.
V is the applied voltage.
K_e is the back emf constant.
omega is the motor angular velocity.

However, the actual API for creating a motor dynamics object will be:
* Stall current (amps)
* Stall torque (N*m)
* Free speed current (amps)
* Free speed (RPM)
* Reference voltage (Volts; optional, default to 12V)

This will make it easier to enter in data from data sheets.
The dynamics will reside in `nobot.frc`, and the dynamics can
depend on `edu.wpi.first.math.system.plant.DCMotor`.

The config will specify the motor with `"motor": "talon_fx"` and equivalent.

Custom motors can be added with the following structure:

```json
"motor": {
    "stall_amps": 0,
    "stall_torque_Nm": 0,
    "free_speed_amps": 0,
    "free_speed_rpm": 0,
    "reference_volts": 0
}
```


### Milestone 4: Improve FRC motor controller support

Add support for the following:

* Spark MAX
* Spark FLEX
* Talon FX
* Talon FXS
* *Stretch goal*: Thriftybot Nova (check simulation support)

More motor controllers may come in the future, but the above represent
by far the most used.

### Milestone 4.1 Reduce code duplication (especially in Device hierarchy)

### Milestone 4.2 Cause devices to own their own state instead of behaving like pure functions

### Milestone 4.3 Add Units library support to frc


### Milestone 5: Implement full simulation for example project

This consists of:

* Configuring a CAD model to export properly
* Making the `example` project use relavent nobot simulation
  capabilities.


### Milestone 6: Turn project into vendor dep

See [this repo](https://github.com/wpilibsuite/vendor-template).
For now all logic will be kept in the java side of things.
However, it is possilbe that one of the C/C++ dependencies could be
loaded only during desktop simulation, matching our current pattern
but in a WPILib native way.


## Future Work

### Improve bootstrapping documentation


### Add old and new FRC fields


### Split up vendor dep more reasonably

It is possible that this would save end users some gradle configuration work.


## Maybe Later

### Create skill for AI to assist with setup

It could allow the AI to ask questions about various parts of code and create
sensible defaults (e.g. removing friction from a joint and making it less rigid)


### Add automatic export of AdvantageScope style visualization models

Create a script (or build task) that reformats the mujoco simulation files
into an AdvantageScope robot model.


### Streamline OAuth2 for onshape-to-robot

If `onshape-to-robot` refuses to add local OAuth2 support, create an local
OAuth2 service according to [oauth-spec.md](./oauth-spec.md). Hopefully it can be
added to the Onshape Marketplace, allowing free API usage for nobot users.

This is very much unknown, and Onshape may not permit it.


### Add compliant wheels


### Add physics based limit switches


### Create maplesim style game scoring
