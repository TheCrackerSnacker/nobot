package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.sim.MujocoSimulation;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Connects WPILib simulation I/O to a MuJoCo plant using a hardware-map file.
 *
 * <p>Call this object's methods sequentially from the robot simulation loop.
 */
public final class NobotSimulation implements AutoCloseable {
  private static final double MAX_UPDATE_SECONDS = 0.1;

  private final MujocoSimulation simulation;
  private final PwmMotorBindings motors;
  private final EncoderBindings encoders;
  private final LimitSwitchBindings limitSwitches;
  private long previousUpdateNanos;
  private boolean closed;

  public NobotSimulation(Path hardwareMapPath) throws IOException {
    Objects.requireNonNull(hardwareMapPath, "hardwareMapPath");
    HardwareMap hardwareMap = HardwareMapLoader.load(hardwareMapPath);
    simulation =
        new MujocoSimulation(
            hardwareMap.scenePath(),
            Stream.concat(
                    hardwareMap.motors().stream().map(PwmMotorConfig::simulationConfig),
                    hardwareMap.canMotors().stream().map(CanMotorConfig::simulationConfig))
                .toList());

    try {
      motors = new PwmMotorBindings(hardwareMap.motors(), simulation);
      encoders = new EncoderBindings(hardwareMap.encoders());
      limitSwitches = new LimitSwitchBindings(hardwareMap.limitSwitches());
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
    double elapsedSeconds =
        Math.clamp((now - previousUpdateNanos) / 1_000_000_000.0, 0.0, MAX_UPDATE_SECONDS);
    previousUpdateNanos = now;
    motors.updateMotorInputs(simulation);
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

  private void updateSensors() {
    encoders.update(simulation);
    limitSwitches.update(simulation);
  }

  private void ensureOpen() {
    if (closed) {
      throw new IllegalStateException("Nobot simulation is closed");
    }
  }
}
