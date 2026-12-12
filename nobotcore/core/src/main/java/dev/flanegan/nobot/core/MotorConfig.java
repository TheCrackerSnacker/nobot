package dev.flanegan.nobot.core;

public record MotorConfig(String name, String jointName, double maxVoltage, double maxTorque) {
    public MotorConfig {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Motor name must not be blank");
        }
        if (jointName == null || jointName.isBlank()) {
            throw new IllegalArgumentException("Motor joint name must not be blank");
        }
        if (!Double.isFinite(maxVoltage) || maxVoltage <= 0.0) {
            throw new IllegalArgumentException("Motor maxVoltage must be finite and greater than zero");
        }
        if (!Double.isFinite(maxTorque) || maxTorque < 0.0) {
            throw new IllegalArgumentException("Motor maxTorque must be finite and non-negative");
        }
    }
}
