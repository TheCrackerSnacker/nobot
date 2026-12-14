package dev.flanegan.nobot.frc.wpilib;

import com.fasterxml.jackson.databind.JsonNode;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.JsonHelper;
import dev.flanegan.nobot.frc.NobotDevice;
import dev.flanegan.nobot.frc.devices.EncoderDevice;
import dev.flanegan.nobot.frc.processors.NobotProcessorSupport;
import java.util.Set;

public final class EncoderProcessor extends NobotProcessorSupport<Object> {
  public EncoderProcessor() {
    super("encoder", null);
  }

  @Override
  public NobotDevice<Object> loadJson(JsonNode data, AvionicsID aid) {
    JsonHelper.requireFields(data, Set.of("joint", "distance_per_joint_unit"), Set.of());
    requireIoAddress(aid);
    return new EncoderDevice(
        aid,
        Integer.parseInt(aid.address().getFirst()),
        JsonHelper.text(data, "joint"),
        JsonHelper.finiteDouble(data, "distance_per_joint_unit"));
  }
}
