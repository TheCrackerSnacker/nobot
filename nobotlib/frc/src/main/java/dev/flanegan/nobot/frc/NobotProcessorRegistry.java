package dev.flanegan.nobot.frc;

import dev.flanegan.nobot.frc.processors.BuiltinNobotProcessors;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;

/** Explicit registry of device processors used for configuration loading and runtime dispatch. */
public final class NobotProcessorRegistry {
  private final Map<String, NobotProcessor<?>> byType;
  private final List<NobotProcessor<?>> processors;

  public NobotProcessorRegistry(List<? extends NobotProcessor<?>> processors) {
    Objects.requireNonNull(processors, "processors");
    Map<String, NobotProcessor<?>> byType = new LinkedHashMap<>();
    List<NobotProcessor<?>> copy = new ArrayList<>();
    for (NobotProcessor<?> processor : processors) {
      Objects.requireNonNull(processor, "processor");
      String typeName = processor.getTypeName();
      if (typeName == null || typeName.isBlank()) {
        throw new IllegalArgumentException("Processor type name must not be blank");
      }
      if (byType.putIfAbsent(typeName, processor) != null) {
        throw new IllegalArgumentException("Duplicate processor type: " + typeName);
      }
      copy.add(processor);
    }
    this.byType = Collections.unmodifiableMap(byType);
    this.processors = List.copyOf(copy);
  }

  public static NobotProcessorRegistry builtins() {
    return new NobotProcessorRegistry(BuiltinNobotProcessors.all());
  }

  /** Returns the built-in processors extended with application or library processors. */
  public static NobotProcessorRegistry builtinsWith(
      List<? extends NobotProcessor<?>> additionalProcessors) {
    Objects.requireNonNull(additionalProcessors, "additionalProcessors");
    List<NobotProcessor<?>> all = new ArrayList<>(BuiltinNobotProcessors.all());
    all.addAll(additionalProcessors);
    return new NobotProcessorRegistry(all);
  }

  NobotProcessor<?> forType(String typeName) {
    NobotProcessor<?> processor = byType.get(typeName);
    if (processor == null) {
      throw new IllegalArgumentException("Unknown device processor type: " + typeName);
    }
    return processor;
  }

  ProcessorMatch forDevice(Object device) {
    Objects.requireNonNull(device, "device");
    Class<?> runtimeClass = device.getClass();
    List<ProcessorMatch> matches = new ArrayList<>();
    for (NobotProcessor<?> processor : processors) {
      Class<?> candidate = processor.getDeviceClass();
      if (candidate != null && candidate.isAssignableFrom(runtimeClass)) {
        matches.add(new ProcessorMatch(processor, classDistance(runtimeClass, candidate)));
      }
    }
    if (matches.isEmpty()) {
      throw new IllegalArgumentException(
          "No device processor accepts runtime class " + runtimeClass.getName());
    }
    matches.sort((left, right) -> Integer.compare(left.distance(), right.distance()));
    if (matches.size() > 1 && matches.getFirst().distance() == matches.get(1).distance()) {
      throw new IllegalArgumentException(
          "Ambiguous device processors for "
              + runtimeClass.getName()
              + ": "
              + matchingNames(matches, matches.getFirst().distance()));
    }
    return matches.getFirst();
  }

  private static List<String> matchingNames(List<ProcessorMatch> matches, int distance) {
    return matches.stream()
        .filter(match -> match.distance() == distance)
        .map(match -> match.processor().getTypeName())
        .toList();
  }

  private static int classDistance(Class<?> runtimeClass, Class<?> targetClass) {
    Queue<Class<?>> queue = new ArrayDeque<>();
    Map<Class<?>, Integer> distances = new IdentityHashMap<>();
    queue.add(runtimeClass);
    distances.put(runtimeClass, 0);
    while (!queue.isEmpty()) {
      Class<?> current = queue.remove();
      int distance = distances.get(current);
      if (current == targetClass) {
        return distance;
      }
      Class<?> parent = current.getSuperclass();
      if (parent != null && distances.putIfAbsent(parent, distance + 1) == null) {
        queue.add(parent);
      }
      for (Class<?> implemented : current.getInterfaces()) {
        if (distances.putIfAbsent(implemented, distance + 1) == null) {
          queue.add(implemented);
        }
      }
    }
    return Integer.MAX_VALUE;
  }

  record ProcessorMatch(NobotProcessor<?> processor, int distance) {}
}
