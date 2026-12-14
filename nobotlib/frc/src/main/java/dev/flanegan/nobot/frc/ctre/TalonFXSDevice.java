package dev.flanegan.nobot.frc.ctre;

import com.ctre.phoenix6.hardware.TalonFXS;
import com.ctre.phoenix6.sim.TalonFXSSimState;
import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.MotorDynamics;
import dev.flanegan.nobot.frc.devices.CanMotorDevice;
import dev.flanegan.nobot.frc.devices.MotorAdapter;
import dev.flanegan.nobot.frc.devices.MotorUnits;

public final class TalonFXSDevice extends CanMotorDevice<TalonFXS> {
  public TalonFXSDevice(AvionicsID aid, String jointName, MotorDynamics motor) {
    super(aid, jointName, motor);
  }

  @Override
  protected MotorAdapter createAdapter(TalonFXS controller) {
    TalonFXSSimState sim = controller.getSimState();
    return new MotorAdapter() {
      @Override
      public double appliedVoltage(double supplyVoltage) {
        sim.setSupplyVoltage(supplyVoltage);
        return sim.getMotorVoltage();
      }

      @Override
      public void updateSensors(JointState joint, double supplyVoltage, double elapsedSeconds) {
        sim.setSupplyVoltage(supplyVoltage);
        sim.setRawRotorPosition(joint.position() / MotorUnits.RADIANS_PER_ROTATION);
        sim.setRotorVelocity(joint.velocity() / MotorUnits.RADIANS_PER_ROTATION);
      }
    };
  }
}
