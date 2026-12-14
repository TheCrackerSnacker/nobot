package dev.flanegan.nobot.frc.wpilib;

import com.fasterxml.jackson.databind.JsonNode;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.JsonHelper;
import dev.flanegan.nobot.frc.MotorDynamicsParser;
import dev.flanegan.nobot.frc.NobotDevice;
import dev.flanegan.nobot.frc.devices.PwmMotorDevice;
import dev.flanegan.nobot.frc.processors.NobotProcessorSupport;
import java.util.Set;

public final class PwmMotorProcessor extends NobotProcessorSupport<Object> {
  public PwmMotorProcessor() {
    super("pwm_motor", null);
  }

  @Override
  public NobotDevice<Object> loadJson(JsonNode data, AvionicsID aid) {
    JsonHelper.requireFields(data, Set.of("joint", "motor"), Set.of());
    requireIoAddress(aid);
    return new PwmMotorDevice(
        aid,
        Integer.parseInt(aid.address().getFirst()),
        JsonHelper.text(data, "joint"),
        MotorDynamicsParser.parse(data.get("motor")));
  }
}
