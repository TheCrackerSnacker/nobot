package dev.flanegan.nobot.frc;

/** A CAN endpoint, identified by its bus name and device id. */
public record CanDeviceId(String busName, int deviceId) {
  public CanDeviceId {
    if (busName == null || busName.isBlank()) {
      throw new IllegalArgumentException("CAN bus name must not be blank");
    }
    if (deviceId < 0) {
      throw new IllegalArgumentException("CAN device id must be non-negative");
    }
  }

  /** Returns the deterministic identity for this CAN endpoint on the given joint. */
  public String forJoint(String jointName) {
    return DeviceId.can(jointName, busName, deviceId);
  }
}
