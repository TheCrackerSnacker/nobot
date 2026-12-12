package dev.flanegan.nobot.sim;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MujocoModelLoaderTest {
    @Test
    void rejectsModelsThatStillContainActuators(@TempDir Path tempDir) throws IOException {
        Path model = tempDir.resolve("actuated.xml");
        Files.writeString(
                model,
                """
                <mujoco>
                  <worldbody>
                    <body>
                      <joint name="hinge" type="hinge"/>
                      <geom type="sphere" size="0.1" mass="1"/>
                    </body>
                  </worldbody>
                  <actuator>
                    <motor name="exporter_motor" joint="hinge"/>
                  </actuator>
                </mujoco>
                """);

        IllegalArgumentException exception =
                assertThrows(IllegalArgumentException.class, () -> MujocoModelLoader.load(model));
        assertTrue(exception.getMessage().contains("joint_properties.default.actuated=false"));
    }
}
