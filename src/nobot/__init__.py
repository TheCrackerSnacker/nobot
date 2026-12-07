"""nobot: a MuJoCo-based FRC robot simulator."""

from nobot.bridge import Bridge
from nobot.motor import MotorConfig
from nobot.simulation import Simulation, main

__all__ = ["Bridge", "MotorConfig", "Simulation", "main"]
