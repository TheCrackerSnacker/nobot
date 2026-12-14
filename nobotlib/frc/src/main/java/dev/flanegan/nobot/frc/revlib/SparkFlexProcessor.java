package dev.flanegan.nobot.frc.revlib;

import com.revrobotics.spark.SparkFlex;

public final class SparkFlexProcessor extends SparkMaxProcessor<SparkFlex> {
  public SparkFlexProcessor() {
    super("sparkflex", SparkFlex.class);
  }
}
