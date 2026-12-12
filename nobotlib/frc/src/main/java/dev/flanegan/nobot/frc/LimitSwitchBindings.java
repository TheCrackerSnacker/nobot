package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.sim.MujocoSimulation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.wpilib.simulation.DIOSim;

/** Creates limit-switch bindings and updates their values from the simulated joints. */
final class LimitSwitchBindings {
  private final Map<String, LimitSwitchBinding> bindings;

  LimitSwitchBindings(List<LimitSwitchConfig> configs) {
    Map<String, LimitSwitchBinding> bindings = new LinkedHashMap<>();
    for (LimitSwitchConfig config : configs) {
      bindings.put(config.name(), new LimitSwitchBinding(config, new DIOSim(config.dioPort())));
    }
    this.bindings = Map.copyOf(bindings);
  }

  void update(MujocoSimulation simulation) {
    for (LimitSwitchBinding binding : bindings.values()) {
      LimitSwitchConfig config = binding.config();
      double position = simulation.getJoint(config.jointName()).position();
      boolean triggered =
          switch (config.triggerWhen()) {
            case AT_OR_BELOW -> position <= config.thresholdPosition();
            case AT_OR_ABOVE -> position >= config.thresholdPosition();
          };
      binding.sim().setValue(triggered == config.activeValue());
    }
  }

  private record LimitSwitchBinding(LimitSwitchConfig config, DIOSim sim) {}
}
