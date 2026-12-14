package dev.flanegan.nobot.frc.ctre;

import com.ctre.phoenix6.hardware.TalonFXS;
import com.fasterxml.jackson.databind.JsonNode;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.JsonHelper;
import dev.flanegan.nobot.frc.MotorDynamicsParser;
import dev.flanegan.nobot.frc.NobotDevice;
import dev.flanegan.nobot.frc.devices.TalonFxsDevice;
import dev.flanegan.nobot.frc.processors.NobotProcessorSupport;
import java.util.Set;

public final class TalonFXSProcessor extends NobotProcessorSupport<TalonFXS> {
  public TalonFxsProcessor() {
    super("talon_fxs", TalonFXS.class);
  }

  @Override
  public AvionicsID getDeviceAID(TalonFXS device) {
    return canAID(device.getNetwork().getName(), device.getDeviceID());
  }

  @Override
  public NobotDevice<TalonFXS> loadJson(JsonNode data, AvionicsID aid) {
    JsonHelper.requireFields(data, Set.of("joint", "motor"), Set.of());
    requireCanAddress(aid);
    return new TalonFxsDevice(
        aid, JsonHelper.text(data, "joint"), MotorDynamicsParser.parse(data.get("motor")));
  }
}
