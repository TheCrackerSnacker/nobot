# Basic MuJoCo Python Simulation

A small Python program that loads a pendulum model and displays it in MuJoCo's
OpenGL viewer. It is independent of the FRC architecture and has no network,
JNI, or robot-code integration.

## Create and activate the Conda environment

From the repository root:

```powershell
conda env create -f basic_sim/environment.yml
conda activate mujoco-basic
```

To update the environment after changing its dependencies:

```powershell
conda env update -f basic_sim/environment.yml --prune
```

## Run

```powershell
python basic_sim/main.py
```

The simulation advances at the model's fixed timestep, paced against wall-clock
time. Press **Space** to pause/resume, **Backspace** to reset, and close the
viewer window to quit. Use the viewer's mouse controls to rotate, pan, and zoom.
