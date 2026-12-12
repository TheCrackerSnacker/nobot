package dev.flanegan.nobot.frc;

import com.ctre.phoenix6.hardware.TalonFX;
import com.ctre.phoenix6.hardware.TalonFXS;
import com.revrobotics.spark.SparkFlex;
import com.revrobotics.spark.SparkMax;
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
  private final CanMotorBindings canMotors;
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
      canMotors =
          hardwareMap.canMotors().isEmpty()
              ? null
              : new CanMotorBindings(hardwareMap.canMotors(), simulation);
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
    if (canMotors != null) {
      canMotors.reset();
    }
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
    if (canMotors != null) {
      canMotors.validateAllBound();
    }

    long now = System.nanoTime();
    double elapsedSeconds =
        Math.clamp((now - previousUpdateNanos) / 1_000_000_000.0, 0.0, MAX_UPDATE_SECONDS);
    previousUpdateNanos = now;
    motors.updateMotorInputs(simulation);
    if (canMotors != null) {
      canMotors.updateMotorInputs();
    }
    simulation.advance(elapsedSeconds);
    if (canMotors != null) {
      canMotors.updateControllerSensors(elapsedSeconds);
    }
    updateSensors();
  }

  /** Binds a REV SPARK MAX instance to its matching {@code motors.can} entry. */
  public void bindSparkMax(SparkMax controller) {
    ensureOpen();
    requireCanMotorBindings().bind(controller);
  }

  /** Binds a REV SPARK Flex instance to its matching {@code motors.can} entry. */
  public void bindSparkFlex(SparkFlex controller) {
    ensureOpen();
    requireCanMotorBindings().bind(controller);
  }

  /** Binds a CTRE Talon FX instance to its matching {@code motors.can} entry. */
  public void bindTalonFX(TalonFX controller) {
    ensureOpen();
    requireCanMotorBindings().bind(controller);
  }

  /** Binds a CTRE Talon FXS instance to its matching {@code motors.can} entry. */
  public void bindTalonFXS(TalonFXS controller) {
    ensureOpen();
    requireCanMotorBindings().bind(controller);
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

  private CanMotorBindings requireCanMotorBindings() {
    if (canMotors == null) {
      throw new IllegalStateException("No CAN motors are configured in the hardware map");
    }
    return canMotors;
  }
}
