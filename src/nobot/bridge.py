"""UDP bridge between the simulator and the drive client."""

from __future__ import annotations

import math
import socket

import mujoco
from google.protobuf.message import DecodeError

from nobot.config import PROTOCOL_VERSION
from nobot.motor import Motor
from nobot.protocol import nobot_pb2


class Bridge:
    """Owns the command and state UDP sockets."""

    def __init__(self, command_port: int, state_port: int) -> None:
        self.command_socket = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.command_socket.bind(("127.0.0.1", command_port))
        self.command_socket.setblocking(False)

        self.state_socket = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.state_socket.bind(("127.0.0.1", state_port))
        self.state_socket.setblocking(False)

        self._client_address: tuple[str, int] | None = None
        self._session_id = ""
        self._last_command_sequence = -1
        self._state_sequence = 0
        self._motors: dict[str, Motor] = {}

    def register_motor(self, motor: Motor) -> None:
        """Register a motor that receives commands and appears in snapshots."""
        if motor.name in self._motors:
            raise ValueError(f"Motor {motor.name!r} is already registered")
        self._motors[motor.name] = motor

    def flush_commands(self) -> None:
        """Consume all queued commands and keep the newest valid one."""
        while True:
            try:
                payload, address = self.command_socket.recvfrom(65535)
            except BlockingIOError:
                break
            except OSError:
                break

            command = nobot_pb2.Command()
            try:
                command.ParseFromString(payload)
            except DecodeError:
                continue

            if command.schema_version != PROTOCOL_VERSION:
                continue

            if command.session_id != self._session_id:
                self._session_id = command.session_id
                self._last_command_sequence = -1
                for motor in self._motors.values():
                    motor.zero()

            if command.sequence <= self._last_command_sequence:
                continue

            self._last_command_sequence = command.sequence
            self._client_address = address

            for setpoint in command.motors:
                motor = self._motors.get(setpoint.name)
                if motor is not None:
                    motor.set_voltage(setpoint.volts)

    def publish(self, data: mujoco.MjData, paused: bool) -> None:
        """Publish one snapshot to the most recent command sender."""
        if self._client_address is None:
            return

        self._state_sequence += 1
        x, y, z = (float(value) for value in data.qpos[:3])
        w, qx, qy, qz = (float(value) for value in data.qpos[3:7])
        yaw = math.atan2(
            2.0 * (w * qz + qx * qy),
            1.0 - 2.0 * (qy * qy + qz * qz),
        )

        snapshot = nobot_pb2.StateSnapshot(
            schema_version=PROTOCOL_VERSION,
            session_id=self._session_id,
            generation=0,
            sequence=self._state_sequence,
            sim_time=float(data.time),
            paused=paused,
            x=x,
            y=y,
            z=z,
            yaw=yaw,
        )

        for motor in self._motors.values():
            state = motor.state(data)
            motor_state = snapshot.motors.add()
            motor_state.name = state.name
            motor_state.volts = state.volts
            motor_state.torque = state.torque
            motor_state.current = state.current
            motor_state.position = state.position
            motor_state.velocity = state.velocity

        try:
            self.state_socket.sendto(snapshot.SerializeToString(), self._client_address)
        except OSError:
            # A client that has gone away must not stop the physics loop.
            pass

    def close(self) -> None:
        self.command_socket.close()
        self.state_socket.close()
