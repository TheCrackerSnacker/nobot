package dev.flanegan.nobot.sim;

import dev.flanegan.nobot.core.MotorConfig;
import dev.flanegan.nobot.core.MotorState;
import org.mujoco.MuJoCoLib;
import org.mujoco.MuJoCoLib.mjData;
import org.mujoco.MuJoCoLib.mjModel;

public final class MujocoMotor {
    private final MotorConfig config;
    private final int dofAddress;
    private final int qposAddress;
    private volatile double voltage;

    MujocoMotor(MotorConfig config, mjModel model) {
        this.config = config;

        int jointId = findJointId(model, config.jointName());
        if (jointId < 0) {
            throw new IllegalArgumentException(
                    "Joint '" + config.jointName() + "' for motor '" + config.name()
                            + "' was not found");
        }
        if (model.jnt_type().get(jointId) != MuJoCoLib.mjJNT_HINGE) {
            throw new IllegalArgumentException(
                    "Motor '" + config.name() + "' requires hinge joint '"
                            + config.jointName() + "'");
        }

        this.dofAddress = model.jnt_dofadr().get(jointId);
        this.qposAddress = model.jnt_qposadr().get(jointId);
    }

    private static int findJointId(mjModel model, String jointName) {
        var names = model.names();
        var addresses = model.name_jntadr();
        for (int i = 0; i < model.njnt(); i++) {
            int address = addresses.get(i);
            String name = names.getPointer(address).getString();
            if (jointName.equals(name)) {
                return i;
            }
        }
        return -1;
    }

    public String getName() {
        return config.name();
    }

    public String getJointName() {
        return config.jointName();
    }

    public double getMaxVoltage() {
        return config.maxVoltage();
    }

    public double getMaxTorque() {
        return config.maxTorque();
    }

    public double getVoltage() {
        return voltage;
    }

    public double getTorque() {
        return voltage * config.maxTorque() / config.maxVoltage();
    }

    public void setVoltage(double volts) {
        if (!Double.isFinite(volts)) {
            throw new IllegalArgumentException("Motor voltage must be finite");
        }
        voltage = Math.clamp(volts, -config.maxVoltage(), config.maxVoltage());
    }

    void zero() {
        voltage = 0.0;
    }

    void apply(mjData data) {
        data.qfrc_applied().put(dofAddress, getTorque());
    }

    MotorState getState(mjData data) {
        return new MotorState(
                config.name(),
                voltage,
                getTorque(),
                data.qpos().get(qposAddress),
                data.qvel().get(dofAddress));
    }

    int getDofAddress() {
        return dofAddress;
    }
}
