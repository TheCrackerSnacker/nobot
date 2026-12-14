package dev.flanegan.nobot.frc.wpilib;

import com.fasterxml.jackson.databind.JsonNode;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.JsonHelper;
import dev.flanegan.nobot.frc.NobotDevice;
import dev.flanegan.nobot.frc.devices.LimitSwitchDevice;
import dev.flanegan.nobot.frc.devices.TriggerWhen;
import dev.flanegan.nobot.frc.processors.NobotProcessorSupport;
import java.util.Set;

public final class LimitSwitchProcessor extends NobotProcessorSupport<Object> {
  public LimitSwitchProcessor() {
    super("limit_switch", null);
  }

  @Override
  public NobotDevice<Object> loadJson(JsonNode data, AvionicsID aid) {
    JsonHelper.requireFields(
        data, Set.of("joint", "threshold_position", "trigger_when", "active_value"), Set.of());
    requireIoAddress(aid);
    TriggerWhen triggerWhen =
        switch (JsonHelper.text(data, "trigger_when")) {
          case "at_or_below" -> TriggerWhen.AT_OR_BELOW;
          case "at_or_above" -> TriggerWhen.AT_OR_ABOVE;
          default ->
              throw new IllegalArgumentException(
                  "Unknown limit-switch trigger_when: " + data.get("trigger_when").asText());
        };
    return new LimitSwitchDevice(
        aid,
        Integer.parseInt(aid.address().getFirst()),
        JsonHelper.text(data, "joint"),
        JsonHelper.finiteDouble(data, "threshold_position"),
        triggerWhen,
        JsonHelper.bool(data, "active_value"));
  }
}
