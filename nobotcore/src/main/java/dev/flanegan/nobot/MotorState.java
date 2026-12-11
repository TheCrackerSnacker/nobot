package dev.flanegan.nobot;

public record MotorState(
        String name,
        double voltage,
        double torque,
        double position,
        double velocity) {}
