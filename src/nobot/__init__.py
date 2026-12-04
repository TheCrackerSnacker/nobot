import ctypes
import sys
import threading
import time
from pathlib import Path

import glfw
import mujoco
import mujoco.viewer

WHEEL_SPEED = 4.0  # rad/s

_KEYS = {
    "UP": 0x26,
    "LEFT": 0x25,
    "DOWN": 0x28,
    "RIGHT": 0x27,
}

if sys.platform == "win32":
    _USER32 = ctypes.windll.user32
else:
    _USER32 = None


def _key_down(vk):
    return _USER32 is not None and bool(_USER32.GetAsyncKeyState(vk) & 0x8000)


class Controls:
    def __init__(self):
        self.paused = False
        self.reset_requested = threading.Event()


def main():
    # scene.xml includes robot.xml, which in turn references the CAD meshes.
    project_root = Path(__file__).resolve().parents[2]
    model_path = project_root / "scene.xml"
    model = mujoco.MjModel.from_xml_path(str(model_path))
    data = mujoco.MjData(model)

    mujoco.mj_forward(model, data)

    wheel_actuators = (
        mujoco.mj_name2id(model, mujoco.mjtObj.mjOBJ_ACTUATOR, "wheel_left"),
        mujoco.mj_name2id(model, mujoco.mjtObj.mjOBJ_ACTUATOR, "wheel_right"),
    )
    if -1 in wheel_actuators:
        raise RuntimeError("Model is missing wheel_left/wheel_right actuators")

    # Position actuators track an angle, so ramp the target to command speed.
    wheel_targets = [0.0, 0.0]

    controls = Controls()

    def on_key(keycode):
        if keycode == glfw.KEY_SPACE:
            controls.paused = not controls.paused
        elif keycode == glfw.KEY_BACKSPACE:
            controls.reset_requested.set()

    print(f"MuJoCo robot scene running: {model_path}")
    print(
        "Hold Up/Down to drive forward/back, Left/Right to turn. "
        "Space pauses/resumes, Backspace resets, and closing the window quits."
    )

    with mujoco.viewer.launch_passive(model, data, key_callback=on_key) as viewer:
        previous_time = time.monotonic()
        accumulated_time = 0.0
        timestep = model.opt.timestep

        while viewer.is_running():
            now = time.monotonic()
            elapsed = now - previous_time
            previous_time = now

            if controls.reset_requested.is_set():
                with viewer.lock():
                    mujoco.mj_resetData(model, data)
                    mujoco.mj_forward(model, data)
                wheel_targets[0] = 0.0
                wheel_targets[1] = 0.0
                controls.reset_requested.clear()
                accumulated_time = 0.0

            if controls.paused:
                accumulated_time = 0.0
            else:
                forward = int(_key_down(_KEYS["UP"])) - int(_key_down(_KEYS["DOWN"]))
                turn = int(_key_down(_KEYS["LEFT"])) - int(_key_down(_KEYS["RIGHT"]))

                # Forward uses opposite actuator signs; turning uses the same
                # sign because the wheel axes are mounted in opposite directions.
                left_command = forward + turn
                right_command = -forward + turn

                accumulated_time += elapsed
                with viewer.lock():
                    while accumulated_time >= timestep:
                        wheel_targets[0] += left_command * WHEEL_SPEED * timestep
                        wheel_targets[1] += right_command * WHEEL_SPEED * timestep
                        data.ctrl[wheel_actuators[0]] = wheel_targets[0]
                        data.ctrl[wheel_actuators[1]] = wheel_targets[1]
                        mujoco.mj_step(model, data)
                        accumulated_time -= timestep

            viewer.sync()

            # Avoid a busy loop while keeping the simulation paced to wall time.
            if not controls.paused and accumulated_time < timestep:
                time.sleep(min(timestep - accumulated_time, 0.001))
            elif controls.paused:
                time.sleep(0.01)


if __name__ == "__main__":
    main()
