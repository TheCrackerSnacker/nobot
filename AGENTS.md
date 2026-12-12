# Repository guidance

- This repository has three independent Gradle builds and no root build: `nobotlib/` (library), `example/` (FRC robot), and `nobotviewer/` (desktop viewer). Run each build with its own wrapper. The example and viewer include `nobotlib/` as a composite build.
- Use Java 25. The library projects are `:core` (shared Java types; no WPILib or MuJoCo), `:frc` (WPILib adapters; `:sim` is compile-only), and `:sim` (in-process MuJoCo; no WPILib or `:frc`). Keep MuJoCo/native dependencies out of robot runtime and GLFW/OpenGL dependencies in `nobotviewer`.
- Useful checks, from the named directory:
  - `nobotlib/`: `.\gradlew test`; focused test, e.g. `.\gradlew :sim:test --tests "dev.flanegan.nobot.sim.MujocoModelLoaderTest"`.
  - `example/`: `.\gradlew build`.
  - `nobotviewer/`: `.\gradlew run` or `.\gradlew viewerSmoke` (requires desktop OpenGL).
- Java compilation runs `spotlessApply` first in all three builds, so compiling may reformat and modify source files.
- `example/nobot/config.json` is for `onshape-to-robot`; keep `joint_properties.default.actuated` false and regenerate the model because simulation applies torques directly. The loader validates that exported actuators are absent; do not edit MJCF to remove them. Do not hand-edit generated `example/nobot/robot.xml` or add manual relation/solver overrides or post-import mutation. Keep its `scene.xml` and `assets/` together.
- `example/nobot/hardware-map.json` is separate runtime configuration consumed by Java, not by the exporter. The viewer has an independent model copy in `nobotviewer/model/`; update it when changing the example model.
- Caution: on a branch whose name starts with `event`, running a Gradle task whose name contains `deploy` triggers the example's `eventDeploy` hook, which runs `git add -A` and attempts a commit.
