package dev.flanegan.nobot.frc.processors;

import dev.flanegan.nobot.frc.AIDResolver;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.NobotProcessor;
import java.util.List;

/** Shared address and type handling for built-in processors. */
public abstract class NobotProcessorSupport<T> implements NobotProcessor<T> {
  private final String typeName;
  private final Class<T> deviceClass;

  protected NobotProcessorSupport(String typeName, Class<T> deviceClass) {
    this.typeName = typeName;
    this.deviceClass = deviceClass;
  }

  @Override
  public String getTypeName() {
    return typeName;
  }

  @Override
  public final Class<T> getDeviceClass() {
    return deviceClass;
  }

  protected final AvionicsID canAID(String busName, int deviceId) {
    return new AvionicsID(
        getTypeName(),
        "can",
        List.of(AIDResolver.canonicalCanBus(busName), Integer.toString(deviceId)));
  }

  public static void requireCanAddress(AvionicsID aid) {
    if (!aid.transport().equals("can") || aid.address().size() != 2) {
      throw new IllegalArgumentException("CAN motor processor requires a CAN AID");
    }
  }

  public static void requireIoAddress(AvionicsID aid) {
    if (!aid.transport().equals("io") || aid.address().size() != 1) {
      throw new IllegalArgumentException(
          "Device type '" + aid.type() + "' requires an IO AID with one address part");
    }
  }
}
