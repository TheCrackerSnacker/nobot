package dev.flanegan.nobot.frc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MotorDynamicsTest {
  @Test
  void calculatesCustomMotorTorqueAcrossItsSpeedRange() {
    MotorDynamics motor = MotorDynamics.custom(100.0, 2.0, 1.5, 6000.0, 12.0);
    double freeSpeedRadPerSec = 6000.0 * 2.0 * Math.PI / 60.0;

    assertEquals(2.0, motor.getTorque(12.0, 0.0), 1e-12);
    assertEquals(0.03, motor.getTorque(12.0, freeSpeedRadPerSec), 1e-12);
    assertEquals(0.0, motor.getTorque(0.0, 0.0), 0.0);
    assertEquals(-2.0, motor.getTorque(-12.0, 0.0), 1e-12);
  }

  @Test
  void clampsVoltageAtReferenceVoltageAndUsesOptionalCustomReference() {
    MotorDynamics motor = MotorDynamics.custom(100.0, 2.0, 1.5, 6000.0, 6.0);

    assertEquals(6.0, motor.referenceVolts());
    assertEquals(motor.getTorque(6.0, 0.0), motor.getTorque(12.0, 0.0), 0.0);
  }

  @Test
  void resolvesBuiltInAliasesToEquivalentWpilibModels() {
    MotorDynamics talonFx = MotorDynamics.resolve("talon_fx");
    MotorDynamics falcon = MotorDynamics.resolve("Falcon_500");

    assertEquals(talonFx.getTorque(12.0, 0.0), falcon.getTorque(12.0, 0.0), 0.0);
    assertTrue(MotorDynamics.builtInTypes().contains("talon_fx"));
    assertThrows(IllegalArgumentException.class, () -> MotorDynamics.resolve("unknown"));
  }

  @Test
  void defaultsTheJavaCustomFactoryReferenceVoltageToTwelveVolts() {
    MotorDynamics motor = MotorDynamics.custom(100.0, 2.0, 1.5, 6000.0);

    assertEquals(12.0, motor.referenceVolts());
  }

  @Test
  void rejectsInvalidMotorDatasheetValues() {
    assertThrows(
        IllegalArgumentException.class, () -> MotorDynamics.custom(0.0, 2.0, 1.0, 6000.0, 12.0));
    assertThrows(
        IllegalArgumentException.class,
        () -> MotorDynamics.custom(100.0, 2.0, 100.0, 6000.0, 12.0));
    assertThrows(
        IllegalArgumentException.class, () -> MotorDynamics.custom(100.0, 2.0, 1.0, 6000.0, 0.0));
  }
}
