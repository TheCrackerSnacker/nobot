package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.core.JointState;
import dev.flanegan.nobot.sim.MujocoSimulation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.wpilib.simulation.EncoderSim;

/** Creates encoder bindings and refreshes encoder readings from the simulated joints. */
final class EncoderBindings {
  private final Map<String, EncoderBinding> bindings;

  EncoderBindings(List<EncoderConfig> configs) {
    Map<String, EncoderBinding> bindings = new LinkedHashMap<>();
    for (EncoderConfig config : configs) {
      bindings.put(
          config.name(), new EncoderBinding(config, EncoderSim.createForChannel(config.dioA())));
    }
    this.bindings = Map.copyOf(bindings);
  }

  void update(MujocoSimulation simulation) {
    for (EncoderBinding binding : bindings.values()) {
      JointState joint = simulation.getJoint(binding.config().jointName());
      binding.sim().setDistance(joint.position() * binding.config().distancePerJointUnit());
      binding.sim().setRate(joint.velocity() * binding.config().distancePerJointUnit());
    }
  }

  private record EncoderBinding(EncoderConfig config, EncoderSim sim) {}
}
