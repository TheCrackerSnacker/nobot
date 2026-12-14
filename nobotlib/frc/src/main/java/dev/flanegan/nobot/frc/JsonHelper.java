package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Set;

public final class JsonHelper {
  private JsonHelper() {}

  public static void requireFields(JsonNode data, Set<String> required, Set<String> optional) {
    if (data == null || !data.isObject()) {
      throw new IllegalArgumentException("'data' must be an object");
    }
    for (String field : required) {
      if (!data.has(field) || data.get(field).isNull()) {
        throw new IllegalArgumentException("Missing required data field '" + field + "'");
      }
    }
    var fields = data.fieldNames();
    while (fields.hasNext()) {
      String field = fields.next();
      if (!required.contains(field) && !optional.contains(field)) {
        throw new IllegalArgumentException("Unrecognized data field '" + field + "'");
      }
    }
  }

  public static String text(JsonNode data, String field) {
    JsonNode value = data.get(field);
    if (value == null || !value.isTextual() || value.textValue().isBlank()) {
      throw new IllegalArgumentException("Field '" + field + "' must be a non-empty string");
    }
    return value.textValue();
  }

  public static int integer(JsonNode data, String field) {
    JsonNode value = data.get(field);
    if (value == null || !value.isIntegralNumber() || !value.canConvertToInt()) {
      throw new IllegalArgumentException("Data field '" + field + "' must be an integer");
    }
    return value.intValue();
  }

  public static double finiteDouble(JsonNode data, String field) {
    JsonNode value = data.get(field);
    if (value == null || !value.isNumber() || !Double.isFinite(value.doubleValue())) {
      throw new IllegalArgumentException("Data field '" + field + "' must be a finite number");
    }
    return value.doubleValue();
  }

  public static boolean bool(JsonNode data, String field) {
    JsonNode value = data.get(field);
    if (value == null || !value.isBoolean()) {
      throw new IllegalArgumentException("Data field '" + field + "' must be a boolean");
    }
    return value.booleanValue();
  }
}
