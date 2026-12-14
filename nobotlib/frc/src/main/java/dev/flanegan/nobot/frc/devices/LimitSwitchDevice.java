package dev.flanegan.nobot.frc.devices;

import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.sim.MujocoSimulation;

import org.wpilib.simulation.DIOSim;

public final class LimitSwitchDevice extends SimpleDevice<Object> {
  private final int port;
  private final double thresholdPosition;
  private final TriggerWhen triggerWhen;
  private final boolean activeValue;
  private DIOSim sim;

  public LimitSwitchDevice(
      AvionicsID aid,
      int port,
      String jointName,
      double thresholdPosition,
      TriggerWhen triggerWhen,
      boolean activeValue) {
    super(aid, jointName);
    this.port = port;
    this.thresholdPosition = thresholdPosition;
    this.triggerWhen = triggerWhen;
    this.activeValue = activeValue;
  }

  @Override
  public void bindToMujoco(MujocoSimulation mjSim) {
    super.bindToMujoco(mjSim);
    sim = new DIOSim(port);
  }

  @Override
  public void updateSensors(double elapsedSeconds) {
    double position = requireMujocoSim().getJoint(jointName()).position();
    boolean triggered =
        switch (triggerWhen) {
          case AT_OR_BELOW -> position <= thresholdPosition;
          case AT_OR_ABOVE -> position >= thresholdPosition;
        };
    requireSim().setValue(triggered == activeValue);
  }

  @Override
  public void applyInputs() {}

  private DIOSim requireSim() {
    if (sim == null) {
      throw new IllegalStateException("Limit switch has not been bound to MuJoCo");
    }
    return sim;
  }
}
