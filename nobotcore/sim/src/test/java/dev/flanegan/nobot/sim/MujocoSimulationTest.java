package dev.flanegan.nobot.sim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.flanegan.nobot.core.BodyPose;
import dev.flanegan.nobot.core.MotorConfig;
import dev.flanegan.nobot.core.MotorState;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mujoco.MuJoCoLib;

class MujocoSimulationTest {
    private static final Path SCENE = Path.of("..", "..", "scene.xml");
    private static final List<MotorConfig> MOTORS = List.of(
            new MotorConfig("wheel_left", "wheel_left", 12.0, 1.2),
            new MotorConfig("wheel_right", "wheel_right", 12.0, 1.2),
            new MotorConfig("pinion", "pinion", 12.0, 1.2));

    @Test
    void loadsModelWithoutExporterPositionActuators() throws IOException {
        try (MujocoSimulation simulation = new MujocoSimulation(SCENE, MOTORS)) {
            assertEquals(3, simulation.getMotorNames().size());
            assertEquals(0, simulation.getModelForTesting().nu());
            assertTrue(simulation.getMotorNames().containsAll(List.of("pinion", "wheel_left", "wheel_right")));
        }
    }

    @Test
    void clampsVoltageAndAppliesTorqueToTheJointDof() throws IOException {
        try (MujocoSimulation simulation = new MujocoSimulation(SCENE, MOTORS)) {
            MujocoMotor pinion = simulation.getMotor("pinion");
            pinion.setVoltage(24.0);
            assertEquals(12.0, pinion.getVoltage());
            assertEquals(1.2, pinion.getTorque(), 1e-12);

            simulation.step();

            int pinionJoint = jointId(simulation, "pinion");
            int dof = simulation.getModelForTesting().jnt_dofadr().get(pinionJoint);
            assertEquals(1.2, simulation.getDataForTesting().qfrc_applied().get(dof), 1e-12);
        }
    }

    @Test
    void advancesInFixedStepsAndCarriesRemainder() throws IOException {
        try (MujocoSimulation simulation = new MujocoSimulation(SCENE, MOTORS)) {
            double timestep = simulation.getTimestep();
            assertEquals(2, simulation.advance(2.5 * timestep));
            assertEquals(2.0 * timestep, simulation.getTime(), 1e-12);
            assertEquals(1, simulation.advance(0.5 * timestep));
            assertEquals(3.0 * timestep, simulation.getTime(), 1e-12);
            assertEquals(0, simulation.advance(0.25 * timestep));
        }
    }

    @Test
    void resetClearsTimeMotorVoltageAndState() throws IOException {
        try (MujocoSimulation simulation = new MujocoSimulation(SCENE, MOTORS)) {
            simulation.getMotor("pinion").setVoltage(12.0);
            simulation.advance(simulation.getTimestep() * 20);
            assertTrue(Math.abs(simulation.getJoint("pinion").position()) > 0.0);

            simulation.reset();

            assertEquals(0.0, simulation.getTime(), 1e-12);
            assertEquals(0.0, simulation.getMotor("pinion").getVoltage(), 0.0);
            assertEquals(0.0, simulation.getMotor("pinion").getTorque(), 0.0);
            assertEquals(0.0, simulation.getJoint("pinion").position(), 1e-12);
            assertEquals(0.0, simulation.getJoint("pinion").velocity(), 1e-12);
            assertEquals(0, simulation.advance(simulation.getTimestep() * 0.5));
        }
    }

    @Test
    void preservesTheJointEqualityConstraintsAndTheirCoupling() throws IOException {
        try (MujocoSimulation simulation = new MujocoSimulation(SCENE, MOTORS)) {
            assertEquals(3, simulation.getModelForTesting().neq());
            for (int i = 0; i < simulation.getModelForTesting().neq(); i++) {
                assertEquals(MuJoCoLib.mjEQ_JOINT, simulation.getModelForTesting().eq_type().get(i));
            }

            double initialPinion = simulation.getJoint("pinion").position();
            double initialRack = simulation.getJoint("rack").position();
            simulation.getMotor("pinion").setVoltage(12.0);
            simulation.advance(simulation.getTimestep() * 100);

            double pinion = simulation.getJoint("pinion").position();
            double rack = simulation.getJoint("rack").position();
            assertTrue(Math.abs(pinion - initialPinion) > 1e-7, "pinion did not move");
            assertTrue(Math.abs(rack - initialRack) > 1e-7, "rack did not move with pinion");
            assertTrue(rack >= -0.044958 - 1e-5 && rack <= 0.000762 + 1e-5,
                    "rack exceeded its model joint limits: " + rack);
        }
    }

    @Test
    void rejectsSlideJointMotorsAndInvalidCommands() throws IOException {
        assertThrows(
                IllegalArgumentException.class,
                () -> new MujocoSimulation(
                        SCENE,
                        List.of(new MotorConfig("rack", "rack", 12.0, 1.0))));

        try (MujocoSimulation simulation = new MujocoSimulation(SCENE, MOTORS)) {
            assertThrows(IllegalArgumentException.class, () -> simulation.getMotor("missing"));
            assertThrows(IllegalArgumentException.class, () -> simulation.advance(-0.1));
            assertThrows(IllegalArgumentException.class, () -> simulation.advance(Double.NaN));
            assertThrows(IllegalArgumentException.class,
                    () -> simulation.getMotor("pinion").setVoltage(Double.POSITIVE_INFINITY));
        }
    }

    @Test
    void rejectsDuplicateMotorNamesBeforeLoadingModel() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new MujocoSimulation(
                        SCENE,
                        List.of(
                                new MotorConfig("duplicate", "wheel_left", 12.0, 1.0),
                                new MotorConfig("duplicate", "wheel_right", 12.0, 1.0))));
    }

    @Test
    void exposesBodyPoseAndMotorState() throws IOException {
        try (MujocoSimulation simulation = new MujocoSimulation(SCENE, MOTORS)) {
            BodyPose pose = simulation.getBody("body");
            assertTrue(Double.isFinite(pose.x()));
            assertTrue(Double.isFinite(pose.y()));
            assertTrue(Double.isFinite(pose.z()));
            assertTrue(Double.isFinite(pose.yaw()));

            MotorState state = simulation.getMotorState("pinion");
            assertEquals("pinion", state.name());
            assertEquals(0.0, state.voltage(), 0.0);
        }
    }

    private static int jointId(MujocoSimulation simulation, String name) {
        var model = simulation.getModelForTesting();
        var names = model.names();
        for (int i = 0; i < model.njnt(); i++) {
            int address = model.name_jntadr().get(i);
            if (name.equals(names.getPointer(address).getString())) {
                return i;
            }
        }
        throw new AssertionError("Joint not found: " + name);
    }
}
