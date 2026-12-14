package dev.flanegan.nobot.frc.devices;

import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.sim.MujocoSimulation;

import org.wpilib.simulation.EncoderSim;

public final class EncoderDevice extends SimpleDevice<Object> {
  private final int channelA;
  private final double distancePerJointUnit;
  private EncoderSim sim;

  public EncoderDevice(
      AvionicsID aid, int channelA, String jointName, double distancePerJointUnit) {
    super(aid, jointName);
    if (!Double.isFinite(distancePerJointUnit) || distancePerJointUnit <= 0.0) {
      throw new IllegalArgumentException("distance_per_joint_unit must be finite and positive");
    }
    this.channelA = channelA;
    this.distancePerJointUnit = distancePerJointUnit;
  }

  @Override
  public void bindToMujoco(MujocoSimulation mjSim) {
    super.bindToMujoco(mjSim);
    sim = EncoderSim.createForChannel(channelA);
  }

  @Override
  public void updateSensors(double elapsedSeconds) {
    JointState joint = requireMujocoSim().getJoint(jointName());
    requireSim().setDistance(joint.position() * distancePerJointUnit);
    requireSim().setRate(joint.velocity() * distancePerJointUnit);
  }

  @Override
  public void applyInputs() {}

  private EncoderSim requireSim() {
    if (sim == null) {
      throw new IllegalStateException("Encoder has not been bound to MuJoCo");
    }
    return sim;
  }
}
