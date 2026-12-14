package dev.flanegan.nobot.frc.processors;

import com.revrobotics.spark.SparkMax;
import dev.flanegan.nobot.frc.NobotProcessor;
import dev.flanegan.nobot.frc.ctre.TalonFXProcessor;
import dev.flanegan.nobot.frc.ctre.TalonFXSProcessor;
import dev.flanegan.nobot.frc.revlib.SparkFlexProcessor;
import dev.flanegan.nobot.frc.revlib.SparkMaxProcessor;
import dev.flanegan.nobot.frc.wpilib.EncoderProcessor;
import dev.flanegan.nobot.frc.wpilib.LimitSwitchProcessor;
import dev.flanegan.nobot.frc.wpilib.PwmMotorProcessor;
import java.util.List;

/** Factory for the built-in device processors. */
public final class BuiltinNobotProcessors {
  private BuiltinNobotProcessors() {}

  public static List<NobotProcessor<?>> all() {
    return List.of(
        new PwmMotorProcessor(),
        new SparkMaxProcessor<>(SparkMax.class),
        new SparkFlexProcessor(),
        new TalonFXProcessor(),
        new TalonFXSProcessor(),
        new EncoderProcessor(),
        new LimitSwitchProcessor());
  }
}
