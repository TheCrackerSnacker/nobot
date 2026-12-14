package dev.flanegan.nobot.frc.devices;

import dev.flanegan.nobot.core.JointState;

public interface MotorAdapter {
  double appliedVoltage(double supplyVoltage);

  void updateSensors(JointState joint, double supplyVoltage, double elapsedSeconds);
}
