package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class HardwareMapLoader {
  private static final int SUPPORTED_SCHEMA_VERSION = 3;
  private static final ObjectMapper JSON =
      new ObjectMapper()
          .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
          .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
          .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
          .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
          .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

  private HardwareMapLoader() {}

  static HardwareMap load(Path hardwareMapPath) throws IOException {
    Path mapPath = hardwareMapPath.toAbsolutePath().normalize();
    if (!Files.isRegularFile(mapPath)) {
      throw new IOException("Hardware map does not exist: " + mapPath);
    }

    HardwareMapDocument document;
    try (var input = Files.newInputStream(mapPath)) {
      try {
        document = JSON.readValue(input, HardwareMapDocument.class);
      } catch (JsonProcessingException exception) {
        throw new IOException(
            "Invalid hardware map " + mapPath + ": " + validationMessage(exception), exception);
      }
    }
    if (document == null) {
      throw new IOException("Hardware map must be a JSON object: " + mapPath);
    }

    try {
      return new HardwareMap(
          mapPath.getParent().resolve(document.scenePath()).normalize(),
          document.motors().pwm().stream().map(PwmMotorDocument::toConfig).toList(),
          document.motors().can().stream().map(CanMotorDocument::toConfig).toList(),
          document.encoders().stream().map(EncoderDocument::toConfig).toList(),
          document.limitSwitches().stream().map(LimitSwitchDocument::toConfig).toList());
    } catch (IllegalArgumentException exception) {
      throw new IOException(
          "Invalid hardware map " + mapPath + ": " + exception.getMessage(), exception);
    }
  }

  private static String validationMessage(JsonProcessingException exception) {
    Throwable cause = exception;
    String message = exception.getOriginalMessage();
    while (cause != null) {
      if (cause instanceof IllegalArgumentException && cause.getMessage() != null) {
        message = cause.getMessage();
        break;
      }
      cause = cause.getCause();
    }
    if (exception instanceof JsonMappingException mappingException
        && !mappingException.getPathReference().isBlank()) {
      return message + " at " + mappingException.getPathReference();
    }
    return message;
  }

  private record HardwareMapDocument(
      @JsonProperty(value = "schema_version", required = true) int schemaVersion,
      @JsonProperty(value = "scene_path", required = true) String scenePath,
      @JsonProperty(value = "motors", required = true) MotorGroups motors,
      @JsonProperty(value = "encoders", required = true) List<EncoderDocument> encoders,
      @JsonProperty(value = "limit_switches", required = true)
          List<LimitSwitchDocument> limitSwitches) {
    private HardwareMapDocument {
      if (schemaVersion != SUPPORTED_SCHEMA_VERSION) {
        throw new IllegalArgumentException(
            "Unsupported hardware-map schema_version: " + schemaVersion);
      }
      if (scenePath == null || scenePath.isBlank()) {
        throw new IllegalArgumentException("Missing non-empty 'scene_path' for hardware map");
      }
    }
  }

  private record MotorGroups(
      @JsonProperty(value = "pwm", required = true) List<PwmMotorDocument> pwm,
      @JsonProperty(value = "can", required = true) List<CanMotorDocument> can) {}

  private record PwmMotorDocument(
      @JsonProperty(value = "pwm_port", required = true) int pwmPort,
      @JsonProperty(value = "motor", required = true) MotorDocument motor) {
    private PwmMotorConfig toConfig() {
      String deviceId = DeviceId.pwm(motor.jointName(), pwmPort);
      return new PwmMotorConfig(
          pwmPort,
          new dev.flanegan.nobot.core.MotorConfig(
              deviceId, motor.jointName(), motor.maxVoltage(), motor.maxTorque()));
    }
  }

  private record MotorDocument(
      @JsonProperty(value = "joint_name", required = true) String jointName,
      @JsonProperty(value = "max_voltage", required = true) double maxVoltage,
      @JsonProperty(value = "max_torque", required = true) double maxTorque) {}

  private record CanMotorDocument(
      @JsonProperty(value = "bus_name", required = true) String busName,
      @JsonProperty(value = "device_id", required = true) int deviceId,
      @JsonProperty(value = "motor", required = true) MotorDocument motor) {
    private CanMotorConfig toConfig() {
      CanDeviceId canDevice = new CanDeviceId(busName, deviceId);
      return new CanMotorConfig(
          canDevice,
          new dev.flanegan.nobot.core.MotorConfig(
              canDevice.forJoint(motor.jointName()),
              motor.jointName(),
              motor.maxVoltage(),
              motor.maxTorque()));
    }
  }

  private record EncoderDocument(
      @JsonProperty(value = "dio_a", required = true) int dioA,
      @JsonProperty(value = "dio_b", required = true) int dioB,
      @JsonProperty(value = "joint_name", required = true) String jointName,
      @JsonProperty(value = "distance_per_joint_unit", required = true)
          double distancePerJointUnit) {
    private EncoderConfig toConfig() {
      return new EncoderConfig(
          DeviceId.dio(jointName, dioA, dioB), dioA, dioB, jointName, distancePerJointUnit);
    }
  }

  private record LimitSwitchDocument(
      @JsonProperty(value = "dio_port", required = true) int dioPort,
      @JsonProperty(value = "joint_name", required = true) String jointName,
      @JsonProperty(value = "threshold_position", required = true) double thresholdPosition,
      @JsonProperty(value = "trigger_when", required = true)
          LimitSwitchConfig.TriggerWhen triggerWhen,
      @JsonProperty(value = "active_value", required = true) boolean activeValue) {
    private LimitSwitchConfig toConfig() {
      return new LimitSwitchConfig(
          DeviceId.dio(jointName, dioPort),
          dioPort,
          jointName,
          thresholdPosition,
          triggerWhen,
          activeValue);
    }
  }
}
