package dev.flanegan.nobot.frc.devices;

public final class MotorUnits {
  public static final double RADIANS_PER_ROTATION = Math.PI * 2.0;
  private static final double SECONDS_PER_MINUTE = 60.0;

  private MotorUnits() {}

  public static double toRpm(double radiansPerSecond) {
    return radiansPerSecond * SECONDS_PER_MINUTE / RADIANS_PER_ROTATION;
  }
}
