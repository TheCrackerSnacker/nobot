package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.core.MotorConfig;
import dev.flanegan.nobot.sim.MujocoSimulation;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Connects WPILib simulation I/O to a MuJoCo plant using a hardware-map file.
 *
 * <p>Call this object's methods sequentially from the robot simulation loop.
 */
public final class NobotSimulation implements AutoCloseable {
  private static final double MAX_UPDATE_SECONDS = 0.1;

  private final MujocoSimulation simulation;
  private final HardwareMap hardwareMap;
  private final NobotProcessorRegistry processors;
  private final List<NobotDevice<?>> devices;
  private final Set<AvionicsID> registeredAids = new java.util.HashSet<>();
  private final Set<Object> registeredObjects =
      java.util.Collections.newSetFromMap(new IdentityHashMap<>());
  private long previousUpdateNanos;
  private boolean periodicStarted;
  private boolean closed;

  public NobotSimulation(Path hardwareMapPath) throws IOException {
    this(hardwareMapPath, NobotProcessorRegistry.builtins());
  }

  public NobotSimulation(Path hardwareMapPath, NobotProcessorRegistry processors)
      throws IOException {
    Objects.requireNonNull(hardwareMapPath, "hardwareMapPath");
    this.processors = Objects.requireNonNull(processors, "processors");
    hardwareMap = HardwareMapLoader.load(hardwareMapPath, processors);
    devices = List.copyOf(hardwareMap.devices().values());
    List<MotorConfig> motorConfigs =
        devices.stream().flatMap(device -> device.motorConfigs().stream()).toList();
    simulation = new MujocoSimulation(hardwareMap.scenePath(), motorConfigs);

    try {
      for (NobotDevice<?> device : devices) {
        device.bindToMujoco(simulation);
        if (!device.requiresRegistration()) {
          device.updateSensors(0.0);
        }
      }
      previousUpdateNanos = System.nanoTime();
    } catch (RuntimeException exception) {
      simulation.close();
      throw exception;
    }
  }

  public double getTime() {
    ensureOpen();
    return simulation.getTime();
  }

  public void reset() {
    ensureOpen();
    simulation.reset();
    for (NobotDevice<?> device : devices) {
      if (!device.requiresRegistration() || registeredAids.contains(device.aid())) {
        device.reset();
      }
    }
    previousUpdateNanos = System.nanoTime();
  }

  /**
   * Binds application-owned vendor objects to matching configured devices.
   *
   * <p>Processors are selected by closest compatible class. Equally specific matches are errors; a
   * failed AID lookup never falls back to another processor.
   */
  public void register(Object... vendorDevices) {
    ensureOpen();
    if (periodicStarted) {
      throw new IllegalStateException("Vendor devices must be registered before periodic updates");
    }
    Objects.requireNonNull(vendorDevices, "vendorDevices");
    List<BindingRequest> requests = new ArrayList<>();
    Set<AvionicsID> requestedAids = new java.util.HashSet<>();
    Set<Object> requestedObjects = java.util.Collections.newSetFromMap(new IdentityHashMap<>());

    for (Object vendorDevice : vendorDevices) {
      Objects.requireNonNull(vendorDevice, "vendor device");
      if (!requestedObjects.add(vendorDevice) || registeredObjects.contains(vendorDevice)) {
        throw new IllegalArgumentException("Vendor device has already been registered");
      }
      NobotProcessorRegistry.ProcessorMatch match = processors.forDevice(vendorDevice);
      AvionicsID aid =
          Objects.requireNonNull(
              getDeviceAID(match.processor(), vendorDevice),
              "Processor returned a null runtime AID");
      if (!aid.type().equals(match.processor().getTypeName())) {
        throw new IllegalArgumentException(
            "Processor '"
                + match.processor().getTypeName()
                + "' returned runtime AID with type '"
                + aid.type()
                + "'");
      }
      NobotDevice<?> configuredDevice = hardwareMap.devices().get(aid);
      if (configuredDevice == null) {
        throw new IllegalArgumentException("No configured NobotDevice matches runtime AID " + aid);
      }
      if (registeredAids.contains(aid) || !requestedAids.add(aid)) {
        throw new IllegalArgumentException("A vendor device is already registered for AID " + aid);
      }
      requests.add(new BindingRequest(vendorDevice, aid, configuredDevice));
    }

    for (BindingRequest request : requests) {
      bind(request.device(), request.vendorDevice());
      registeredAids.add(request.aid());
      registeredObjects.add(request.vendorDevice());
    }
  }

  /**
   * Advances the plant and refreshes simulated sensors.
   *
   * <p>Call this from the robot simulation loop. Nobot does not create a separate update thread.
   */
  public void periodic() {
    ensureOpen();
    if (!periodicStarted) {
      for (NobotDevice<?> device : devices) {
        if (device.requiresRegistration() && !registeredAids.contains(device.aid())) {
          throw new IllegalStateException(
              "Configured device " + device.aid() + " has no registered vendor object");
        }
      }
      periodicStarted = true;
    }

    long now = System.nanoTime();
    double elapsedSeconds =
        Math.clamp((now - previousUpdateNanos) / 1_000_000_000.0, 0.0, MAX_UPDATE_SECONDS);
    previousUpdateNanos = now;
    devices.forEach(NobotDevice::applyInputs);
    simulation.advance(elapsedSeconds);
    devices.forEach(device -> device.updateSensors(elapsedSeconds));
  }

  @Override
  public void close() {
    if (closed) {
      return;
    }
    closed = true;
    simulation.close();
  }

  private static AvionicsID getDeviceAID(NobotProcessor<?> processor, Object device) {
    return getDeviceAIDUnchecked(processor, device);
  }

  @SuppressWarnings("unchecked")
  private static <T> AvionicsID getDeviceAIDUnchecked(NobotProcessor<T> processor, Object device) {
    return processor.getDeviceAID((T) device);
  }

  @SuppressWarnings("unchecked")
  private static <T> void bind(NobotDevice<T> configuredDevice, Object vendorDevice) {
    configuredDevice.bind((T) vendorDevice);
  }

  private void ensureOpen() {
    if (closed) {
      throw new IllegalStateException("Nobot simulation is closed");
    }
  }

  private record BindingRequest(Object vendorDevice, AvionicsID aid, NobotDevice<?> device) {}
}
