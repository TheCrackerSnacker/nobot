"""MuJoCo simulator process with the UDP bridge."""

from __future__ import annotations

import argparse
import threading
import time
from pathlib import Path

import glfw
import mujoco
import mujoco.viewer

from nobot.bridge import Bridge
from nobot.config import (
    DEFAULT_COMMAND_PORT,
    DEFAULT_PINION_VOLTAGE,
    DEFAULT_STATE_PORT,
    DEFAULT_TORQUE_PER_VOLT,
    DEFAULT_VOLTAGE_LIMIT,
)
from nobot.motor import Motor, MotorConfig

MOTOR_JOINTS = (
    ("wheel_left", "wheel_left"),
    ("wheel_right", "wheel_right"),
    ("pinion", "pinion"),
)
MOTOR_ACTUATORS = {motor_name for motor_name, _ in MOTOR_JOINTS}

PAUSED_SNAPSHOT_INTERVAL = 0.1  # seconds


class Controls:
    def __init__(self) -> None:
        self.paused = False
        self.reset_requested = threading.Event()

    def on_key(self, keycode: int) -> None:
        if keycode == glfw.KEY_SPACE:
            self.paused = not self.paused
        elif keycode == glfw.KEY_BACKSPACE:
            self.reset_requested.set()


class Simulation:
    """Owns MuJoCo state and the motors that drive it."""

    def __init__(
        self,
        model: mujoco.MjModel,
        motor_configs: list[MotorConfig],
        bridge: Bridge,
    ) -> None:
        self.model = model
        self.data = mujoco.MjData(model)
        self.timestep = float(model.opt.timestep)
        self.motors = [Motor(config) for config in motor_configs]

        for motor in self.motors:
            motor.bind(model)
            bridge.register_motor(motor)

        mujoco.mj_forward(model, self.data)

    def update(self) -> None:
        """Advance the model by exactly one configured MuJoCo timestep."""
        for motor in self.motors:
            motor.clear(self.data)
        for motor in self.motors:
            motor.apply(self.data)
        mujoco.mj_step(self.model, self.data)

    def reset(self) -> None:
        """Restore the model's initial state and clear all motor commands."""
        mujoco.mj_resetData(self.model, self.data)
        for motor in self.motors:
            motor.zero()
        mujoco.mj_forward(self.model, self.data)


def load_model(model_path: Path) -> mujoco.MjModel:
    """Load the scene and strip position actuators replaced by motor models.

    The CAD exporter adds position servos for the motorized joints. They would
    fight the torque-based motors, so remove them before compiling the model.
    """
    spec = mujoco.MjSpec.from_file(str(model_path))
    for actuator in list(spec.actuators):
        if actuator.name in MOTOR_ACTUATORS:
            spec.delete(actuator)

    model = spec.compile()
    if model.nu != 0:
        raise RuntimeError(
            "Unexpected actuators remain in the model; configured motors must "
            f"be the only actuation (found {model.nu})"
        )
    return model


def _handle_reset(viewer, simulation: Simulation, controls: Controls) -> bool:
    if not controls.reset_requested.is_set():
        return False

    with viewer.lock():
        simulation.reset()
    controls.reset_requested.clear()
    return True


def _advance_substeps(
    viewer,
    simulation: Simulation,
    bridge: Bridge,
    accumulated_time: float,
) -> float:
    with viewer.lock():
        while accumulated_time >= simulation.timestep:
            bridge.flush_commands()
            simulation.update()
            bridge.publish(simulation.data, paused=False)
            accumulated_time -= simulation.timestep
    return accumulated_time


def _run_viewer_loop(
    viewer, simulation: Simulation, bridge: Bridge, controls: Controls
) -> None:
    previous_time = time.monotonic()
    accumulated_time = 0.0
    last_paused_snapshot = 0.0

    while viewer.is_running():
        now = time.monotonic()
        elapsed = now - previous_time
        previous_time = now

        # Accept commands while paused so the first resumed step uses the
        # newest voltages.
        bridge.flush_commands()
        if _handle_reset(viewer, simulation, controls):
            accumulated_time = 0.0

        if controls.paused:
            accumulated_time = 0.0
            if now - last_paused_snapshot >= PAUSED_SNAPSHOT_INTERVAL:
                with viewer.lock():
                    bridge.publish(simulation.data, paused=True)
                last_paused_snapshot = now
        else:
            accumulated_time += elapsed
            accumulated_time = _advance_substeps(
                viewer, simulation, bridge, accumulated_time
            )

        viewer.sync()
        _pace_loop(controls, accumulated_time, simulation.timestep)


def _pace_loop(controls: Controls, accumulated_time: float, timestep: float) -> None:
    # Avoid a busy loop while keeping the simulation paced to wall time.
    if controls.paused:
        time.sleep(0.01)
    elif accumulated_time < timestep:
        time.sleep(min(timestep - accumulated_time, 0.001))


def _motor_configs(args: argparse.Namespace) -> list[MotorConfig]:
    return [
        MotorConfig(
            name=motor_name,
            joint_name=joint_name,
            max_voltage=(
                args.pinion_voltage_limit
                if motor_name == "pinion"
                else args.voltage_limit
            ),
            max_torque=args.torque_per_volt
            * (
                args.pinion_voltage_limit
                if motor_name == "pinion"
                else args.voltage_limit
            ),
        )
        for motor_name, joint_name in MOTOR_JOINTS
    ]


def run(args: argparse.Namespace) -> None:
    project_root = Path(__file__).resolve().parents[2]
    model_path = Path(args.model) if args.model else project_root / "scene.xml"
    model_path = model_path.resolve()
    model = load_model(model_path)
    bridge = Bridge(args.command_port, args.state_port)

    try:
        simulation = Simulation(model, _motor_configs(args), bridge)
        controls = Controls()
        print(f"MuJoCo robot scene running: {model_path}")
        print(
            f"Commands: udp://127.0.0.1:{args.command_port}  "
            f"State: udp://127.0.0.1:{args.state_port}"
        )
        print("Run 'nobot-client' in another terminal to drive with WASD and J/K.")
        print("J/K run the pinion motor in opposite directions.")
        print("Space pauses/resumes, Backspace resets, and closing the window quits.")

        with mujoco.viewer.launch_passive(
            model, simulation.data, key_callback=controls.on_key
        ) as viewer:
            _run_viewer_loop(viewer, simulation, bridge, controls)
    finally:
        bridge.close()


def main(argv: list[str] | None = None) -> None:
    parser = argparse.ArgumentParser(description="Run the nobot MuJoCo simulator")
    parser.add_argument(
        "--model",
        help="Path to the MJCF scene (defaults to scene.xml in the project root)",
    )
    parser.add_argument(
        "--command-port",
        type=int,
        default=DEFAULT_COMMAND_PORT,
        help=f"UDP port for motor commands (default: {DEFAULT_COMMAND_PORT})",
    )
    parser.add_argument(
        "--state-port",
        type=int,
        default=DEFAULT_STATE_PORT,
        help=f"UDP port for state snapshots (default: {DEFAULT_STATE_PORT})",
    )
    parser.add_argument(
        "--torque-per-volt",
        type=float,
        default=DEFAULT_TORQUE_PER_VOLT,
        help=f"Motor torque constant in Nm/V (default: {DEFAULT_TORQUE_PER_VOLT})",
    )
    parser.add_argument(
        "--voltage-limit",
        type=float,
        default=DEFAULT_VOLTAGE_LIMIT,
        help=f"Absolute motor voltage limit (default: {DEFAULT_VOLTAGE_LIMIT})",
    )
    parser.add_argument(
        "--pinion-voltage-limit",
        type=float,
        default=DEFAULT_PINION_VOLTAGE,
        help=f"Absolute pinion voltage limit (default: {DEFAULT_PINION_VOLTAGE})",
    )
    run(parser.parse_args(argv))


if __name__ == "__main__":
    main()
