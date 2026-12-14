package dev.flanegan.nobot.frc.ctre;

import com.ctre.phoenix6.hardware.TalonFX;
import com.fasterxml.jackson.databind.JsonNode;
import dev.flanegan.nobot.frc.AvionicsID;
import dev.flanegan.nobot.frc.JsonHelper;
import dev.flanegan.nobot.frc.MotorDynamicsParser;
import dev.flanegan.nobot.frc.NobotDevice;
import dev.flanegan.nobot.frc.processors.NobotProcessorSupport;
import java.util.Set;

public final class TalonFXProcessor extends NobotProcessorSupport<TalonFX> {
  public TalonFXProcessor() {
    super("talon_fx", TalonFX.class);
  }

  @Override
  public AvionicsID getDeviceAID(TalonFX device) {
    return canAID(device.getNetwork().getName(), device.getDeviceID());
  }

  @Override
  public NobotDevice<TalonFX> loadJson(JsonNode data, AvionicsID aid) {
    JsonHelper.requireFields(data, Set.of("joint", "motor"), Set.of());
    requireCanAddress(aid);
    return new TalonFXDevice(
        aid, JsonHelper.text(data, "joint"), MotorDynamicsParser.parse(data.get("motor")));
  }
}
