# nobot

A Java library for in-process MuJoCo robot simulation with a WPILib-facing
integration for FRC projects.

## Organization

* `nobotlib/` houses the core functionality of the library.
* `example/` provides an example FRC robot project that uses nobotlib.
* `nobotviewer/` is an application that renders a mujoco model.

### nobotlib
nobotlib contains three artifacts:
* `:sim` provides the actual mujoco simulation.
* `:frc` provides an FRC facing framework.
* `:core` contains shared functionality and data structures.

This setup allows `:sim` to be used in non-FRC projects, and `:frc` to run on
a real robot without depending on the mujoco toolchain.

### example
The example project is a modified version of 
[FRC#4593's 2026 robot](https://github.com/RapidAcceleration-4593/2026RapidAcceleration).
It has been modified to use nobot and is the easiest way to test when developing nobotlib.

### nobotviewer
nobotviewer provides a complete visualization of the robot, with camera controls.
It uses MuJoCo's renderer in a GLFW/OpenGL window. 

For the standalone viewer controls, see
[`nobotviewer/README.md`](nobotviewer/README.md).

## Docs
* [roadmap.md](/docs/roadmap.md) is the project roadmap.
* [architecture.md](/docs/architecture.md) has more detailed description of the project architecture.

## Dependencies
* [onshape-to-robot](https://github.com/Rhoban/onshape-to-robot/) converts Onshape
  assemblies into mujoco files.
* [mujoco](https://github.com/google-deepmind/mujoco) provides physics simulations
  optimized for robotics.
