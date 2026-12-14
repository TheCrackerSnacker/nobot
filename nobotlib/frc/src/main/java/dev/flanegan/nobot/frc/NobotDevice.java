package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.core.MotorConfig;
import dev.flanegan.nobot.sim.MujocoSimulation;

import java.util.List;

/** Runtime behavior for one device configured in the hardware map. */
public interface NobotDevice<T> {
  AvionicsID aid();

  /** Device-specific MuJoCo actuators needed when the plant is constructed. */
  default List<MotorConfig> motorConfigs() {
    return List.of();
  }

  /** Binds any MuJoCo resources this device needs through the compatibility layer. */
  void bindToMujoco(MujocoSimulation mujocoMap);

  /** Binds the application-owned vendor object, when this device requires one. */
  default void bind(T device) {}

  /** Whether registration of an application-owned vendor object is required. */
  default boolean requiresRegistration() {
    return false;
  }

  default void reset() {
    updateSensors(0.0);
  }

  void applyInputs();

  void updateSensors(double elapsedSeconds);
}
