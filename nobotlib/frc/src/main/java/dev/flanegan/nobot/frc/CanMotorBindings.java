package dev.flanegan.nobot.frc;

import com.ctre.phoenix6.hardware.TalonFX;
import com.ctre.phoenix6.hardware.TalonFXS;
import com.ctre.phoenix6.sim.TalonFXSSimState;
import com.ctre.phoenix6.sim.TalonFXSimState;
import com.revrobotics.sim.SparkFlexSim;
import com.revrobotics.sim.SparkMaxSim;
import com.revrobotics.spark.SparkFlex;
import com.revrobotics.spark.SparkMax;
import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.sim.MujocoMotor;
import dev.flanegan.nobot.sim.MujocoSimulation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.wpilib.system.RobotController;

/** Binds configured CAN motors to the vendor controller simulation APIs. */
final class CanMotorBindings {
  private static final double RADIANS_PER_ROTATION = Math.PI * 2.0;
  private static final double SECONDS_PER_MINUTE = 60.0;

  private final MujocoSimulation simulation;
  private final Map<CanDeviceId, CanMotorConfig> configs;
  private final Map<CanDeviceId, MotorBinding> bindings = new LinkedHashMap<>();

  CanMotorBindings(List<CanMotorConfig> configs, MujocoSimulation simulation) {
    this.simulation = Objects.requireNonNull(simulation, "simulation");
    Map<CanDeviceId, CanMotorConfig> configsById = new LinkedHashMap<>();
    for (CanMotorConfig config : configs) {
      configsById.put(config.canDevice(), config);
    }
    this.configs = Map.copyOf(configsById);
  }

  void bind(SparkMax controller) {
    Objects.requireNonNull(controller, "controller");
    CanDeviceId id = new CanDeviceId(controller.getCanPort().name(), controller.getDeviceId());
    CanMotorConfig config = configFor(id);
    ensureUnbound(id);
    SparkMaxSim sim = new SparkMaxSim(controller, config.motor().getMotorModel());
    sim.useDriverStationEnable();
    bind(id, new SparkBinding(config, sim));
  }

  void bind(SparkFlex controller) {
    Objects.requireNonNull(controller, "controller");
    CanDeviceId id = new CanDeviceId(controller.getCanPort().name(), controller.getDeviceId());
    CanMotorConfig config = configFor(id);
    ensureUnbound(id);
    SparkFlexSim sim = new SparkFlexSim(controller, config.motor().getMotorModel());
    sim.useDriverStationEnable();
    bind(id, new SparkBinding(config, sim));
  }

  void bind(TalonFX controller) {
    Objects.requireNonNull(controller, "controller");
    CanDeviceId id = new CanDeviceId(controller.getNetwork().getName(), controller.getDeviceID());
    CanMotorConfig config = configFor(id);
    ensureUnbound(id);
    bind(id, new TalonFxBinding(config, controller.getSimState()));
  }

  void bind(TalonFXS controller) {
    Objects.requireNonNull(controller, "controller");
    CanDeviceId id = new CanDeviceId(controller.getNetwork().getName(), controller.getDeviceID());
    CanMotorConfig config = configFor(id);
    ensureUnbound(id);
    bind(id, new TalonFxsBinding(config, controller.getSimState()));
  }

  void updateMotorInputs() {
    if (bindings.isEmpty()) {
      return;
    }
    double supplyVoltage = RobotController.getBatteryVoltage();
    for (MotorBinding binding : bindings.values()) {
      double volts = binding.appliedVoltage(supplyVoltage);
      double angularVelocity = simulation.getJoint(binding.config().jointName()).velocity();
      binding.motor().setOutput(volts, binding.config().motor().getTorque(volts, angularVelocity));
    }
  }

  void validateAllBound() {
    for (CanDeviceId id : configs.keySet()) {
      if (!bindings.containsKey(id)) {
        throw new IllegalStateException(
            "CAN motor on bus '"
                + id.busName()
                + "' with device id "
                + id.deviceId()
                + " has no bound controller simulation");
      }
    }
  }

  void updateControllerSensors(double elapsedSeconds) {
    if (bindings.isEmpty()) {
      return;
    }
    double supplyVoltage = RobotController.getBatteryVoltage();
    for (MotorBinding binding : bindings.values()) {
      JointState joint = simulation.getJoint(binding.config().jointName());
      binding.updateSensors(joint, supplyVoltage, elapsedSeconds);
    }
  }

  void reset() {
    if (bindings.isEmpty()) {
      return;
    }
    updateControllerSensors(0.0);
  }

  private CanMotorConfig configFor(CanDeviceId id) {
    CanMotorConfig config = configs.get(id);
    if (config == null) {
      throw new IllegalArgumentException(
          "No CAN motor is configured for bus '" + id.busName() + "' device id " + id.deviceId());
    }
    return config;
  }

  private void bind(CanDeviceId id, MotorBinding binding) {
    bindings.put(id, binding);
    JointState joint = simulation.getJoint(binding.config().jointName());
    binding.updateSensors(joint, RobotController.getBatteryVoltage(), 0.0);
  }

  private void ensureUnbound(CanDeviceId id) {
    if (bindings.containsKey(id)) {
      throw new IllegalArgumentException(
          "A CAN controller is already bound for bus '"
              + id.busName()
              + "' device id "
              + id.deviceId());
    }
  }

  private interface MotorBinding {
    CanMotorConfig config();

    MujocoMotor motor();

    double appliedVoltage(double supplyVoltage);

    void updateSensors(JointState joint, double supplyVoltage, double elapsedSeconds);
  }

  private abstract class BaseBinding implements MotorBinding {
    private final CanMotorConfig config;
    private final MujocoMotor motor;

    BaseBinding(CanMotorConfig config) {
      this.config = config;
      this.motor = simulation.getMotor(config.name());
    }

    @Override
    public final CanMotorConfig config() {
      return config;
    }

    @Override
    public final MujocoMotor motor() {
      return motor;
    }
  }

  private final class SparkBinding extends BaseBinding {
    private final com.revrobotics.spark.SparkSim sim;

    SparkBinding(CanMotorConfig config, com.revrobotics.spark.SparkSim sim) {
      super(config);
      this.sim = sim;
    }

    @Override
    public double appliedVoltage(double supplyVoltage) {
      sim.setBusVoltage(supplyVoltage);
      return sim.getAppliedOutput() * supplyVoltage;
    }

    @Override
    public void updateSensors(JointState joint, double supplyVoltage, double elapsedSeconds) {
      if (elapsedSeconds <= 0.0) {
        sim.setPosition(joint.position() / RADIANS_PER_ROTATION);
        sim.setVelocity(toRpm(joint.velocity()));
      } else {
        sim.iterate(toRpm(joint.velocity()), supplyVoltage, elapsedSeconds);
      }
    }
  }

  private final class TalonFxBinding extends BaseBinding {
    private final TalonFXSimState sim;

    TalonFxBinding(CanMotorConfig config, TalonFXSimState sim) {
      super(config);
      this.sim = sim;
    }

    @Override
    public double appliedVoltage(double supplyVoltage) {
      sim.setSupplyVoltage(supplyVoltage);
      return sim.getMotorVoltage();
    }

    @Override
    public void updateSensors(JointState joint, double supplyVoltage, double elapsedSeconds) {
      sim.setSupplyVoltage(supplyVoltage);
      sim.setRawRotorPosition(joint.position() / RADIANS_PER_ROTATION);
      sim.setRotorVelocity(joint.velocity() / RADIANS_PER_ROTATION);
    }
  }

  private final class TalonFxsBinding extends BaseBinding {
    private final TalonFXSSimState sim;

    TalonFxsBinding(CanMotorConfig config, TalonFXSSimState sim) {
      super(config);
      this.sim = sim;
    }

    @Override
    public double appliedVoltage(double supplyVoltage) {
      sim.setSupplyVoltage(supplyVoltage);
      return sim.getMotorVoltage();
    }

    @Override
    public void updateSensors(JointState joint, double supplyVoltage, double elapsedSeconds) {
      sim.setSupplyVoltage(supplyVoltage);
      sim.setRawRotorPosition(joint.position() / RADIANS_PER_ROTATION);
      sim.setRotorVelocity(joint.velocity() / RADIANS_PER_ROTATION);
    }
  }

  private static double toRpm(double radiansPerSecond) {
    return radiansPerSecond * SECONDS_PER_MINUTE / RADIANS_PER_ROTATION;
  }
}
