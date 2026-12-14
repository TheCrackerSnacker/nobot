package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Set;

public final class MotorDynamicsParser {
  private static final Set<String> CUSTOM_FIELDS =
      Set.of(
          "stall_amps", "stall_torque_Nm", "free_speed_amps", "free_speed_rpm", "reference_volts");

  private MotorDynamicsParser() {}

  public static MotorDynamics parse(JsonNode node) {
    if (node == null) {
      throw new IllegalArgumentException("Motor profile must be a built-in name or an object");
    }
    if (node.isTextual()) {
      return MotorDynamics.resolve(node.textValue());
    }
    if (!node.isObject()) {
      throw new IllegalArgumentException("Motor profile must be a built-in name or an object");
    }
    node.fieldNames()
        .forEachRemaining(
            field -> {
              if (!CUSTOM_FIELDS.contains(field)) {
                throw new IllegalArgumentException("Unknown custom motor field: " + field);
              }
            });
    return MotorDynamics.custom(
        JsonHelper.finiteDouble(node, "stall_amps"),
        JsonHelper.finiteDouble(node, "stall_torque_Nm"),
        JsonHelper.finiteDouble(node, "free_speed_amps"),
        JsonHelper.finiteDouble(node, "free_speed_rpm"),
        node.has("reference_volts")
            ? JsonHelper.finiteDouble(node, "reference_volts")
            : MotorDynamics.DEFAULT_REFERENCE_VOLTS);
  }
}
