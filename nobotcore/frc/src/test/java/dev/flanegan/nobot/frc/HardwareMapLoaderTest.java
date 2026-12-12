package dev.flanegan.nobot.frc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.flanegan.nobot.core.MotorConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;

class HardwareMapLoaderTest {
    @Test
    void reportsBothMotorsWhenPwmPortIsDuplicated() {
        var exception = assertThrows(
                IllegalArgumentException.class,
                () -> new HardwareMap(
                        Path.of("scene.xml"),
                        List.of(
                                new PwmMotorConfig(
                                        2, new MotorConfig("left", "left_joint", 12.0, 1.0)),
                                new PwmMotorConfig(
                                        2, new MotorConfig("right", "right_joint", 12.0, 1.0))),
                        List.of(),
                        List.of()));

        assertTrue(exception.getMessage().contains("PWM port 2"));
        assertTrue(exception.getMessage().contains("motor 'left'"));
        assertTrue(exception.getMessage().contains("motor 'right'"));
    }

    @Test
    void reportsDevicesWhenDioPortIsDuplicated() {
        var exception = assertThrows(
                IllegalArgumentException.class,
                () -> new HardwareMap(
                        Path.of("scene.xml"),
                        List.of(),
                        List.of(new EncoderConfig("drive", 0, 1, "drive_joint", 1.0)),
                        List.of(new LimitSwitchConfig(
                                "home",
                                1,
                                "lift",
                                0.0,
                                LimitSwitchConfig.TriggerWhen.AT_OR_BELOW,
                                true))));

        assertTrue(exception.getMessage().contains("DIO port 1"));
        assertTrue(exception.getMessage().contains("encoder 'drive' channel B"));
        assertTrue(exception.getMessage().contains("limit switch 'home'"));
    }

    @Test
    void loadsCheckedInHardwareMap() throws IOException {
        var hardwareMap = HardwareMapLoader.load(Path.of("..", "..", "hardware-map.json"));

        assertEquals(
                Path.of("..", "..", "scene.xml").toAbsolutePath().normalize(),
                hardwareMap.scenePath());
        assertEquals(0, hardwareMap.motors().size());
        assertEquals(0, hardwareMap.encoders().size());
        assertEquals(0, hardwareMap.limitSwitches().size());
    }

    @Test
    void loadsAllSupportedDeviceMappings(@TempDir Path tempDir) throws IOException {
        Path mapPath = tempDir.resolve("hardware-map.json");
        Files.writeString(
                mapPath,
                """
                {
                  "schema_version": 2,
                  "scene_path": "scene.xml",
                  "motors": {
                    "pwm": [{
                      "pwm_port": 2,
                      "motor": {
                        "name": "drive",
                        "joint_name": "drive_joint",
                        "max_voltage": 12.0,
                        "max_torque": 0.6
                      }
                    }]
                  },
                  "encoders": [{
                      "name": "drive",
                      "dio_a": 0,
                      "dio_b": 1,
                      "joint_name": "drive_joint",
                      "distance_per_joint_unit": 0.125
                  }],
                  "limit_switches": [{
                      "name": "home",
                      "dio_port": 3,
                      "joint_name": "lift",
                      "threshold_position": -0.2,
                      "trigger_when": "at_or_below",
                      "active_value": false
                  }]
                }
                """);

        var hardwareMap = HardwareMapLoader.load(mapPath);

        assertEquals(tempDir.resolve("scene.xml"), hardwareMap.scenePath());
        assertEquals(2, hardwareMap.motors().getFirst().pwmPort());
        assertEquals("drive", hardwareMap.motors().getFirst().motor().name());
        assertEquals("drive_joint", hardwareMap.motors().getFirst().motor().jointName());
        assertEquals(0, hardwareMap.encoders().getFirst().dioA());
        assertEquals(1, hardwareMap.encoders().getFirst().dioB());
        assertEquals(0.125, hardwareMap.encoders().getFirst().distancePerJointUnit());
        assertEquals(
                LimitSwitchConfig.TriggerWhen.AT_OR_BELOW,
                hardwareMap.limitSwitches().getFirst().triggerWhen());
        assertEquals(false, hardwareMap.limitSwitches().getFirst().activeValue());
    }

    @Test
    void loadsEmptyMotorCategories(@TempDir Path tempDir) throws IOException {
        Path mapPath = tempDir.resolve("hardware-map.json");
        Files.writeString(
                mapPath,
                """
                {
                  "schema_version": 2,
                  "scene_path": "scene.xml",
                  "motors": {"pwm": []},
                  "encoders": [],
                  "limit_switches": []
                }
                """);

        assertEquals(0, HardwareMapLoader.load(mapPath).motors().size());
    }

    @Test
    void rejectsUnknownSchemaVersion(@TempDir Path tempDir) throws IOException {
        Path mapPath = tempDir.resolve("hardware-map.json");
        Files.writeString(
                mapPath,
                """
                {
                  "schema_version": 10000,
                  "scene_path": "scene.xml",
                  "motors": {"pwm": []},
                  "encoders": [],
                  "limit_switches": []
                }
                """);

        assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));
    }

    @Test
    void rejectsMissingRequiredEncoderFields(@TempDir Path tempDir) throws IOException {
        Path mapPath = tempDir.resolve("hardware-map.json");
        Files.writeString(
                mapPath,
                """
                {
                  "schema_version": 2,
                  "scene_path": "scene.xml",
                  "motors": {"pwm": []},
                  "encoders": [{
                    "name": "drive",
                    "dio_b": 1,
                    "joint_name": "drive_joint",
                    "distance_per_joint_unit": 0.125
                  }],
                  "limit_switches": []
                }
                """);

        var exception = assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));

        assertTrue(exception.getMessage().contains("dio_a"));
    }

    @Test
    void throwsOnUnknownEntry(@TempDir Path tempDir) throws IOException {
        Path mapPath = tempDir.resolve("hardware-map.json");
        Files.writeString(
                mapPath,
                """
                {
                  "schema_version": 2,
                  "scene_path": "scene.xml",
                  "motors": {"fake_motor": [], "pwm": []},
                  "encoders": [{
                    "name": "drive",
                    "dio_a": 0,
                    "dio_b": 1,
                    "joint_name": "drive_joint",
                    "distance_per_joint_unit": 0.125
                  }],
                  "limit_switches": []
                }
                """);

        assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));
        }       
}
