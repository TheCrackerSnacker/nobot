package dev.flanegan.nobot.frc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HardwareMapLoaderTest {
  @Test
  void reportsBothMotorsWhenPwmPortIsDuplicated() {
    var exception =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                new HardwareMap(
                    Path.of("scene.xml"),
                    List.of(
                        new PwmMotorConfig(
                            2, "left", "left_joint", MotorDynamics.resolve("talon_fx")),
                        new PwmMotorConfig(
                            2, "right", "right_joint", MotorDynamics.resolve("talon_fx"))),
                    List.of(),
                    List.of()));

    assertTrue(exception.getMessage().contains("PWM port 2"));
    assertTrue(exception.getMessage().contains("motor 'left'"));
    assertTrue(exception.getMessage().contains("motor 'right'"));
  }

  @Test
  void reportsDevicesWhenDioPortIsDuplicated() {
    var exception =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                new HardwareMap(
                    Path.of("scene.xml"),
                    List.of(),
                    List.of(new EncoderConfig("drive", 0, 1, "drive_joint", 1.0)),
                    List.of(
                        new LimitSwitchConfig(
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
  void loadsTestFixtureHardwareMap() throws IOException {
    Path mapPath = Path.of("src", "test", "resources", "hardware-map", "hardware-map.json");
    var hardwareMap = HardwareMapLoader.load(mapPath);

    assertEquals(
        mapPath.toAbsolutePath().normalize().getParent().resolve("scene.xml"),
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
                      "name": "drive",
                      "joint_name": "drive_joint",
                      "motor": {
                        "stall_amps": 100.0,
                        "stall_torque_Nm": 2.0,
                        "free_speed_amps": 1.5,
                        "free_speed_rpm": 6000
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
    assertEquals("drive", hardwareMap.motors().getFirst().name());
    assertEquals("drive_joint", hardwareMap.motors().getFirst().jointName());
    assertEquals(12.0, hardwareMap.motors().getFirst().motor().referenceVolts());
    assertEquals(2.0, hardwareMap.motors().getFirst().motor().getTorque(12.0, 0.0), 1e-12);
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
  void resolvesBuiltInMotorIdentifierFromHardwareMap(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
                {
                  "schema_version": 2,
                  "scene_path": "scene.xml",
                  "motors": {
                    "pwm": [{
                      "pwm_port": 0,
                      "name": "drive",
                      "joint_name": "drive_joint",
                      "motor": "talon_fx"
                    }]
                  },
                  "encoders": [],
                  "limit_switches": []
                }
                """);

    var motor = HardwareMapLoader.load(mapPath).motors().getFirst();

    assertEquals(12.0, motor.motor().referenceVolts());
    assertEquals(4.69, motor.motor().getTorque(12.0, 0.0), 0.02);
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
