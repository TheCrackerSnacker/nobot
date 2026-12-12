package dev.flanegan.nobot.sim;

import dev.flanegan.nobot.core.BodyPose;
import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.core.MotorConfig;
import dev.flanegan.nobot.core.MotorState;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import org.mujoco.MuJoCoLib;
import org.mujoco.MuJoCoLib.mjData;
import org.mujoco.MuJoCoLib.mjModel;
import org.mujoco.MuJoCoModelManager;

/**
 * An in-process MuJoCo simulation.
 *
 * <p>Use instances sequentially from one thread. This class is not thread-safe.
 */
public final class MujocoSimulation implements AutoCloseable {
    private final MuJoCoModelManager manager;
    private final Map<String, MujocoMotor> motors;
    private final double timestep;
    private double accumulatedSeconds;
    private boolean closed;

    public MujocoSimulation(Path modelPath, List<MotorConfig> motorConfigs) throws IOException {
        if (motorConfigs == null) {
            throw new IllegalArgumentException("Motor configurations must not be null");
        }

        Set<String> motorNames = new HashSet<>();
        Set<String> motorJoints = new HashSet<>();
        for (MotorConfig config : motorConfigs) {
            if (config == null) {
                throw new IllegalArgumentException("Motor configuration must not be null");
            }
            if (!motorNames.add(config.name())) {
                throw new IllegalArgumentException("Duplicate motor name: " + config.name());
            }
            if (!motorJoints.add(config.jointName())) {
                throw new IllegalArgumentException("More than one motor is configured for joint: "
                        + config.jointName());
            }
        }

        manager = MujocoModelLoader.load(modelPath);
        try {
            mjModel model = manager.getModel();
            Map<String, MujocoMotor> boundMotors = new LinkedHashMap<>();
            Set<Integer> motorDofs = new HashSet<>();
            for (MotorConfig config : motorConfigs) {
                MujocoMotor motor = new MujocoMotor(config, model);
                if (!motorDofs.add(motor.getDofAddress())) {
                    throw new IllegalArgumentException(
                            "Multiple motors resolve to the same MuJoCo degree of freedom");
                }
                boundMotors.put(config.name(), motor);
            }
            motors = Collections.unmodifiableMap(new LinkedHashMap<>(boundMotors));
            timestep = manager.getTimestepSeconds();
            MuJoCoLib.mj_forward(model, manager.getData());
        } catch (RuntimeException exception) {
            manager.close();
            throw exception;
        }
    }

    public double getTimestep() {
        ensureOpen();
        return timestep;
    }

    public double getTime() {
        ensureOpen();
        return manager.getCurrentSimulationTimeSeconds();
    }

    public void step() {
        ensureOpen();
        mjData data = manager.getData();
        for (MujocoMotor motor : motors.values()) {
            motor.apply(data);
        }
        manager.step();
    }

    public int advance(double seconds) {
        ensureOpen();
        if (!Double.isFinite(seconds) || seconds < 0.0) {
            throw new IllegalArgumentException("Advance duration must be finite and non-negative");
        }
        accumulatedSeconds += seconds;
        int steps = 0;
        while (accumulatedSeconds + timestep * 1e-12 >= timestep) {
            step();
            accumulatedSeconds -= timestep;
            steps++;
        }
        return steps;
    }

    public void reset() {
        ensureOpen();
        MuJoCoLib.mj_resetData(manager.getModel(), manager.getData());
        for (MujocoMotor motor : motors.values()) {
            motor.zero();
        }
        accumulatedSeconds = 0.0;
        MuJoCoLib.mj_forward(manager.getModel(), manager.getData());
    }

    public MujocoMotor getMotor(String name) {
        ensureOpen();
        MujocoMotor motor = motors.get(name);
        if (motor == null) {
            throw new IllegalArgumentException("Motor not found: " + name);
        }
        return motor;
    }

    public MotorState getMotorState(String name) {
        ensureOpen();
        return getMotor(name).getState(manager.getData());
    }

    public List<String> getMotorNames() {
        ensureOpen();
        return List.copyOf(motors.keySet());
    }

    public JointState getJoint(String name) {
        ensureOpen();
        int jointId = manager.getJointIndex(name);
        mjModel model = manager.getModel();
        int qposAddress = model.jnt_qposadr().get(jointId);
        int dofAddress = model.jnt_dofadr().get(jointId);
        return new JointState(
                manager.getData().qpos().get(qposAddress),
                manager.getData().qvel().get(dofAddress));
    }

    public BodyPose getBody(String name) {
        ensureOpen();
        int bodyId = manager.getBodyIndex(name);
        mjData data = manager.getData();
        double x = data.xpos().get(bodyId * 3);
        double y = data.xpos().get(bodyId * 3 + 1);
        double z = data.xpos().get(bodyId * 3 + 2);

        double w = data.xquat().get(bodyId * 4);
        double qx = data.xquat().get(bodyId * 4 + 1);
        double qy = data.xquat().get(bodyId * 4 + 2);
        double qz = data.xquat().get(bodyId * 4 + 3);
        double yaw = Math.atan2(
                2.0 * (w * qz + qx * qy),
                1.0 - 2.0 * (qy * qy + qz * qz));
        return new BodyPose(x, y, z, yaw);
    }

    mjData getDataForTesting() {
        ensureOpen();
        return manager.getData();
    }

    mjModel getModelForTesting() {
        ensureOpen();
        return manager.getModel();
    }

    /**
     * Runs a short visualization callback with access to the live native state.
     *
     * <p>The MuJoCo pointers are valid only while this callback runs. Do not retain
     * them or mutate the model/data from the callback. The callback must run
     * sequentially with all other access to this simulation.
     */
    public void withNativeState(BiConsumer<mjModel, mjData> renderer) {
        ensureOpen();
        Objects.requireNonNull(renderer, "renderer");
        renderer.accept(manager.getModel(), manager.getData());
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            manager.close();
        }
    }

    private void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("Simulation is closed");
        }
    }
}
