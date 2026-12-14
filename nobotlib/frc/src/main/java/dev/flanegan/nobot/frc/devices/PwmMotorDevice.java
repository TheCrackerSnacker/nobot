package dev.flanegan.nobot.frc.devices;

import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.MotorDynamics;
import dev.flanegan.nobot.sim.MujocoSimulation;

import org.wpilib.simulation.PWMMotorControllerSim;

public final class PwmMotorDevice extends MotorDevice<Object> {
  private final int port;
  private PWMMotorControllerSim sim;

  public PwmMotorDevice(AvionicsID aid, int port, String jointName, MotorDynamics motor) {
    super(aid, jointName, motor);
    this.port = port;
  }

  @Override
  public void bindToMujoco(MujocoSimulation map) {
    super.bindToMujoco(map);
    sim = new PWMMotorControllerSim(port);
  }

  @Override
  protected double appliedVoltage(double supplyVoltage) {
    return requireSim().getThrottle() * motorDynamics().referenceVolts();
  }

  @Override
  protected void updateControllerSensors(
      JointState joint, double supplyVoltage, double elapsedSeconds) {}

  private PWMMotorControllerSim requireSim() {
    if (sim == null) {
      throw new IllegalStateException("PWM motor has not been bound to MuJoCo");
    }
    return sim;
  }
}
