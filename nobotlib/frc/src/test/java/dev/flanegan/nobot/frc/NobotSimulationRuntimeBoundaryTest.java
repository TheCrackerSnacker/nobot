package dev.flanegan.nobot.frc;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ctre.phoenix6.hardware.TalonFX;
import com.ctre.phoenix6.hardware.TalonFXS;
import com.revrobotics.spark.SparkFlex;
import com.revrobotics.spark.SparkMax;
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

  @Test
  void exposesBindingsForSupportedCanControllers() {
    assertDoesNotThrow(() -> NobotSimulation.class.getMethod("bindSparkMax", SparkMax.class));
    assertDoesNotThrow(() -> NobotSimulation.class.getMethod("bindSparkFlex", SparkFlex.class));
    assertDoesNotThrow(() -> NobotSimulation.class.getMethod("bindTalonFX", TalonFX.class));
    assertDoesNotThrow(() -> NobotSimulation.class.getMethod("bindTalonFXS", TalonFXS.class));
  }
}
