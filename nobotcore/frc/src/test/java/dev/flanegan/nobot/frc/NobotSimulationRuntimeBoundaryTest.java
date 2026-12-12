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
}
