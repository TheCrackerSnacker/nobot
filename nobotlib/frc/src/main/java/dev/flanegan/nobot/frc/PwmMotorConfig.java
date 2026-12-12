package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import dev.flanegan.nobot.core.MotorConfig;
import java.util.Objects;

public record PwmMotorConfig(
    int pwmPort,
    String name,
    String jointName,
    @JsonDeserialize(using = MotorDynamicsDeserializer.class) MotorDynamics motor) {
  public PwmMotorConfig {
    if (pwmPort < 0) {
      throw new IllegalArgumentException("PWM port must be non-negative");
    }
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Motor name must not be blank");
    }
    if (jointName == null || jointName.isBlank()) {
      throw new IllegalArgumentException("Motor joint name must not be blank");
    }
    Objects.requireNonNull(motor, "motor");
  }

  public MotorConfig simulationConfig() {
    return new MotorConfig(name, jointName);
  }
}
