package dev.flanegan.nobot.frc;

import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Parsed hardware map, keyed by canonical avionics identity. */
public record HardwareMap(Path scenePath, Map<AvionicsID, NobotDevice<?>> devices) {
  public HardwareMap {
    Objects.requireNonNull(scenePath, "scenePath must not be null");
    Objects.requireNonNull(devices, "devices must not be null");
    Map<AvionicsID, NobotDevice<?>> copy = new LinkedHashMap<>();
    Map<String, AvionicsID> endpoints = new HashMap<>();
    for (Map.Entry<AvionicsID, NobotDevice<?>> entry : devices.entrySet()) {
      AvionicsID aid = Objects.requireNonNull(entry.getKey(), "device AID must not be null");
      NobotDevice<?> device = Objects.requireNonNull(entry.getValue(), "device must not be null");
      if (!aid.equals(device.aid())) {
        throw new IllegalArgumentException(
            "Hardware-map key " + aid + " does not match device AID " + device.aid());
      }
      copy.put(aid, device);
      claimEndpoint(endpoints, aid);
    }
    devices = Collections.unmodifiableMap(copy);
  }

  private static void claimEndpoint(Map<String, AvionicsID> endpoints, AvionicsID aid) {
    String endpoint = aid.endpoint();
    AvionicsID previous = endpoints.putIfAbsent(endpoint, aid);
    if (previous != null) {
      throw new IllegalArgumentException(
          "Avionics endpoint " + endpoint + " is assigned to both " + previous + " and " + aid);
    }
  }
}
