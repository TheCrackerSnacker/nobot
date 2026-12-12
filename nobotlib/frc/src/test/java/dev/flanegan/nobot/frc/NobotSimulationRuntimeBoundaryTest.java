package dev.flanegan.nobot.frc;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class NobotSimulationRuntimeBoundaryTest {
  @Test
  void simulationFacadeCanBeLoadedWithoutMuJoCoRuntime() {
    assertDoesNotThrow(() -> Class.forName(NobotSimulation.class.getName()));
    assertThrows(
        ClassNotFoundException.class,
        () -> Class.forName("dev.flanegan.nobot.sim.MujocoSimulation"));
  }

  @Test
  void deviceBindingCoordinatorsCanBeLoadedWithoutMuJoCoRuntime() {
    assertDoesNotThrow(() -> Class.forName("dev.flanegan.nobot.frc.PwmMotorBindings"));
    assertDoesNotThrow(() -> Class.forName("dev.flanegan.nobot.frc.EncoderBindings"));
    assertDoesNotThrow(() -> Class.forName("dev.flanegan.nobot.frc.LimitSwitchBindings"));
  }
}
