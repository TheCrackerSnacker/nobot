package dev.flanegan.nobot.frc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HardwareMapLoaderTest {
  private static final ObjectMapper JSON = new ObjectMapper();

  @Test
  void loadsEmptyDeviceMapFixture() throws IOException {
    Path mapPath = Path.of("src", "test", "resources", "hardware-map", "hardware-map.json");

    HardwareMap hardwareMap = HardwareMapLoader.load(mapPath);

    assertEquals(
        mapPath.toAbsolutePath().normalize().getParent().resolve("scene.xml"),
        hardwareMap.scenePath());
    assertTrue(hardwareMap.devices().isEmpty());
  }

  @Test
  void loadsAllBuiltInDeviceTypesAndCustomMotorProfile(@TempDir Path tempDir) throws IOException {
    Path mapPath = writeMap(tempDir, 4, "");

    HardwareMap hardwareMap = HardwareMapLoader.load(mapPath);

    assertEquals(7, hardwareMap.devices().size());
    NobotDevice<?> pwmMotor = hardwareMap.devices().get(ioPort("pwm_motor", 2));
    assertEquals(1, pwmMotor.motorConfigs().size());
    assertEquals("arm", pwmMotor.motorConfigs().getFirst().jointName());

    NobotDevice<?> canMotor =
        hardwareMap.devices().get(new AvionicsID("sparkmax", "can", List.of("canivore", "4")));
    assertEquals("sparkmax[can:canivore.4]", canMotor.motorConfigs().getFirst().name());
    assertEquals("front_left_azimuth", canMotor.motorConfigs().getFirst().jointName());
    NobotDevice<?> secondSpark =
        hardwareMap.devices().get(new AvionicsID("sparkflex", "can", List.of("canivore", "5")));
    assertEquals("sparkflex[can:canivore.5]", secondSpark.motorConfigs().getFirst().name());

    assertTrue(hardwareMap.devices().containsKey(new AvionicsID("encoder", "io", List.of("0"))));
    assertTrue(hardwareMap.devices().containsKey(ioPort("limit_switch", 3)));
  }

  @Test
  void acceptsForwardCompatibleSchemaVersionsAndUnknownDocumentFields(@TempDir Path tempDir)
      throws IOException {
    Path mapPath = writeMap(tempDir, 5, ", \"future_metadata\": {\"revision\": 2}");

    assertEquals(7, HardwareMapLoader.load(mapPath).devices().size());
  }

  @Test
  void rejectsSchemaVersionsBeforeTheDeviceEntryFormat(@TempDir Path tempDir) throws IOException {
    Path mapPath = writeMap(tempDir, 3, "");

    IOException exception = assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));

    assertTrue(exception.getMessage().contains("Unsupported hardware-map schema_version: 3"));
  }

  @Test
  void acceptsJsoncComments(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
            {
              // Device entries use processor-specific data.
              "schema_version": 4,
              "scene_path": "scene.xml",
              "devices": []
            }
            """);

    assertTrue(HardwareMapLoader.load(mapPath).devices().isEmpty());
  }

  @Test
  void reportsUnknownProcessorTypeAndDeviceIndex(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
            {
              "schema_version": 4,
              "scene_path": "scene.xml",
              "devices": [{
                "type": "unknown",
                "avionics": {"transport": "io", "port": 0},
                "data": {}
              }]
            }
            """);

    IOException exception = assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));

    assertTrue(exception.getMessage().contains("device at index 0"));
    assertTrue(exception.getMessage().contains("Unknown device processor type"));
  }

  @Test
  void rejectsDuplicatePhysicalCanEndpointsAcrossDeviceTypes(@TempDir Path tempDir)
      throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
            {
              "schema_version": 4,
              "scene_path": "scene.xml",
              "devices": [
                {
                  "type": "sparkmax",
                  "avionics": {"transport": "can", "canbus": "canivore", "id": 4},
                  "data": {"joint": "arm", "motor": "neo"}
                },
                {
                  "type": "talon_fx",
                  "avionics": {"transport": "can", "canbus": "CANivore", "id": 4},
                  "data": {"joint": "wrist", "motor": "neo"}
                }
              ]
            }
            """);

    IOException exception = assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));

    assertTrue(exception.getMessage().contains("Avionics endpoint can:canivore.4"));
  }

  @Test
  void rejectsDuplicateIoPortsAcrossDeviceTypes(@TempDir Path tempDir) throws IOException {
    Path mapPath = tempDir.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
            {
              "schema_version": 4,
              "scene_path": "scene.xml",
              "devices": [
                {
                  "type": "encoder",
                  "avionics": {"transport": "io", "port": 1},
                  "data": {"joint": "drive", "distance_per_joint_unit": 1.0}
                },
                {
                  "type": "limit_switch",
                  "avionics": {"transport": "io", "port": 1},
                  "data": {
                    "joint": "lift",
                    "threshold_position": 0.0,
                    "trigger_when": "at_or_above",
                    "active_value": true
                  }
                }
              ]
            }
            """);

    IOException exception = assertThrows(IOException.class, () -> HardwareMapLoader.load(mapPath));

    assertTrue(exception.getMessage().contains("Avionics endpoint io:1"));
  }

  @Test
  void resolvesCanonicalAidsForEachTransport() throws IOException {
    assertEquals(
        new AvionicsID("sparkmax", "can", List.of("canivore", "67")),
        AIDResolver.resolve(
            JSON.readTree(
                """
                {"type":"sparkmax","avionics":{"transport":"can","canbus":"CANivore","id":67}}
                """)));
    assertEquals(
        new AvionicsID("encoder", "io", List.of("0")),
        AIDResolver.resolve(
            JSON.readTree(
                """
                {"type":"encoder","avionics":{"transport":"io","port":0}}
                """)));
    assertEquals(
        new AvionicsID("usb_sensor", "usb", List.of("2")),
        AIDResolver.resolve(
            JSON.readTree(
                """
                {"type":"usb_sensor","avionics":{"transport":"usb","port":2.0}}
                """)));
    assertEquals(
        new AvionicsID("i2c_sensor", "i2c", List.of("1", "24")),
        AIDResolver.resolve(
            JSON.readTree(
                """
                {"type":"i2c_sensor","avionics":{"transport":"i2c","i2cbus":1,"id":24}}
                """)));
  }

  @Test
  void formatsAidsWithTransportAndTransportAddress() throws IOException {
    assertEquals(
        "talonfx[can:canivore.12]",
        AIDResolver.resolve(
                JSON.readTree(
                    """
                    {"type":"talonfx","avionics":{"transport":"can","canbus":"canivore","id":12}}
                    """))
            .toString());
    assertEquals(
        "encoder[io:0]",
        AIDResolver.resolve(
                JSON.readTree(
                    """
                    {"type":"encoder","avionics":{"transport":"io","port":0}}
                    """))
            .toString());
    assertEquals(
        "usb_sensor[usb:2]",
        AIDResolver.resolve(
                JSON.readTree(
                    """
                    {"type":"usb_sensor","avionics":{"transport":"usb","port":2}}
                    """))
            .toString());
  }

  @Test
  void rejectsMalformedOrUnsupportedAids() throws IOException {
    for (String avionics :
        List.of(
            """
            {"transport":"other","port":1}
            """,
            """
            {"transport":"io"}
            """,
            """
            {"transport":"io","port_a":1}
            """,
            """
            {"transport":"io","port":1,"port_a":2}
            """,
            """
            {"transport":"usb","port":1,"id":2}
            """,
            """
            {"transport":"can","canbus":"rio","id":1,"port":2}
            """)) {
      assertThrows(
          IllegalArgumentException.class,
          () ->
              AIDResolver.resolve(
                  JSON.readTree("{\"type\":\"device\",\"avionics\":" + avionics + "}")));
    }
  }

  private static Path writeMap(Path directory, int schemaVersion, String extraDocumentField)
      throws IOException {
    Path mapPath = directory.resolve("hardware-map.json");
    Files.writeString(
        mapPath,
        """
            {
              "schema_version": %d,
              "scene_path": "scene.xml",
              "devices": [
                {
                  "type": "pwm_motor",
                  "avionics": {"transport": "io", "port": 2},
                  "data": {"joint": "arm", "motor": "neo"}
                },
                {
                  "type": "sparkmax",
                  "avionics": {"transport": "can", "canbus": "canivore", "id": 4},
                  "data": {
                    "joint": "front_left_azimuth",
                    "motor": {
                      "stall_amps": 100.0,
                      "stall_torque_Nm": 2.0,
                      "free_speed_amps": 1.5,
                      "free_speed_rpm": 6000,
                      "reference_volts": 10.0
                    }
                  }
                },
                {
                  "type": "sparkflex",
                  "avionics": {"transport": "can", "canbus": "canivore", "id": 5},
                  "data": {"joint": "arm_spark", "motor": "neo"}
                },
                {
                  "type": "talon_fx",
                  "avionics": {"transport": "can", "canbus": "canivore", "id": 6},
                  "data": {"joint": "arm_talon_fx", "motor": "neo"}
                },
                {
                  "type": "talon_fxs",
                  "avionics": {"transport": "can", "canbus": "canivore", "id": 7},
                  "data": {"joint": "arm_talon_fxs", "motor": "neo"}
                },
                {
                  "type": "encoder",
                  "avionics": {"transport": "io", "port": 0},
                  "data": {"joint": "drive", "distance_per_joint_unit": 0.125}
                },
                {
                  "type": "limit_switch",
                  "avionics": {"transport": "io", "port": 3},
                  "data": {
                    "joint": "lift",
                    "threshold_position": -0.2,
                    "trigger_when": "at_or_below",
                    "active_value": false
                  }
                }
              ]%s
            }
            """
            .formatted(schemaVersion, extraDocumentField));
    return mapPath;
  }

  private static AvionicsID ioPort(String type, int port) {
    return new AvionicsID(type, "io", List.of(Integer.toString(port)));
  }
}
