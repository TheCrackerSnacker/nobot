"""GLFW keyboard client for the nobot simulator."""

from __future__ import annotations

import argparse
import socket
import time
import uuid

import glfw
from google.protobuf.message import DecodeError
from OpenGL import GL

from nobot.config import (
    DEFAULT_COMMAND_PORT,
    DEFAULT_DRIVE_VOLTAGE,
    DEFAULT_HOST,
    DEFAULT_PINION_VOLTAGE,
    DEFAULT_STATE_PORT,
    PROTOCOL_VERSION,
)
from nobot.protocol import nobot_pb2


def _clamp(value: float, low: float, high: float) -> float:
    return max(low, min(high, value))


def _key_down(window, key: int) -> bool:
    return glfw.get_key(window, key) == glfw.PRESS


class DriveClient:
    def __init__(self, args: argparse.Namespace) -> None:
        self.host = args.host
        self.command_port = args.command_port
        self.state_port = args.state_port
        self.max_voltage = args.voltage
        self.pinion_voltage = args.pinion_voltage

        self.session_id = uuid.uuid4().hex
        self.sequence = 0
        self.socket = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.socket.setblocking(False)

        self.window = None
        self.focused = True
        self.latest_snapshot: nobot_pb2.StateSnapshot | None = None
        self.last_title_time = 0.0

    def run(self) -> None:
        if not glfw.init():
            raise RuntimeError("GLFW initialization failed")

        try:
            self.window = glfw.create_window(
                420, 100, "nobot drive - waiting for simulator", None, None
            )
            if self.window is None:
                raise RuntimeError("Could not create the drive client window")

            glfw.make_context_current(self.window)
            glfw.swap_interval(1)
            glfw.set_window_focus_callback(self.window, self._on_focus)
            GL.glClearColor(0.06, 0.07, 0.09, 1.0)

            self._loop()
        finally:
            # Stop the robot if the client exits with a key held.
            self._send(0.0, 0.0, 0.0)
            if self.window is not None:
                glfw.destroy_window(self.window)
            glfw.terminate()
            self.socket.close()

    def _loop(self) -> None:
        window = self.window
        assert window is not None

        while not glfw.window_should_close(window):
            frame_start = time.monotonic()
            glfw.poll_events()

            if _key_down(window, glfw.KEY_ESCAPE):
                glfw.set_window_should_close(window, True)

            forward = 0
            turn = 0
            if self.focused:
                forward = int(_key_down(window, glfw.KEY_W)) - int(
                    _key_down(window, glfw.KEY_S)
                )
                turn = int(_key_down(window, glfw.KEY_A)) - int(
                    _key_down(window, glfw.KEY_D)
                )

            left = _clamp(forward + turn, -1.0, 1.0) * self.max_voltage
            right = _clamp(-forward + turn, -1.0, 1.0) * self.max_voltage
            pinion = 0.0
            if self.focused:
                pinion = (
                    int(_key_down(window, glfw.KEY_J))
                    - int(_key_down(window, glfw.KEY_K))
                ) * self.pinion_voltage

            self._send(left, right, pinion)
            self._receive()
            self._update_title(left, right, pinion)

            GL.glClear(GL.GL_COLOR_BUFFER_BIT)
            glfw.swap_buffers(window)

            remaining = (1.0 / 60.0) - (time.monotonic() - frame_start)
            if remaining > 0.0:
                time.sleep(remaining)

    def _send(self, left: float, right: float, pinion: float) -> None:
        self.sequence += 1
        command = nobot_pb2.Command(
            schema_version=PROTOCOL_VERSION,
            session_id=self.session_id,
            sequence=self.sequence,
            client_time=time.monotonic(),
        )
        for name, volts in (
            ("wheel_left", left),
            ("wheel_right", right),
            ("pinion", pinion),
        ):
            setpoint = command.motors.add()
            setpoint.name = name
            setpoint.volts = volts

        try:
            self.socket.sendto(
                command.SerializeToString(), (self.host, self.command_port)
            )
        except OSError:
            # The simulator may not be running yet; the next frame retries.
            pass

    def _receive(self) -> None:
        while True:
            try:
                payload, address = self.socket.recvfrom(65535)
            except BlockingIOError, OSError:
                break

            if address[1] != self.state_port:
                continue

            snapshot = nobot_pb2.StateSnapshot()
            try:
                snapshot.ParseFromString(payload)
            except DecodeError:
                continue

            if snapshot.schema_version != PROTOCOL_VERSION:
                continue
            if snapshot.session_id != self.session_id:
                continue
            if (
                self.latest_snapshot is not None
                and snapshot.sequence <= self.latest_snapshot.sequence
            ):
                continue

            self.latest_snapshot = snapshot

    def _update_title(self, left: float, right: float, pinion: float) -> None:
        window = self.window
        if window is None:
            return

        now = time.monotonic()
        if now - self.last_title_time < 0.1:
            return
        self.last_title_time = now

        if self.latest_snapshot is None:
            state = "waiting for simulator"
        else:
            motors = " ".join(
                f"{motor.name}={motor.volts:+.1f}V"
                for motor in self.latest_snapshot.motors
            )
            state = (
                f"t={self.latest_snapshot.sim_time:.2f}s "
                f"#{self.latest_snapshot.sequence} {motors}"
            )
            if self.latest_snapshot.paused:
                state += " PAUSED"

        glfw.set_window_title(
            window,
            f"nobot drive | L {left:+.1f}V R {right:+.1f}V "
            f"P {pinion:+.1f}V (J/K) | {state}",
        )

    def _on_focus(self, window, focused: int) -> None:
        self.focused = bool(focused)
        if not self.focused:
            self._send(0.0, 0.0, 0.0)


def main(argv: list[str] | None = None) -> None:
    parser = argparse.ArgumentParser(description="Drive nobot with WASD and J/K")
    parser.add_argument(
        "--host",
        default=DEFAULT_HOST,
        help=f"Simulator host (default: {DEFAULT_HOST})",
    )
    parser.add_argument(
        "--command-port",
        type=int,
        default=DEFAULT_COMMAND_PORT,
        help=f"Simulator command port (default: {DEFAULT_COMMAND_PORT})",
    )
    parser.add_argument(
        "--state-port",
        type=int,
        default=DEFAULT_STATE_PORT,
        help=(
            "Simulator state port (default: "
            f"{DEFAULT_STATE_PORT}); snapshots return to this socket"
        ),
    )
    parser.add_argument(
        "--voltage",
        type=float,
        default=DEFAULT_DRIVE_VOLTAGE,
        help=f"Maximum motor voltage (default: {DEFAULT_DRIVE_VOLTAGE})",
    )
    parser.add_argument(
        "--pinion-voltage",
        type=float,
        default=DEFAULT_PINION_VOLTAGE,
        help=f"Pinion voltage while J/K is held (default: {DEFAULT_PINION_VOLTAGE})",
    )
    DriveClient(parser.parse_args(argv)).run()


if __name__ == "__main__":
    main()
