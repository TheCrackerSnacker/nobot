package frc.robot.subsystems.drive;

import static frc.robot.generated.TunerConstants.*;
import static org.wpilib.units.Units.KilogramSquareMeters;
import static org.wpilib.units.Units.Meters;
import static org.wpilib.units.Units.Pounds;
import static org.wpilib.units.Units.Volts;

import org.ironmaple.simulation.drivesims.COTS;
import org.ironmaple.simulation.drivesims.configs.DriveTrainSimulationConfig;
import org.ironmaple.simulation.drivesims.configs.SwerveModuleSimulationConfig;
import org.wpilib.math.geometry.Translation2d;
import org.wpilib.math.system.DCMotor;
import org.wpilib.units.measure.Mass;

public class DriveConstants {

  public static final Mass ROBOT_MASS = Pounds.of(110);
  public static final double WHEEL_COF = 1.2;

  /** Returns an array of module translations. */
  public static Translation2d[] getModuleTranslations() {
    return new Translation2d[] {
      new Translation2d(FrontLeft.LocationX, FrontLeft.LocationY),
      new Translation2d(FrontRight.LocationX, FrontRight.LocationY),
      new Translation2d(BackLeft.LocationX, BackLeft.LocationY),
      new Translation2d(BackRight.LocationX, BackRight.LocationY)
    };
  }

  public static final DriveTrainSimulationConfig kMapleSimConfig =
      DriveTrainSimulationConfig.Default()
          .withRobotMass(ROBOT_MASS)
          .withCustomModuleTranslations(getModuleTranslations())
          .withGyro(COTS.ofPigeon2())
          .withSwerveModule(
              new SwerveModuleSimulationConfig(
                  DCMotor.getKrakenX60(1),
                  DCMotor.getKrakenX60(1),
                  BackLeft.DriveMotorGearRatio,
                  BackLeft.SteerMotorGearRatio,
                  Volts.of(BackLeft.DriveFrictionVoltage),
                  Volts.of(BackLeft.SteerFrictionVoltage),
                  Meters.of(BackLeft.WheelRadius),
                  KilogramSquareMeters.of(BackLeft.SteerInertia),
                  WHEEL_COF));
}
