package dev.flanegan.nobot.frc.devices;

import com.revrobotics.spark.SparkBase;
import com.revrobotics.spark.SparkSim;
import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.MotorDynamics;

public final class SparkDevice<T extends SparkBase> extends CanMotorDevice<T> {
  public SparkDevice(AvionicsID aid, String jointName, MotorDynamics motor) {
    super(aid, jointName, motor);
  }

  @Override
  protected MotorAdapter createAdapter(T controller) {
    SparkSim sim = new SparkSim(controller, motorDynamics().getMotorModel());
    sim.useDriverStationEnable();
    return new MotorAdapter() {
      @Override
      public double appliedVoltage(double supplyVoltage) {
        sim.setBusVoltage(supplyVoltage);
        return sim.getAppliedOutput() * supplyVoltage;
      }

      @Override
      public void updateSensors(JointState joint, double supplyVoltage, double elapsedSeconds) {
        if (elapsedSeconds <= 0.0) {
          sim.setPosition(joint.position() / MotorUnits.RADIANS_PER_ROTATION);
          sim.setVelocity(MotorUnits.toRpm(joint.velocity()));
        } else {
          sim.iterate(MotorUnits.toRpm(joint.velocity()), supplyVoltage, elapsedSeconds);
        }
      }
    };
  }
}
