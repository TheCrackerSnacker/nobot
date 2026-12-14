package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

final class HardwareMapLoader {
  private static final long MINIMUM_SCHEMA_VERSION = 4;
  private static final ObjectMapper JSON =
      new ObjectMapper(JsonFactory.builder().enable(JsonReadFeature.ALLOW_JAVA_COMMENTS).build());

  private HardwareMapLoader() {}

  static HardwareMap load(Path hardwareMapPath) throws IOException {
    return load(hardwareMapPath, NobotProcessorRegistry.builtins());
  }

  static HardwareMap load(Path hardwareMapPath, NobotProcessorRegistry processors)
      throws IOException {
    if (processors == null) {
      throw new IllegalArgumentException("Processor registry must not be null");
    }
    Path mapPath = hardwareMapPath.toAbsolutePath().normalize();
    if (!Files.isRegularFile(mapPath)) {
      throw new IOException("Hardware map does not exist: " + mapPath);
    }

    JsonNode document;
    try (var input = Files.newInputStream(mapPath)) {
      document = JSON.readTree(input);
    } catch (JsonProcessingException exception) {
      throw new IOException(
          "Invalid hardware map " + mapPath + ": " + exception.getOriginalMessage(), exception);
    }
    if (document == null || !document.isObject()) {
      throw new IOException("Hardware map must be a JSON object: " + mapPath);
    }

    try {
      validateDocumentVersion(document);
      String scenePath = JsonHelper.text(document, "scene_path");
      JsonNode deviceEntries = document.get("devices");
      if (deviceEntries == null || !deviceEntries.isArray()) {
        throw new IllegalArgumentException("Hardware-map 'devices' must be an array");
      }

      Map<AvionicsID, NobotDevice<?>> devices = new LinkedHashMap<>();
      for (int index = 0; index < deviceEntries.size(); index++) {
        JsonNode entry = deviceEntries.get(index);
        try {
          validateDeviceEnvelope(entry);
          AvionicsID aid = AIDResolver.resolve(entry);
          NobotProcessor<?> processor = processors.forType(aid.type());
          NobotDevice<?> device = loadDevice(processor, entry.get("data"), aid);
          if (devices.putIfAbsent(aid, device) != null) {
            throw new IllegalArgumentException("Duplicate AID: " + aid);
          }
        } catch (IllegalArgumentException exception) {
          throw new IllegalArgumentException(
              "Invalid hardware-map device at index " + index + ": " + exception.getMessage(),
              exception);
        }
      }

      return new HardwareMap(mapPath.getParent().resolve(scenePath).normalize(), devices);
    } catch (IllegalArgumentException exception) {
      throw new IOException(
          "Invalid hardware map " + mapPath + ": " + exception.getMessage(), exception);
    }
  }

  private static void validateDocumentVersion(JsonNode document) {
    int schemaVersion = JsonHelper.integer(document, "schema_version");
    if (schemaVersion < MINIMUM_SCHEMA_VERSION) {
      throw new IllegalArgumentException(
          "Unsupported hardware-map schema_version: " + schemaVersion);
    }
  }

  private static void validateDeviceEnvelope(JsonNode entry) {
    if (entry == null || !entry.isObject()) {
      throw new IllegalArgumentException("Device entry must be an object");
    }
    for (String field : new String[] {"type", "avionics", "data"}) {
      if (!entry.has(field)) {
        throw new IllegalArgumentException("Missing required device field '" + field + "'");
      }
    }
    var fields = entry.fieldNames();
    while (fields.hasNext()) {
      String field = fields.next();
      if (!field.equals("type") && !field.equals("avionics") && !field.equals("data")) {
        throw new IllegalArgumentException("Unrecognized device field '" + field + "'");
      }
    }
  }

  private static <T> NobotDevice<?> loadDevice(
      NobotProcessor<T> processor, JsonNode data, AvionicsID aid) {
    return processor.loadJson(data, aid);
  }
}
