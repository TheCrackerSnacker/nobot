package dev.flanegan.nobot.frc.devices;

import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.core.MotorConfig;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.MotorDynamics;
import dev.flanegan.nobot.frc.NobotDevice;
import dev.flanegan.nobot.sim.MujocoSimulation;

import java.util.List;
import org.wpilib.system.RobotController;

public abstract class MotorDevice<T> implements NobotDevice<T> {
  private final AvionicsID aid;
  private final String jointName;
  private final MotorDynamics motor;
  private final String motorName;
  private MujocoSimulation mjSim;

  protected MotorDevice(AvionicsID aid, String jointName, MotorDynamics motor) {
    this.aid = aid;
    this.jointName = jointName;
    this.motor = motor;
    motorName = aid.toString();
  }

  @Override
  public final AvionicsID aid() {
    return aid;
  }

  @Override
  public final List<MotorConfig> motorConfigs() {
    return List.of(new MotorConfig(motorName, jointName));
  }

  @Override
  public void bindToMujoco(MujocoSimulation mjSim) {
    this.mjSim = mjSim;
    mjSim.getMotor(motorName);
  }

  @Override
  public final void applyInputs() {
    MujocoSimulation map = requireMujocoMap();
    double supplyVoltage = RobotController.getBatteryVoltage();
    double volts = appliedVoltage(supplyVoltage);
    JointState joint = map.getJoint(jointName);
    map.getMotor(motorName).setOutput(volts, motor.getTorque(volts, joint.velocity()));
  }

  @Override
  public final void updateSensors(double elapsedSeconds) {
    updateControllerSensors(
        requireMujocoMap().getJoint(jointName),
        RobotController.getBatteryVoltage(),
        elapsedSeconds);
  }

  protected final MotorDynamics motorDynamics() {
    return motor;
  }

  protected final MujocoSimulation requireMujocoMap() {
    if (mjSim == null) {
      throw new IllegalStateException("Device " + aid + " has not been bound to MuJoCo");
    }
    return mjSim;
  }

  protected abstract double appliedVoltage(double supplyVoltage);

  protected abstract void updateControllerSensors(
      JointState joint, double supplyVoltage, double elapsedSeconds);
}
