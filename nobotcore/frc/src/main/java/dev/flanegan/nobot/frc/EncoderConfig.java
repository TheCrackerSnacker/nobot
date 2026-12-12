package dev.flanegan.nobot.frc;

public record EncoderConfig(
        String name, int dioA, int dioB, String jointName, double distancePerJointUnit) {
    public EncoderConfig {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Encoder name must not be blank");
        }
        if (dioA < 0 || dioB < 0 || dioA == dioB) {
            throw new IllegalArgumentException("Encoder DIO channels must be distinct and non-negative");
        }
        if (jointName == null || jointName.isBlank()) {
            throw new IllegalArgumentException("Encoder joint name must not be blank");
        }
        if (!Double.isFinite(distancePerJointUnit) || distancePerJointUnit <= 0.0) {
            throw new IllegalArgumentException(
                    "Encoder distancePerJointUnit must be finite and positive");
        }
    }
}
