package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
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
    private static final int SUPPORTED_SCHEMA_VERSION = 2;
    private static final ObjectMapper JSON = new ObjectMapper()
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
                        "Invalid hardware map " + mapPath + ": " + validationMessage(exception),
                        exception);
            }
        }
        if (document == null) {
            throw new IOException("Hardware map must be a JSON object: " + mapPath);
        }

        try {
            return new HardwareMap(
                    mapPath.getParent().resolve(document.scenePath()).normalize(),
                    document.motors().pwm(),
                    document.encoders(),
                    document.limitSwitches());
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
            @JsonProperty(value = "encoders", required = true) List<EncoderConfig> encoders,
            @JsonProperty(value = "limit_switches", required = true)
                    List<LimitSwitchConfig> limitSwitches) {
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
            @JsonProperty(value = "pwm", required = true) List<PwmMotorConfig> pwm) {}
}
