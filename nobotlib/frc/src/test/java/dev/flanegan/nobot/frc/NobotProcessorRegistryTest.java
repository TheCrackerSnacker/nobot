package dev.flanegan.nobot.frc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.revrobotics.spark.SparkFlex;
import com.revrobotics.spark.SparkMax;
import java.util.List;
import org.junit.jupiter.api.Test;

class NobotProcessorRegistryTest {
  @Test
  void keepsSparkVariantsDistinctWhileSharingProcessorBehavior() {
    NobotProcessorRegistry registry = NobotProcessorRegistry.builtins();

    assertEquals(SparkMax.class, registry.forType("sparkmax").getDeviceClass());
    assertEquals(SparkFlex.class, registry.forType("sparkflex").getDeviceClass());
    assertThrows(IllegalArgumentException.class, () -> registry.forType("spark"));
  }

  @Test
  void selectsClosestCompatibleRuntimeClass() {
    NobotProcessorRegistry registry =
        new NobotProcessorRegistry(
            List.of(processor("object", Object.class), processor("base", BaseDevice.class)));

    NobotProcessorRegistry.ProcessorMatch match = registry.forDevice(new SpecificDevice());

    assertEquals("base", match.processor().getTypeName());
    assertEquals(1, match.distance());
  }

  @Test
  void reportsTiedProcessorMatchesAsErrors() {
    NobotProcessorRegistry registry =
        new NobotProcessorRegistry(
            List.of(processor("first", BaseDevice.class), processor("second", BaseDevice.class)));

    IllegalArgumentException exception =
        assertThrows(IllegalArgumentException.class, () -> registry.forDevice(new BaseDevice()));

    assertTrue(exception.getMessage().contains("Ambiguous device processors"));
  }

  @Test
  void doesNotDispatchToConfigOnlyProcessors() {
    NobotProcessorRegistry registry =
        new NobotProcessorRegistry(List.of(configOnlyProcessor("config_only")));

    assertThrows(IllegalArgumentException.class, () -> registry.forDevice(new Object()));
  }

  @Test
  void rejectsDuplicateProcessorTypeNames() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new NobotProcessorRegistry(
                List.of(
                    processor("duplicate", BaseDevice.class),
                    processor("duplicate", Object.class))));
  }

  private static <T> NobotProcessor<T> processor(String name, Class<T> deviceClass) {
    return new NobotProcessor<>() {
      @Override
      public String getTypeName() {
        return name;
      }

      @Override
      public Class<T> getDeviceClass() {
        return deviceClass;
      }

      @Override
      public AvionicsID getDeviceAID(T device) {
        return null;
      }

      @Override
      public NobotDevice<T> loadJson(JsonNode data, AvionicsID aid) {
        return null;
      }
    };
  }

  private static NobotProcessor<Object> configOnlyProcessor(String name) {
    return new NobotProcessor<>() {
      @Override
      public String getTypeName() {
        return name;
      }

      @Override
      public NobotDevice<Object> loadJson(JsonNode data, AvionicsID aid) {
        return null;
      }
    };
  }

  private static class BaseDevice {}

  private static final class SpecificDevice extends BaseDevice {}
}
