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
      MujocoMotor motor = simulation.getMotor(config.name());
      bindings.put(
          config.name(),
          new PwmBinding(config, new PWMMotorControllerSim(config.pwmPort()), motor));
    }
    this.bindings = Map.copyOf(bindings);
  }

  void updateMotorInputs(MujocoSimulation simulation) {
    for (PwmBinding binding : bindings.values()) {
      PwmMotorConfig config = binding.config();
      double volts = binding.sim().getThrottle() * config.motor().referenceVolts();
      double angularVelocity = simulation.getJoint(config.jointName()).velocity();
      binding.motor().setOutput(volts, config.motor().getTorque(volts, angularVelocity));
    }
  }

  private record PwmBinding(PwmMotorConfig config, PWMMotorControllerSim sim, MujocoMotor motor) {}
}
