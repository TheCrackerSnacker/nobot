package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import dev.flanegan.nobot.core.MotorConfig;
import java.util.Objects;

/** A CAN motor mapped to a joint and motor dynamics profile. */
public record CanMotorConfig(
    CanDeviceId canDevice,
    String jointName,
    @JsonDeserialize(using = MotorDynamicsDeserializer.class) MotorDynamics motor) {
  public CanMotorConfig {
    Objects.requireNonNull(canDevice, "canDevice");
    if (jointName == null || jointName.isBlank()) {
      throw new IllegalArgumentException("Motor joint name must not be blank");
    }
    Objects.requireNonNull(motor, "motor");
  }

  /** Returns the deterministic device identity for this CAN endpoint and joint. */
  public String name() {
    return canDevice.forJoint(jointName);
  }

  /** Returns the shared simulation configuration used to bind this motor to MuJoCo. */
  public MotorConfig simulationConfig() {
    return new MotorConfig(name(), jointName);
  }
}
