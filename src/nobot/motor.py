"""Generalized motor attached to a rotational MuJoCo joint."""

from __future__ import annotations

from dataclasses import dataclass

import mujoco


@dataclass(frozen=True)
class MotorState:
    name: str
    volts: float
    torque: float
    current: float
    position: float
    velocity: float


@dataclass(frozen=True)
class MotorConfig:
    """Configuration for a motor and the MuJoCo joint it drives."""

    name: str
    joint_name: str
    max_voltage: float
    max_torque: float

    def __post_init__(self) -> None:
        if not self.name:
            raise ValueError("Motor name must not be empty")
        if not self.joint_name:
            raise ValueError("Motor joint name must not be empty")
        if self.max_voltage <= 0.0:
            raise ValueError("Motor max_voltage must be greater than zero")
        if self.max_torque < 0.0:
            raise ValueError("Motor max_torque must not be negative")


class Motor:
    """A voltage-controlled motor bound to a hinge joint.

    For now the motor model is deliberately simple: a voltage produces a
    proportional torque. A future motor model can add resistance, back-EMF,
    current limits, and a motor catalog without changing the rest of the
    simulator.
    """

    def __init__(self, config: MotorConfig) -> None:
        self.config = config
        self.name = config.name
        self.joint_name = config.joint_name
        self.max_voltage = config.max_voltage
        self.max_torque = config.max_torque

        self._joint_id = -1
        self._dof_address = -1
        self._qpos_address = -1
        self._voltage = 0.0

    def bind(self, model: mujoco.MjModel) -> None:
        """Resolve the joint addresses and validate that it is rotational."""
        joint_id = mujoco.mj_name2id(model, mujoco.mjtObj.mjOBJ_JOINT, self.joint_name)
        if joint_id == -1:
            raise ValueError(f"Joint {self.joint_name!r} was not found in the model")

        joint_type = model.jnt_type[joint_id]
        if joint_type != mujoco.mjtJoint.mjJNT_HINGE:
            raise ValueError(
                f"Motor {self.name!r} requires a hinge joint, but "
                f"{self.joint_name!r} has type {joint_type}"
            )

        self._joint_id = int(joint_id)
        self._dof_address = int(model.jnt_dofadr[joint_id])
        self._qpos_address = int(model.jnt_qposadr[joint_id])

    @property
    def voltage(self) -> float:
        return self._voltage

    @property
    def torque(self) -> float:
        return self._voltage * self.max_torque / self.max_voltage

    def set_voltage(self, volts: float) -> None:
        self._voltage = max(-self.max_voltage, min(self.max_voltage, volts))

    def zero(self) -> None:
        self._voltage = 0.0

    def clear(self, data: mujoco.MjData) -> None:
        """Remove this motor's applied torque for the next substep."""
        self._require_bound()
        data.qfrc_applied[self._dof_address] = 0.0

    def apply(self, data: mujoco.MjData) -> None:
        """Apply the current voltage as torque on the bound joint."""
        self._require_bound()
        data.qfrc_applied[self._dof_address] += self.torque

    def state(self, data: mujoco.MjData) -> MotorState:
        """Return the motor values published in a state snapshot."""
        self._require_bound()
        return MotorState(
            name=self.name,
            volts=self._voltage,
            torque=self.torque,
            current=0.0,
            position=float(data.qpos[self._qpos_address]),
            velocity=float(data.qvel[self._dof_address]),
        )

    def _require_bound(self) -> None:
        if self._dof_address < 0:
            raise RuntimeError(f"Motor {self.name!r} has not been bound to a model")

    def __repr__(self) -> str:
        return (
            f"Motor(name={self.name!r}, joint={self.joint_name!r}, "
            f"voltage={self._voltage:.3f} V, torque={self.torque:.3f} Nm)"
        )
