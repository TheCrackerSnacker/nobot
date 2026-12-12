package frc.robot.subsystems.drive;

import static org.wpilib.units.Units.RadiansPerSecond;

import frc.robot.util.PhoenixUtil;
import org.ironmaple.simulation.drivesims.GyroSimulation;
import org.wpilib.math.geometry.Rotation2d;
import org.wpilib.math.util.Units;

public class GyroIOSim implements GyroIO {

  private final GyroSimulation gyroSimulation;

  public GyroIOSim(GyroSimulation gyroSimulation) {
    this.gyroSimulation = gyroSimulation;
  }

  @Override
  public void resetGyro() {
    gyroSimulation.setRotation(Rotation2d.fromDegrees(0.0));
  }

  @Override
  public void updateInputs(GyroInputs inputs) {
    inputs.connected = true;
    inputs.yawPosition = gyroSimulation.getGyroReading();
    inputs.yawVelocityRadPerSec =
        Units.degreesToRadians(gyroSimulation.getMeasuredAngularVelocity().in(RadiansPerSecond));
    inputs.odometryYawTimestamps = PhoenixUtil.getSimulationOdometryTimeStamps();
    inputs.odometryYawPositions = gyroSimulation.getCachedGyroReadings();
  }
}
