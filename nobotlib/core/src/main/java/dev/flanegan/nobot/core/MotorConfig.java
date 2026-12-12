package dev.flanegan.nobot.core;

public record MotorConfig(String name, String jointName) {
  public MotorConfig {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Motor name must not be blank");
    }
    if (jointName == null || jointName.isBlank()) {
      throw new IllegalArgumentException("Motor joint name must not be blank");
    }
  }
}
