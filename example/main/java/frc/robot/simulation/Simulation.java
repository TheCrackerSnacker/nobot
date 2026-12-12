package frc.robot.simulation;

import org.ironmaple.simulation.SimulatedArena;
import org.ironmaple.simulation.drivesims.AbstractDriveTrainSimulation;
import org.ironmaple.simulation.seasonspecific.rebuilt2026.Arena2026Rebuilt;
import org.littletonrobotics.junction.Logger;

public class Simulation {
  private SimulatedArena arena;
  private AbstractDriveTrainSimulation drivetrain;
  private static Simulation instance;

  private Simulation() {
    arena = new Arena2026Rebuilt();
  }

  public static Simulation getInstance() {
    if (instance == null) {
      instance = new Simulation();
    }
    return instance;
  }

  public SimulatedArena getArena() {
    if (arena == null) {
      arena = new Arena2026Rebuilt(false);
    }
    return arena;
  }

  public void setDrivetrain(AbstractDriveTrainSimulation newDrivetrain) {
    drivetrain = newDrivetrain;
    arena.addDriveTrainSimulation(drivetrain);
  }

  public void periodic() {
    arena.simulationPeriodic();
    Logger.recordOutput("Simulation/Position", drivetrain.getSimulatedDriveTrainPose());
  }
}
