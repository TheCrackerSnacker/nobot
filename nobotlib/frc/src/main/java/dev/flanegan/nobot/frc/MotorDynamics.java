package dev.flanegan.nobot.frc;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.wpilib.math.system.DCMotor;

/** A motor model which converts applied voltage and angular speed to joint torque. */
public final class MotorDynamics {
  /** Standard FRC voltage. */
  public static final double DEFAULT_REFERENCE_VOLTS = 12.0;

  private static final Map<String, DCMotor> BUILT_IN_MOTORS =
      Map.ofEntries(
          Map.entry("talon_fx", DCMotor.getFalcon500(1)),
          Map.entry("falcon_500", DCMotor.getFalcon500(1)),
          Map.entry("falcon_500_foc", DCMotor.getFalcon500Foc(1)),
          Map.entry("kraken_x60", DCMotor.getKrakenX60(1)),
          Map.entry("kraken_x60_foc", DCMotor.getKrakenX60Foc(1)),
          Map.entry("kraken_x44", DCMotor.getKrakenX44(1)),
          Map.entry("kraken_x44_foc", DCMotor.getKrakenX44Foc(1)),
          Map.entry("minion", DCMotor.getMinion(1)),
          Map.entry("neo", DCMotor.getNEO(1)),
          Map.entry("neo_vortex", DCMotor.getNeoVortex(1)),
          Map.entry("neo_550", DCMotor.getNeo550(1)),
          Map.entry("cim", DCMotor.getCIM(1)),
          Map.entry("mini_cim", DCMotor.getMiniCIM(1)),
          Map.entry("bag", DCMotor.getBag(1)),
          Map.entry("775pro", DCMotor.getVex775Pro(1)),
          Map.entry("andymark_rs775_125", DCMotor.getAndymarkRs775_125(1)),
          Map.entry("andymark_9015", DCMotor.getAndymark9015(1)),
          Map.entry("banebots_rs775", DCMotor.getBanebotsRs775(1)),
          Map.entry("banebots_rs550", DCMotor.getBanebotsRs550(1)),
          Map.entry("romi", DCMotor.getRomiBuiltIn(1)));
  private static final Set<String> BUILT_IN_TYPES = Set.copyOf(BUILT_IN_MOTORS.keySet());

  private final DCMotor motor;
  private final double referenceVolts;

  public MotorDynamics(DCMotor motor) {
    this(motor, motor.nominalVoltage);
  }

  public MotorDynamics(DCMotor motor, double referenceVolts) {
    this.motor = Objects.requireNonNull(motor, "motor");
    if (!Double.isFinite(referenceVolts) || referenceVolts <= 0.0) {
      throw new IllegalArgumentException("reference_volts must be finite and greater than zero");
    }
    this.referenceVolts = referenceVolts;
  }

  /** Resolves a case-insensitive built-in motor identifier such as {@code talon_fx}. */
  public static MotorDynamics resolve(String identifier) {
    if (identifier == null || identifier.isBlank()) {
      throw new IllegalArgumentException("Motor identifier must not be blank");
    }
    String key = identifier.toLowerCase(Locale.ROOT);
    DCMotor model = BUILT_IN_MOTORS.get(key);
    if (model == null) {
      throw new IllegalArgumentException("Unknown built-in motor: " + identifier);
    }
    return new MotorDynamics(model);
  }

  /** Returns the accepted built-in identifiers. Identifier matching is case-insensitive. */
  public static Set<String> builtInTypes() {
    return BUILT_IN_TYPES;
  }

  /**
   * Creates a model from manufacturer datasheet values, using {@link
   * MotorDynamics#DEFAULT_REFERENCE_VOLTS}.
   *
   * @param stallAmps stall current in amperes
   * @param stallTorqueNm stall torque in newton-meters
   * @param freeSpeedAmps current at free speed in amperes
   * @param freeSpeedRpm free speed in revolutions per minute
   */
  public static MotorDynamics custom(
      double stallAmps, double stallTorqueNm, double freeSpeedAmps, double freeSpeedRpm) {
    return custom(stallAmps, stallTorqueNm, freeSpeedAmps, freeSpeedRpm, DEFAULT_REFERENCE_VOLTS);
  }

  /**
   * Creates a model from manufacturer datasheet values.
   *
   * @param stallAmps stall current in amperes
   * @param stallTorqueNm stall torque in newton-meters
   * @param freeSpeedAmps current at free speed in amperes
   * @param freeSpeedRpm free speed in revolutions per minute
   * @param referenceVolts reference voltage in volts
   */
  public static MotorDynamics custom(
      double stallAmps,
      double stallTorqueNm,
      double freeSpeedAmps,
      double freeSpeedRpm,
      double referenceVolts) {
    requirePositiveFinite(stallAmps, "stall_amps");
    requirePositiveFinite(stallTorqueNm, "stall_torque_Nm");
    requireNonNegativeFinite(freeSpeedAmps, "free_speed_amps");
    requirePositiveFinite(freeSpeedRpm, "free_speed_rpm");
    if (freeSpeedAmps >= stallAmps) {
      throw new IllegalArgumentException("free_speed_amps must be less than stall_amps");
    }
    double freeSpeedRadPerSec = freeSpeedRpm * 2.0 * Math.PI / 60.0;
    DCMotor model =
        new DCMotor(referenceVolts, stallTorqueNm, stallAmps, freeSpeedAmps, freeSpeedRadPerSec, 1);
    return new MotorDynamics(model, referenceVolts);
  }

  /**
   * Returns output torque after clamping voltage to the motor's reference voltage.
   *
   * @param appliedVolts motor terminal voltage in volts
   * @param angularVelocityRadPerSec motor angular speed in radians per second
   * @return output torque in newton-meters
   */
  public double getTorque(double appliedVolts, double angularVelocityRadPerSec) {
    if (!Double.isFinite(appliedVolts)) {
      throw new IllegalArgumentException("Applied voltage must be finite");
    }
    if (!Double.isFinite(angularVelocityRadPerSec)) {
      throw new IllegalArgumentException("Angular velocity must be finite");
    }
    double voltage = Math.clamp(appliedVolts, -referenceVolts, referenceVolts);
    double current = motor.getCurrent(angularVelocityRadPerSec, voltage);
    return motor.getTorque(current);
  }

  public double referenceVolts() {
    return referenceVolts;
  }

  /** Returns the WPILib motor model used for current and torque calculations. */
  public DCMotor getMotorModel() {
    return motor;
  }

  private static void requirePositiveFinite(double value, String field) {
    if (!Double.isFinite(value) || value <= 0.0) {
      throw new IllegalArgumentException(field + " must be finite and greater than zero");
    }
  }

  private static void requireNonNegativeFinite(double value, String field) {
    if (!Double.isFinite(value) || value < 0.0) {
      throw new IllegalArgumentException(field + " must be finite and non-negative");
    }
  }
}
