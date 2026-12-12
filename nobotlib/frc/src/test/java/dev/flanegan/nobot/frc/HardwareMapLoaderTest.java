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
                            2, "left[PWM#2]", "left_joint", MotorDynamics.resolve("talon_fx")),
                        new PwmMotorConfig(
                            2, "right[PWM#2]", "right_joint", MotorDynamics.resolve("talon_fx"))),
                    List.of(),
                    List.of(),
                    List.of()));

    assertTrue(exception.getMessage().contains("PWM port 2"));
    assertTrue(exception.getMessage().contains("motor 'left[PWM#2]'"));
    assertTrue(exception.getMessage().contains("motor 'right[PWM#2]'"));
  }

  @Test
  void reportsCanDevicesWhenEndpointIsDuplicated() {
    CanDeviceId endpoint = new CanDeviceId("canivore", 4);
    var exception =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                new HardwareMap(
                    Path.of("scene.xml"),
                    List.of(),
                    List.of(
                        new CanMotorConfig(
                            endpoint, "left_joint", MotorDynamics.resolve("talon_fx")),
                        new CanMotorConfig(
                            endpoint, "right_joint", MotorDynamics.resolve("talon_fx"))),
                    List.of(),
                    List.of()));

    assertTrue(exception.getMessage().contains("CAN endpoint canivore#4"));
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
                    List.of(),
                    List.of(new EncoderConfig("drive[DIO#0#1]", 0, 1, "drive_joint", 1.0)),
                    List.of(
                        new LimitSwitchConfig(
                            "home[DIO#1]",
                            1,
                            "lift",
                            0.0,
                            LimitSwitchConfig.TriggerWhen.AT_OR_BELOW,
                            true))));

    assertTrue(exception.getMessage().contains("DIO port 1"));
    assertTrue(exception.getMessage().contains("encoder 'drive[DIO#0#1]' channel B"));
    assertTrue(exception.getMessage().contains("limit switch 'home[DIO#1]'"));
  }

  @Test
  void loadsTestFixtureHardwareMap() throws IOException {
    Path mapPath = Path.of("src", "test", "resources", "hardware-map", "hardware-map.json");
    var hardwareMap = HardwareMapLoader.load(mapPath);

    assertEquals(
        mapPath.toAbsolutePath().normalize().getParent().resolve("scene.xml"),
        hardwareMap.scenePath());
    assertEquals(0, hardwareMap.motors().size());
    assertEquals(0, hardwareMap.canMotors().size());
    assertEquals(0, hardwareMap.encoders().size());
    assertEquals(0, hardwareMap.limitSwitches().size());
  }

  @Test
  void loadsCustomPwmAndCanMotorProfiles(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
                {
                  "schema_version": 3,
                  "scene_path": "scene.xml",
                  "motors": {
                    "pwm": [{
                      "pwm_port": 2,
                      "joint_name": "drive_joint",
                      "motor": "talon_fx"
                    }],
                    "can": [{
                      "bus_name": "canivore",
                      "device_id": 4,
                      "joint_name": "front_left_azimuth",
                      "motor": {
                        "stall_amps": 100.0,
                        "stall_torque_Nm": 2.0,
                        "free_speed_amps": 1.5,
                        "free_speed_rpm": 6000,
                        "reference_volts": 10.0
                      }
                    }]
                  },
                  "encoders": [{
                      "dio_a": 0,
                      "dio_b": 1,
                      "joint_name": "drive_joint",
                      "distance_per_joint_unit": 0.125
                  }],
                  "limit_switches": [{
                      "dio_port": 3,
                      "joint_name": "lift",
                      "threshold_position": -0.2,
                      "trigger_when": "at_or_below",
                      "active_value": false
                  }]
                }
                """);

    var hardwareMap = HardwareMapLoader.load(mapPath);
    PwmMotorConfig pwmMotor = hardwareMap.motors().getFirst();
    CanMotorConfig canMotor = hardwareMap.canMotors().getFirst();

    assertEquals(tempDir.resolve("scene.xml"), hardwareMap.scenePath());
    assertEquals(2, pwmMotor.pwmPort());
    assertEquals("drive_joint[PWM#2]", pwmMotor.name());
    assertEquals("drive_joint", pwmMotor.jointName());
    assertEquals(12.0, pwmMotor.motor().referenceVolts());
    assertEquals(4.69, pwmMotor.motor().getTorque(12.0, 0.0), 0.02);
    assertEquals("front_left_azimuth", canMotor.jointName());
    assertEquals("canivore", canMotor.canDevice().busName());
    assertEquals(4, canMotor.canDevice().deviceId());
    assertEquals("front_left_azimuth[canivore#4]", canMotor.name());
    assertEquals(10.0, canMotor.motor().referenceVolts());
    assertEquals(2.0, canMotor.motor().getTorque(10.0, 0.0), 1e-12);
    assertEquals("front_left_azimuth[canivore#4]", canMotor.simulationConfig().name());
    assertEquals("front_left_azimuth", canMotor.simulationConfig().jointName());
    assertEquals("drive_joint[DIO#0#1]", hardwareMap.encoders().getFirst().name());
    assertEquals(0.125, hardwareMap.encoders().getFirst().distancePerJointUnit());
    assertEquals(
        LimitSwitchConfig.TriggerWhen.AT_OR_BELOW,
        hardwareMap.limitSwitches().getFirst().triggerWhen());
    assertEquals("lift[DIO#3]", hardwareMap.limitSwitches().getFirst().name());
    assertEquals(false, hardwareMap.limitSwitches().getFirst().activeValue());
  }

  @Test
  void loadsBuiltInCanMotorIdentifier(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
                {
                  "schema_version": 3,
                  "scene_path": "scene.xml",
                  "motors": {
                    "pwm": [],
                    "can": [{
                      "bus_name": "rio",
                      "device_id": 9,
                      "joint_name": "arm",
                      "motor": "talon_fx"
                    }]
                  },
                  "encoders": [],
                  "limit_switches": []
                }
                """);

    CanMotorConfig motor = HardwareMapLoader.load(mapPath).canMotors().getFirst();

    assertEquals("arm[rio#9]", motor.name());
    assertEquals(12.0, motor.motor().referenceVolts());
    assertEquals(4.69, motor.motor().getTorque(12.0, 0.0), 0.02);
  }

  @Test
  void loadsEmptyMotorCategories(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
                {
                  "schema_version": 3,
                  "scene_path": "scene.xml",
                  "motors": {"pwm": [], "can": []},
                  "encoders": [],
                  "limit_switches": []
                }
                """);

    var hardwareMap = HardwareMapLoader.load(mapPath);
    assertEquals(0, hardwareMap.motors().size());
    assertEquals(0, hardwareMap.canMotors().size());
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
                  "motors": {"pwm": [], "can": []},
                  "encoders": [],
                  "limit_switches": []
                }
                """);

    assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));
  }

  @Test
  void rejectsLegacyNamedSchemaVersion(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
                {
                  "schema_version": 2,
                  "scene_path": "scene.xml",
                  "motors": {"pwm": [], "can": []},
                  "encoders": [],
                  "limit_switches": []
                }
                """);

    var exception = assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));

    assertTrue(exception.getMessage().contains("Unsupported hardware-map schema_version: 2"));
  }

  @Test
  void rejectsMissingRequiredEncoderFields(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
                {
                  "schema_version": 3,
                  "scene_path": "scene.xml",
                  "motors": {"pwm": [], "can": []},
                  "encoders": [{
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
  void rejectsExplicitDeviceNames(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
                {
                  "schema_version": 3,
                  "scene_path": "scene.xml",
                  "motors": {"pwm": [], "can": []},
                  "encoders": [{
                    "name": "custom",
                    "dio_a": 0,
                    "dio_b": 1,
                    "joint_name": "arm",
                    "distance_per_joint_unit": 1.0
                  }],
                  "limit_switches": []
                }
                """);

    var exception = assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));

    assertTrue(exception.getMessage().contains("Unrecognized field"));
  }

  @Test
  void throwsOnUnknownEntry(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
                {
                  "schema_version": 3,
                  "scene_path": "scene.xml",
                  "motors": {"fake_motor": [], "pwm": [], "can": []},
                  "encoders": [],
                  "limit_switches": []
                }
                """);

    assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));
  }
}
