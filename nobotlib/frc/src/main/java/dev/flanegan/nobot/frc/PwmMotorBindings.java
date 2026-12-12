package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.sim.MujocoMotor;
import dev.flanegan.nobot.sim.MujocoSimulation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.wpilib.simulation.PWMMotorControllerSim;

/** Creates PWM-to-plant motor bindings and applies their simulated controller inputs. */
final class PwmMotorBindings {
  private final Map<String, PwmBinding> bindings;

  PwmMotorBindings(List<PwmMotorConfig> configs, MujocoSimulation simulation) {
    Map<String, PwmBinding> bindings = new LinkedHashMap<>();
    for (PwmMotorConfig config : configs) {
      MujocoMotor motor = simulation.getMotor(config.motor().name());
      bindings.put(
          config.motor().name(),
          new PwmBinding(config, new PWMMotorControllerSim(config.pwmPort()), motor));
    }
    this.bindings = Map.copyOf(bindings);
  }

  void updateMotorInputs() {
    for (PwmBinding binding : bindings.values()) {
      binding
          .motor()
          .setVoltage(binding.sim().getThrottle() * binding.config().motor().maxVoltage());
    }
  }

  private record PwmBinding(PwmMotorConfig config, PWMMotorControllerSim sim, MujocoMotor motor) {}
}
