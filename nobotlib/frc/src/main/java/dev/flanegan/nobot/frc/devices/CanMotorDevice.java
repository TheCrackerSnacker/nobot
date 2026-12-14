package dev.flanegan.nobot.frc.devices;

import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.MotorDynamics;

public abstract class CanMotorDevice<T> extends MotorDevice<T> {
  private MotorAdapter adapter;

  protected CanMotorDevice(AvionicsID aid, String jointName, MotorDynamics motor) {
    super(aid, jointName, motor);
  }

  @Override
  public final boolean requiresRegistration() {
    return true;
  }

  @Override
  public final void bind(T device) {
    if (adapter != null) {
      throw new IllegalArgumentException("A vendor device is already bound to " + aid());
    }
    MotorAdapter newAdapter = createAdapter(device);
    adapter = newAdapter;
    try {
      updateSensors(0.0);
    } catch (RuntimeException exception) {
      adapter = null;
      throw exception;
    }
  }

  @Override
  protected final double appliedVoltage(double supplyVoltage) {
    return requireAdapter().appliedVoltage(supplyVoltage);
  }

  @Override
  protected final void updateControllerSensors(
      JointState joint, double supplyVoltage, double elapsedSeconds) {
    requireAdapter().updateSensors(joint, supplyVoltage, elapsedSeconds);
  }

  protected abstract MotorAdapter createAdapter(T device);

  private MotorAdapter requireAdapter() {
    if (adapter == null) {
      throw new IllegalStateException("No runtime controller is bound to " + aid());
    }
    return adapter;
  }
}
