package dev.flanegan.nobot.frc;

import java.util.StringJoiner;

/** Creates stable identifiers for hardware devices from their joint and transport endpoints. */
public final class DeviceId {
  private DeviceId() {}

  public static String of(String jointName, String transport, int... ids) {
    if (jointName == null || jointName.isBlank()) {
      throw new IllegalArgumentException("Device joint name must not be blank");
    }
    if (transport == null || transport.isBlank()) {
      throw new IllegalArgumentException("Device transport must not be blank");
    }
    if (ids == null || ids.length == 0) {
      throw new IllegalArgumentException("Device must have at least one transport id");
    }

    StringJoiner identifier = new StringJoiner("#", jointName + "[" + transport + "#", "]");
    for (int id : ids) {
      if (id < 0) {
        throw new IllegalArgumentException("Device transport ids must be non-negative");
      }
      identifier.add(Integer.toString(id));
    }
    return identifier.toString();
  }

  public static String pwm(String jointName, int port) {
    return of(jointName, "PWM", port);
  }

  public static String dio(String jointName, int... channels) {
    return of(jointName, "DIO", channels);
  }

  public static String can(String jointName, String busName, int deviceId) {
    return of(jointName, busName, deviceId);
  }
}
