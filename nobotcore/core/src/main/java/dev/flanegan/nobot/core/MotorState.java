package dev.flanegan.nobot.core;

public record MotorState(
        String name,
        double voltage,
        double torque,
        double position,
        double velocity) {}
