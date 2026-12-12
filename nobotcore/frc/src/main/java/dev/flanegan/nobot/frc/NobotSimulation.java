package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.sim.MujocoMotor;
import dev.flanegan.nobot.sim.MujocoSimulation;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.wpilib.simulation.DIOSim;
import org.wpilib.simulation.EncoderSim;
import org.wpilib.simulation.PWMMotorControllerSim;

/**
 * Connects WPILib simulation I/O to a MuJoCo plant using a hardware-map file.
 *
 * <p>Call this object's methods sequentially from the robot simulation loop.
 */
public final class NobotSimulation implements AutoCloseable {
    private static final double MAX_UPDATE_SECONDS = 0.1;

    private final MujocoSimulation simulation;
    private final Map<String, PwmBinding> motors;
    private final Map<String, EncoderBinding> encoders;
    private final Map<String, LimitSwitchBinding> limitSwitches;
    private long previousUpdateNanos;
    private boolean closed;

    public NobotSimulation(Path hardwareMapPath) throws IOException {
        Objects.requireNonNull(hardwareMapPath, "hardwareMapPath");
        HardwareMap hardwareMap = HardwareMapLoader.load(hardwareMapPath);
        simulation = new MujocoSimulation(
                hardwareMap.scenePath(),
                hardwareMap.motors().stream().map(PwmMotorConfig::motor).toList());

        try {
            motors = createMotorBindings(hardwareMap);
            encoders = createEncoderBindings(hardwareMap);
            limitSwitches = createLimitSwitchBindings(hardwareMap);
            updateSensors();
            previousUpdateNanos = System.nanoTime();
        } catch (RuntimeException exception) {
            simulation.close();
            throw exception;
        }
    }

    public double getTime() {
        ensureOpen();
        return simulation.getTime();
    }

    public void reset() {
        ensureOpen();
        simulation.reset();
        updateSensors();
        previousUpdateNanos = System.nanoTime();
    }

    /**
     * Advances the plant and refreshes simulated sensors.
     *
     * <p>Call this from the robot simulation loop. Nobot does not create a separate update thread.
     */
    public void periodic() {
        ensureOpen();

        long now = System.nanoTime();
        double elapsedSeconds = Math.clamp(
                (now - previousUpdateNanos) / 1_000_000_000.0, 0.0, MAX_UPDATE_SECONDS);
        previousUpdateNanos = now;
        for (PwmBinding binding : motors.values()) {
            binding.motor().setVoltage(
                    binding.sim().getThrottle() * binding.config().motor().maxVoltage());
        }
        simulation.advance(elapsedSeconds);
        updateSensors();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        simulation.close();
    }

    private Map<String, PwmBinding> createMotorBindings(HardwareMap hardwareMap) {
        Map<String, PwmBinding> bindings = new LinkedHashMap<>();
        for (PwmMotorConfig motor : hardwareMap.motors()) {
            MujocoMotor mujocoMotor = simulation.getMotor(motor.motor().name());
            bindings.put(
                    motor.motor().name(),
                    new PwmBinding(
                            motor,
                            new PWMMotorControllerSim(motor.pwmPort()),
                            mujocoMotor));
        }
        return Map.copyOf(bindings);
    }

    private Map<String, EncoderBinding> createEncoderBindings(HardwareMap hardwareMap) {
        Map<String, EncoderBinding> bindings = new LinkedHashMap<>();
        for (EncoderConfig encoder : hardwareMap.encoders()) {
            bindings.put(
                    encoder.name(),
                    new EncoderBinding(encoder, EncoderSim.createForChannel(encoder.dioA())));
        }
        return Map.copyOf(bindings);
    }

    private Map<String, LimitSwitchBinding> createLimitSwitchBindings(HardwareMap hardwareMap) {
        Map<String, LimitSwitchBinding> bindings = new LinkedHashMap<>();
        for (LimitSwitchConfig limitSwitch : hardwareMap.limitSwitches()) {
            bindings.put(
                    limitSwitch.name(),
                    new LimitSwitchBinding(limitSwitch, new DIOSim(limitSwitch.dioPort())));
        }
        return Map.copyOf(bindings);
    }

    private void updateSensors() {
        for (EncoderBinding binding : encoders.values()) {
            JointState joint = simulation.getJoint(binding.config().jointName());
            binding.sim().setDistance(joint.position() * binding.config().distancePerJointUnit());
            binding.sim().setRate(joint.velocity() * binding.config().distancePerJointUnit());
        }
        for (LimitSwitchBinding binding : limitSwitches.values()) {
            LimitSwitchConfig config = binding.config();
            double position = simulation.getJoint(config.jointName()).position();
            boolean triggered = switch (config.triggerWhen()) {
                case AT_OR_BELOW -> position <= config.thresholdPosition();
                case AT_OR_ABOVE -> position >= config.thresholdPosition();
            };
            binding.sim().setValue(triggered == config.activeValue());
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Nobot simulation is closed");
        }
    }

    private record PwmBinding(PwmMotorConfig config, PWMMotorControllerSim sim, MujocoMotor motor) {}

    private record EncoderBinding(EncoderConfig config, EncoderSim sim) {}

    private record LimitSwitchBinding(LimitSwitchConfig config, DIOSim sim) {}
}
