package frc.robot.factory;

import frc.robot.Constants;
import frc.robot.generated.TunerConstants;
import frc.robot.simulation.Simulation;
import frc.robot.subsystems.drive.Drive;
import frc.robot.subsystems.drive.DriveConstants;
import frc.robot.subsystems.drive.GyroIO;
import frc.robot.subsystems.drive.GyroIOPigeon2;
import frc.robot.subsystems.drive.GyroIOSim;
import frc.robot.subsystems.drive.ModuleIO;
import frc.robot.subsystems.drive.ModuleIOTalonFX;
import frc.robot.subsystems.drive.ModuleIOTalonFXSim;
import org.ironmaple.simulation.drivesims.SwerveDriveSimulation;
import org.ironmaple.simulation.drivesims.SwerveModuleSimulation;
import org.wpilib.math.geometry.Pose2d;
import org.wpilib.math.geometry.Rotation2d;

public class DriveFactory {

  public static Drive createDrive(Constants.Mode mode) {
    return switch (mode) {
      case REAL ->
          new Drive(
              new GyroIOPigeon2(),
              new ModuleIOTalonFX(TunerConstants.FrontLeft),
              new ModuleIOTalonFX(TunerConstants.FrontRight),
              new ModuleIOTalonFX(TunerConstants.BackLeft),
              new ModuleIOTalonFX(TunerConstants.BackRight));
      case SIM -> createSimDrive();
      case REPLAY ->
          new Drive(
              new GyroIO() {},
              new ModuleIO() {},
              new ModuleIO() {},
              new ModuleIO() {},
              new ModuleIO() {});
    };
  }

  private static Drive createSimDrive() {
    SwerveDriveSimulation sim =
        new SwerveDriveSimulation(DriveConstants.kMapleSimConfig, Pose2d.ZERO);
    sim.setSimulationWorldPose(new Pose2d(2, 2, Rotation2d.ZERO));
    Simulation.getInstance().setDrivetrain(sim);
    SwerveModuleSimulation[] modules = sim.getModules();
    return new Drive(
        new GyroIOSim(sim.getGyroSimulation()),
        new ModuleIOTalonFXSim(TunerConstants.FrontLeft, modules[0]),
        new ModuleIOTalonFXSim(TunerConstants.FrontRight, modules[1]),
        new ModuleIOTalonFXSim(TunerConstants.BackLeft, modules[2]),
        new ModuleIOTalonFXSim(TunerConstants.BackRight, modules[3]));
  }
}
