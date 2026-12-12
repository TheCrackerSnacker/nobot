package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.core.MotorConfig;
import java.util.Objects;

/** A motor mapped to a CAN motor-controller endpoint. */
public record CanMotorConfig(CanDeviceId canDevice, MotorConfig motor) {
  public CanMotorConfig {
    Objects.requireNonNull(canDevice, "canDevice");
    Objects.requireNonNull(motor, "motor");
    motor =
        new MotorConfig(
            canDevice.forJoint(motor.jointName()),
            motor.jointName(),
            motor.maxVoltage(),
            motor.maxTorque());
  }

  public String name() {
    return canDevice.forJoint(motor.jointName());
  }
}
