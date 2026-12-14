package dev.flanegan.nobot.frc;

import com.fasterxml.jackson.databind.JsonNode;

/** Parses a configured device type and identifies matching runtime vendor objects. */
public interface NobotProcessor<T> {
  String getTypeName();

  /** Runtime class accepted by this processor, or {@code null} for config-only devices. */
  default Class<T> getDeviceClass() {
    return null;
  }

  /** Resolves the identity of an externally-owned vendor object. */
  default AvionicsID getDeviceAID(T device) {
    throw new UnsupportedOperationException(
        "Processor '" + getTypeName() + "' does not bind runtime devices");
  }

  NobotDevice<T> loadJson(JsonNode data, AvionicsID aid);
}
