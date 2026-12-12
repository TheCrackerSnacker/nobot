package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.core.MotorConfig;
import java.util.Objects;

public record PwmMotorConfig(int pwmPort, MotorConfig motor) {
    public PwmMotorConfig {
        if (pwmPort < 0) {
            throw new IllegalArgumentException("PWM port must be non-negative");
        }
        Objects.requireNonNull(motor, "motor");
    }
}
