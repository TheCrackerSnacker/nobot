package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.ObjectCodec;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.util.Set;

final class MotorDynamicsDeserializer extends JsonDeserializer<MotorDynamics> {
  private static final Set<String> CUSTOM_FIELDS =
      Set.of(
          "stall_amps", "stall_torque_Nm", "free_speed_amps", "free_speed_rpm", "reference_volts");

  @Override
  public MotorDynamics deserialize(JsonParser parser, DeserializationContext context)
      throws IOException {
    ObjectCodec codec = parser.getCodec();
    JsonNode node = codec.readTree(parser);
    if (node.isTextual()) {
      return MotorDynamics.resolve(node.textValue());
    }
    if (!node.isObject()) {
      return (MotorDynamics) context.handleUnexpectedToken(MotorDynamics.class, parser);
    }
    node.fieldNames()
        .forEachRemaining(
            field -> {
              if (!CUSTOM_FIELDS.contains(field)) {
                throw new IllegalArgumentException("Unknown custom motor field: " + field);
              }
            });
    return MotorDynamics.custom(
        requiredDouble(node, "stall_amps"),
        requiredDouble(node, "stall_torque_Nm"),
        requiredDouble(node, "free_speed_amps"),
        requiredDouble(node, "free_speed_rpm"),
        node.has("reference_volts")
            ? requiredDouble(node, "reference_volts")
            : MotorDynamics.DEFAULT_REFERENCE_VOLTS);
  }

  private static double requiredDouble(JsonNode node, String field) {
    JsonNode value = node.get(field);
    if (value == null || !value.isNumber()) {
      throw new IllegalArgumentException("Missing numeric custom motor field: " + field);
    }
    return value.doubleValue();
  }
}
