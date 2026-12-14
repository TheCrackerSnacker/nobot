package dev.flanegan.nobot.frc.revlib;

import com.fasterxml.jackson.databind.JsonNode;
import com.revrobotics.spark.SparkBase;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.JsonHelper;
import dev.flanegan.nobot.frc.MotorDynamicsParser;
import dev.flanegan.nobot.frc.NobotDevice;
import dev.flanegan.nobot.frc.devices.SparkDevice;
import dev.flanegan.nobot.frc.processors.NobotProcessorSupport;
import java.util.Set;

public class SparkMaxProcessor<T extends SparkBase> extends NobotProcessorSupport<T> {
  public SparkMaxProcessor(Class<T> deviceClass) {
    this("sparkmax", deviceClass);
  }

  protected SparkMaxProcessor(String typeName, Class<T> deviceClass) {
    super(typeName, deviceClass);
  }

  @Override
  public AvionicsID getDeviceAID(T device) {
    return canAID(device.getCanPort().name(), device.getDeviceId());
  }

  @Override
  public NobotDevice<T> loadJson(JsonNode data, AvionicsID aid) {
    JsonHelper.requireFields(data, Set.of("joint", "motor"), Set.of());
    requireCanAddress(aid);
    return new SparkDevice<>(
        aid, JsonHelper.text(data, "joint"), MotorDynamicsParser.parse(data.get("motor")));
  }
}
