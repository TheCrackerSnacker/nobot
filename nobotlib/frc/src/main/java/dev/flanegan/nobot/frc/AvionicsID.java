package dev.flanegan.nobot.frc;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Stable identity for a configured device, independent of its MuJoCo address. */
public record AvionicsID(String type, String transport, List<String> address) {
  public AvionicsID {
    if (type == null || type.isBlank()) {
      throw new IllegalArgumentException("AID type must not be blank");
    }
    if (transport == null || transport.isBlank()) {
      throw new IllegalArgumentException("AID transport must not be blank");
    }
    transport = transport.toLowerCase(Locale.ROOT);
    address = List.copyOf(Objects.requireNonNull(address, "address"));
    if (address.isEmpty() || address.stream().anyMatch(value -> value == null || value.isBlank())) {
      throw new IllegalArgumentException("AID address must contain non-empty components");
    }
  }

  @Override
  public String toString() {
    return type + "[" + endpoint() + "]";
  }

  /**
   * The routing information of this AID, excluding the type.
   *
   * @return
   */
  public String endpoint() {
    return transport + ":" + formatAddress();
  }

  private String formatAddress() {
    return switch (transport) {
      case "can" -> String.join(".", address);
      case "i2c" -> String.join(".", address);
      case "io" -> String.join(".", address);
      case "usb" -> address.getFirst();
      default -> String.join(".", address);
    };
  }
}
