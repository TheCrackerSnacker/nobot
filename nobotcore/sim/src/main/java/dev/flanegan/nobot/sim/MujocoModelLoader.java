package dev.flanegan.nobot.sim;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.mujoco.MuJoCoModelManager;

final class MujocoModelLoader {
    private MujocoModelLoader() {}

    static MuJoCoModelManager load(Path scenePath) throws IOException {
        Path scene = scenePath.toAbsolutePath().normalize();
        if (!Files.isRegularFile(scene)) {
            throw new IOException("MuJoCo scene does not exist: " + scene);
        }

        MuJoCoModelManager manager = new MuJoCoModelManager(scene.toFile());
        int actuatorCount = manager.getNumberOfActuators();
        if (actuatorCount != 0) {
            manager.close();
            throw new IllegalArgumentException(
                    "The model contains "
                            + actuatorCount
                            + " actuator(s). Disable exporter actuators in config.json "
                            + "with joint_properties.default.actuated=false, then regenerate robot.xml.");
        }
        return manager;
    }
}
