package dev.flanegan.nobot.frc;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record HardwareMap(
        Path scenePath,
        List<PwmMotorConfig> motors,
        List<EncoderConfig> encoders,
        List<LimitSwitchConfig> limitSwitches) {
    public HardwareMap {
        Objects.requireNonNull(scenePath, "scenePath must not be null");
        motors = List.copyOf(Objects.requireNonNull(motors, "motors must not be null"));
        encoders = List.copyOf(Objects.requireNonNull(encoders, "encoders must not be null"));
        limitSwitches = List.copyOf(Objects.requireNonNull(limitSwitches, "limitSwitches must not be null"));

        Map<Integer, String> pwmPorts = new HashMap<>();
        for (PwmMotorConfig motor : motors) {
            String motorName = motor.motor().name();
            String previousMotor = pwmPorts.putIfAbsent(motor.pwmPort(), motorName);
            if (previousMotor != null) {
                throw new IllegalArgumentException(
                        "PWM port " + motor.pwmPort() + " is assigned to both motor '"
                                + previousMotor + "' and motor '" + motorName + "'");
            }
        }

        Map<Integer, String> dioPorts = new HashMap<>();
        for (EncoderConfig encoder : encoders) {
            claimDioPort(dioPorts, encoder.dioA(), "encoder '" + encoder.name() + "' channel A");
            claimDioPort(dioPorts, encoder.dioB(), "encoder '" + encoder.name() + "' channel B");
        }
        for (LimitSwitchConfig limitSwitch : limitSwitches) {
            claimDioPort(
                    dioPorts,
                    limitSwitch.dioPort(),
                    "limit switch '" + limitSwitch.name() + "'");
        }
    }

    private static void claimDioPort(Map<Integer, String> dioPorts, int port, String device) {
        String previousDevice = dioPorts.putIfAbsent(port, device);
        if (previousDevice != null) {
            throw new IllegalArgumentException(
                    "DIO port " + port + " is assigned to both " + previousDevice
                            + " and " + device);
        }
    }
}
