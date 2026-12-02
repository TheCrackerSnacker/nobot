from pathlib import Path
import threading
import time

import glfw
import mujoco
import mujoco.viewer


INITIAL_ANGLE = 0.5


class Controls:
    def __init__(self):
        self.paused = False
        self.reset_requested = threading.Event()


def main():
    model_path = Path(__file__).with_name("pendulum.xml")
    model = mujoco.MjModel.from_xml_path(str(model_path))
    data = mujoco.MjData(model)

    if model.nq != 1 or model.nv != 1:
        raise RuntimeError("Expected the pendulum model to have one degree of freedom")

    data.qpos[0] = INITIAL_ANGLE
    mujoco.mj_forward(model, data)

    controls = Controls()

    def on_key(keycode):
        if keycode == glfw.KEY_SPACE:
            controls.paused = not controls.paused
        elif keycode == glfw.KEY_BACKSPACE:
            controls.reset_requested.set()

    print("MuJoCo pendulum running in the OpenGL viewer.")
    print("Press Space to pause/resume and Backspace to reset. Close the window to quit.")

    with mujoco.viewer.launch_passive(
        model, data, key_callback=on_key
    ) as viewer:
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
                    data.qpos[0] = INITIAL_ANGLE
                    mujoco.mj_forward(model, data)
                controls.reset_requested.clear()
                accumulated_time = 0.0

            if controls.paused:
                accumulated_time = 0.0
            else:
                accumulated_time += elapsed
                with viewer.lock():
                    while accumulated_time >= timestep:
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
