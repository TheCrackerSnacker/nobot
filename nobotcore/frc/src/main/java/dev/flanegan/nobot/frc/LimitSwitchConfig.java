package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.annotation.JsonProperty;

public record LimitSwitchConfig(
        String name,
        int dioPort,
        String jointName,
        double thresholdPosition,
        TriggerWhen triggerWhen,
        boolean activeValue) {
    public enum TriggerWhen {
        @JsonProperty("at_or_below")
        AT_OR_BELOW,
        @JsonProperty("at_or_above")
        AT_OR_ABOVE
    }

    public LimitSwitchConfig {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Limit switch name must not be blank");
        }
        if (dioPort < 0) {
            throw new IllegalArgumentException("Limit switch DIO port must be non-negative");
        }
        if (jointName == null || jointName.isBlank()) {
            throw new IllegalArgumentException("Limit switch joint name must not be blank");
        }
        if (!Double.isFinite(thresholdPosition)) {
            throw new IllegalArgumentException("Limit switch thresholdPosition must be finite");
        }
        if (triggerWhen == null) {
            throw new IllegalArgumentException("Limit switch triggerWhen must not be null");
        }
    }
}
