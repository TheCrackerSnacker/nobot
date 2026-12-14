package dev.flanegan.nobot.frc.devices;

import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.NobotDevice;
import dev.flanegan.nobot.sim.MujocoSimulation;

public abstract class SimpleDevice<T> implements NobotDevice<T> {
  private final AvionicsID aid;
  private final String jointName;
  private MujocoSimulation mjSim;

  protected SimpleDevice(AvionicsID aid, String jointName) {
    this.aid = aid;
    this.jointName = jointName;
  }

  @Override
  public final AvionicsID aid() {
    return aid;
  }

  @Override
  public void bindToMujoco(MujocoSimulation mjSim) {
    this.mjSim = mjSim;
    mjSim.getJoint(jointName);
  }

  protected final String jointName() {
    return jointName;
  }

  protected final MujocoSimulation requireMujocoSim() {
    if (mjSim == null) {
      throw new IllegalStateException("Device " + aid + " has not been bound to MuJoCo");
    }
    return mjSim;
  }
}
