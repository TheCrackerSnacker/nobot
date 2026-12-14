package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Resolves and validates the common AID fields in a device entry. */
public final class AIDResolver {
  private static final Set<String> TRANSPORTS = Set.of("can", "io", "i2c", "usb");

  private AIDResolver() {}

  /** Resolves {@code type} and {@code avionics} from a complete device entry. */
  public static AvionicsID resolve(JsonNode deviceEntry) {
    if (deviceEntry == null || !deviceEntry.isObject()) {
      throw new IllegalArgumentException("Device entry must be an object");
    }
    String type = JsonHelper.text(deviceEntry, "type");
    JsonNode avionics = deviceEntry.get("avionics");
    if (avionics == null || !avionics.isObject()) {
      throw new IllegalArgumentException("'avionics' must be an object");
    }
    rejectUnknownAvionicsFields(avionics);
    String transport = JsonHelper.text(avionics, "transport");
    if (!TRANSPORTS.contains(transport)) {
      throw new IllegalArgumentException("Unsupported AID transport: " + transport);
    }

    List<String> address =
        switch (transport) {
          case "can" -> {
            requireOnly(avionics, Set.of("transport", "canbus", "id"), transport);
            yield List.of(
                canonicalText(JsonHelper.text(avionics, "canbus")),
                requiredInteger(avionics, "id"));
          }
          case "i2c" -> {
            requireOnly(avionics, Set.of("transport", "i2cbus", "id"), transport);
            yield List.of(requiredInteger(avionics, "i2cbus"), requiredInteger(avionics, "id"));
          }
          case "usb" -> {
            requireOnly(avionics, Set.of("transport", "port"), transport);
            yield List.of(requiredInteger(avionics, "port"));
          }
          case "io" -> {
            requireOnly(avionics, Set.of("transport", "port"), "io");
            yield List.of(requiredInteger(avionics, "port"));
          }
          default -> throw new IllegalStateException("Transport was not handled: " + transport);
        };

    return new AvionicsID(type, transport, address);
  }

  /** Normalizes vendor CAN bus names such as {@code kCANivore} to {@code canivore}. */
  public static String canonicalCanBus(String busName) {
    if (busName == null || busName.isBlank()) {
      throw new IllegalArgumentException("CAN bus name must not be blank");
    }
    String normalized = busName;
    if (normalized.length() > 1
        && normalized.charAt(0) == 'k'
        && Character.isUpperCase(normalized.charAt(1))) {
      normalized = normalized.substring(1);
    }
    return canonicalText(normalized);
  }

  private static void rejectUnknownAvionicsFields(JsonNode avionics) {
    var fields = avionics.fieldNames();
    while (fields.hasNext()) {
      String field = fields.next();
      if (!Set.of("transport", "id", "canbus", "i2cbus", "port").contains(field)) {
        throw new IllegalArgumentException("Unrecognized avionics field: '" + field + "'");
      }
    }
  }

  private static void requireOnly(JsonNode node, Set<String> allowed, String transport) {
    var fields = node.fieldNames();
    while (fields.hasNext()) {
      String field = fields.next();
      if (!allowed.contains(field)) {
        throw new IllegalArgumentException(
            "Field '" + field + "' is not valid for the " + transport + " transport");
      }
    }
  }

  private static String requiredInteger(JsonNode node, String field) {
    JsonNode value = node.get(field);
    if (value == null || !value.isNumber()) {
      throw new IllegalArgumentException("Missing non-negative integer field '" + field + "'");
    }
    BigInteger integer;
    try {
      BigDecimal decimal = value.decimalValue();
      integer = decimal.toBigIntegerExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Field '" + field + "' must be an integer", exception);
    }
    if (integer.signum() < 0) {
      throw new IllegalArgumentException("Field '" + field + "' must be non-negative");
    }
    return integer.toString();
  }

  private static String canonicalText(String value) {
    return value.toLowerCase(Locale.ROOT);
  }
}
