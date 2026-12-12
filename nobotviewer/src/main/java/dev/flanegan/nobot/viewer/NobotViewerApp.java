package dev.flanegan.nobot.viewer;

import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MAJOR;
import static org.lwjgl.glfw.GLFW.GLFW_CONTEXT_VERSION_MINOR;
import static org.lwjgl.glfw.GLFW.GLFW_FALSE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_A;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_D;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_J;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_K;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_S;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE;
import static org.lwjgl.glfw.GLFW.GLFW_KEY_W;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
import static org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT;
import static org.lwjgl.glfw.GLFW.GLFW_PRESS;
import static org.lwjgl.glfw.GLFW.GLFW_RESIZABLE;
import static org.lwjgl.glfw.GLFW.GLFW_TRUE;
import static org.lwjgl.glfw.GLFW.GLFW_VISIBLE;
import static org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT;
import static org.lwjgl.opengl.GL11.glClear;
import static org.lwjgl.opengl.GL11.glClearColor;

import dev.flanegan.nobot.core.MotorConfig;
import dev.flanegan.nobot.sim.MujocoSimulation;
import java.io.IOException;
import java.nio.IntBuffer;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bytedeco.javacpp.Pointer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWKeyCallback;
import org.lwjgl.glfw.GLFWScrollCallback;
import org.lwjgl.opengl.GL;
import org.mujoco.MuJoCoLib;
import org.mujoco.MuJoCoLib.mjrContext;
import org.mujoco.MuJoCoLib.mjrRect;
import org.mujoco.MuJoCoLib.mjvCamera;
import org.mujoco.MuJoCoLib.mjvOption;
import org.mujoco.MuJoCoLib.mjvScene;
import org.mujoco.MuJoCoLib.mjData;
import org.mujoco.MuJoCoLib.mjModel;
import org.lwjgl.system.MemoryStack;

public final class NobotViewerApp {
    private static final int WINDOW_WIDTH = 1280;
    private static final int WINDOW_HEIGHT = 800;
    private static final int MAX_SCENE_GEOMS = 20_000;
    private static final double MAX_FRAME_DELTA_SECONDS = 0.1;
    private static final List<MotorConfig> MOTOR_CONFIGS = List.of(
            new MotorConfig("wheel_left", "wheel_left", 12.0, 0.6),
            new MotorConfig("wheel_right", "wheel_right", 12.0, 0.6),
            new MotorConfig("pinion", "pinion", 12.0, 0.6));

    private NobotViewerApp() {}

    public static void main(String[] args) throws IOException {
        Path modelPath = Path.of("..", "scene.xml");
        boolean useProjectMotors = true;
        boolean visible = true;
        int frameLimit = 0;
        for (int index = 0; index < args.length; index++) {
            if ("--model".equals(args[index]) && index + 1 < args.length) {
                modelPath = Path.of(args[++index]);
            } else if ("--no-motors".equals(args[index])) {
                useProjectMotors = false;
            } else if ("--hidden".equals(args[index])) {
                visible = false;
            } else if ("--frames".equals(args[index]) && index + 1 < args.length) {
                frameLimit = Integer.parseInt(args[++index]);
                if (frameLimit < 1) {
                    throw new IllegalArgumentException("--frames must be positive");
                }
            } else {
                throw new IllegalArgumentException(
                        "Usage: nobotviewer [--model <scene.xml>] [--no-motors] "
                                + "[--hidden] [--frames <count>]");
            }
        }
        List<MotorConfig> motors = useProjectMotors ? MOTOR_CONFIGS : List.of();
        try (MujocoSimulation simulation = new MujocoSimulation(modelPath, motors)) {
            runViewer(simulation, visible, frameLimit);
        }
    }

    private static void runViewer(MujocoSimulation simulation, boolean visible, int frameLimit) {
        GLFWErrorCallback errorCallback = GLFWErrorCallback.createPrint(System.err);
        errorCallback.set();
        if (!GLFW.glfwInit()) {
            errorCallback.free();
            throw new IllegalStateException("Unable to initialize GLFW");
        }

        long window = 0L;
        GLFWKeyCallback keyCallback = null;
        ScrollCallbackHolder scrollCallback = new ScrollCallbackHolder();
        try {
            GLFW.glfwDefaultWindowHints();
            GLFW.glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 2);
            GLFW.glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 1);
            GLFW.glfwWindowHint(GLFW_VISIBLE, visible ? GLFW_TRUE : GLFW_FALSE);
            GLFW.glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);

            window = GLFW.glfwCreateWindow(
                    WINDOW_WIDTH, WINDOW_HEIGHT, "nobot MuJoCo Viewer", 0L, 0L);
            if (window == 0L) {
                throw new IllegalStateException("Unable to create the viewer window");
            }

            GLFW.glfwMakeContextCurrent(window);
            GLFW.glfwSwapInterval(1);
            GL.createCapabilities();

            AtomicBoolean paused = new AtomicBoolean(false);
            keyCallback = GLFWKeyCallback.create((handle, key, scancode, action, mods) -> {
                if (action == GLFW_PRESS) {
                    if (key == GLFW_KEY_ESCAPE) {
                        GLFW.glfwSetWindowShouldClose(handle, true);
                    } else if (key == GLFW_KEY_SPACE) {
                        paused.set(!paused.get());
                    } else if (key == GLFW_KEY_BACKSPACE) {
                        simulation.reset();
                    }
                }
            });
            GLFW.glfwSetKeyCallback(window, keyCallback);

            renderInWindow(window, simulation, paused, frameLimit, scrollCallback);
        } finally {
            if (scrollCallback.value != null) {
                scrollCallback.value.free();
            }
            if (keyCallback != null) {
                keyCallback.free();
            }
            if (window != 0L) {
                GLFW.glfwDestroyWindow(window);
            }
            GLFW.glfwTerminate();
            errorCallback.free();
        }
    }

    private static void renderInWindow(
            long window,
            MujocoSimulation simulation,
            AtomicBoolean paused,
            int frameLimit,
            ScrollCallbackHolder scrollCallbackHolder) {
        mjvCamera camera = new mjvCamera();
        mjvOption option = new mjvOption();
        mjvScene scene = new mjvScene();
        mjrContext context = new mjrContext();
        boolean sceneCreated = false;
        boolean contextCreateAttempted = false;
        try {
            MuJoCoLib.mjv_defaultOption(option);
            MuJoCoLib.mjv_defaultScene(scene);
            MuJoCoLib.mjr_defaultContext(context);

            simulation.withNativeState((model, data) -> {
                MuJoCoLib.mjv_defaultFreeCamera(model, camera);
                MuJoCoLib.mjv_makeScene(model, scene, MAX_SCENE_GEOMS);
            });
            sceneCreated = true;
            contextCreateAttempted = true;
            simulation.withNativeState((model, data) -> {
                MuJoCoLib.mjr_makeContext(model, context, MuJoCoLib.mjFONTSCALE_150);
                MuJoCoLib.mjr_setBuffer(MuJoCoLib.mjFB_WINDOW, context);
            });

            GLFWScrollCallback scrollCallback = GLFWScrollCallback.create((handle, xOffset, yOffset) ->
                    simulation.withNativeState((model, data) ->
                            MuJoCoLib.mjv_moveCamera(
                                    model,
                                    MuJoCoLib.mjMOUSE_ZOOM,
                                    0.0,
                                    -yOffset * 0.05,
                                    camera)));
            scrollCallbackHolder.value = scrollCallback;
            GLFW.glfwSetScrollCallback(window, scrollCallback);

            renderLoop(window, simulation, paused, camera, option, scene, context, frameLimit);
        } finally {
            try {
                if (contextCreateAttempted) {
                    simulation.withNativeState((model, data) -> {
                        MuJoCoLib.mjr_freeContext(context);
                    });
                }
                if (sceneCreated) {
                    simulation.withNativeState((model, data) -> MuJoCoLib.mjv_freeScene(scene));
                }
            } finally {
                closePointer(context);
                closePointer(scene);
                closePointer(option);
                closePointer(camera);
            }
        }
    }

    private static void renderLoop(
            long window,
            MujocoSimulation simulation,
            AtomicBoolean paused,
            mjvCamera camera,
            mjvOption option,
            mjvScene scene,
            mjrContext context,
            int frameLimit) {
        long previousNanos = System.nanoTime();
        double previousMouseX = 0.0;
        double previousMouseY = 0.0;
        double lastTitleUpdate = 0.0;
        int framesRendered = 0;

        while (!GLFW.glfwWindowShouldClose(window)) {
            GLFW.glfwPollEvents();
            double now = System.nanoTime() / 1_000_000_000.0;
            double elapsed = Math.min(
                    (System.nanoTime() - previousNanos) / 1_000_000_000.0,
                    MAX_FRAME_DELTA_SECONDS);
            previousNanos = System.nanoTime();

            updateMotorCommands(window, simulation);
            if (!paused.get()) {
                simulation.advance(elapsed);
            }
            double[] cursor = getCursorPosition(window);
            updateMouseCamera(
                    window,
                    simulation,
                    camera,
                    previousMouseX,
                    previousMouseY,
                    cursor[0],
                    cursor[1]);
            previousMouseX = cursor[0];
            previousMouseY = cursor[1];
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer width = stack.mallocInt(1);
                IntBuffer height = stack.mallocInt(1);
                GLFW.glfwGetFramebufferSize(window, width, height);
                if (width.get(0) > 0 && height.get(0) > 0) {
                    int viewportWidth = width.get(0);
                    int viewportHeight = height.get(0);
                    glClearColor(0.12f, 0.14f, 0.17f, 1.0f);
                    glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
                    simulation.withNativeState((model, data) -> renderFrame(
                            model,
                            data,
                            option,
                            camera,
                            scene,
                            context,
                            viewportWidth,
                            viewportHeight));
                    GLFW.glfwSwapBuffers(window);
                    framesRendered++;
                }
            }

            if (now - lastTitleUpdate >= 0.2) {
                GLFW.glfwSetWindowTitle(
                        window,
                        "nobot MuJoCo Viewer | "
                                + (paused.get() ? "Paused" : "Running")
                                + " | t="
                                + String.format("%.2f s", simulation.getTime())
                                + " | WASD drive, J/K pinion, Space pause, Backspace reset");
                lastTitleUpdate = now;
            }
            if (frameLimit > 0 && framesRendered >= frameLimit) {
                GLFW.glfwSetWindowShouldClose(window, true);
            }
        }
    }

    private static void renderFrame(
            mjModel model,
            mjData data,
            mjvOption option,
            mjvCamera camera,
            mjvScene scene,
            mjrContext context,
            int width,
            int height) {
        MuJoCoLib.mjv_updateScene(
                model, data, option, null, camera, MuJoCoLib.mjCAT_ALL, scene);
        @SuppressWarnings("resource")
        mjrRect viewport = new mjrRect()
                .left(0)
                .bottom(0)
                .width(width)
                .height(height);
        MuJoCoLib.mjr_render(viewport, scene, context);
        closePointer(viewport);
    }

    private static void updateMotorCommands(long window, MujocoSimulation simulation) {
        double drive = 0.0;
        double turn = 0.0;
        double pinion = 0.0;
        if (isPressed(window, GLFW_KEY_W)) {
            drive += 6.0;
        }
        if (isPressed(window, GLFW_KEY_S)) {
            drive -= 6.0;
        }
        if (isPressed(window, GLFW_KEY_A)) {
            turn -= 6.0;
        }
        if (isPressed(window, GLFW_KEY_D)) {
            turn += 6.0;
        }
        if (isPressed(window, GLFW_KEY_J)) {
            pinion += 12.0;
        }
        if (isPressed(window, GLFW_KEY_K)) {
            pinion -= 12.0;
        }
        setMotorVoltage(simulation, "wheel_left", -drive - turn);
        setMotorVoltage(simulation, "wheel_right", drive - turn);
        setMotorVoltage(simulation, "pinion", pinion);
    }

    private static void setMotorVoltage(MujocoSimulation simulation, String name, double voltage) {
        if (simulation.getMotorNames().contains(name)) {
            simulation.getMotor(name).setVoltage(voltage);
        }
    }

    private static boolean isPressed(long window, int key) {
        return GLFW.glfwGetKey(window, key) == GLFW_PRESS;
    }

    private static void updateMouseCamera(
            long window,
            MujocoSimulation simulation,
            mjvCamera camera,
            double previousX,
            double previousY,
            double x,
            double y) {
        double dx = x - previousX;
        double dy = y - previousY;
        if (GLFW.glfwGetMouseButton(window, GLFW_MOUSE_BUTTON_LEFT) == GLFW_PRESS
                || GLFW.glfwGetMouseButton(window, GLFW_MOUSE_BUTTON_MIDDLE) == GLFW_PRESS) {
            int horizontalAction = GLFW.glfwGetMouseButton(window, GLFW_MOUSE_BUTTON_LEFT) == GLFW_PRESS
                    ? MuJoCoLib.mjMOUSE_ROTATE_H
                    : MuJoCoLib.mjMOUSE_MOVE_H;
            int verticalAction = GLFW.glfwGetMouseButton(window, GLFW_MOUSE_BUTTON_LEFT) == GLFW_PRESS
                    ? MuJoCoLib.mjMOUSE_ROTATE_V
                    : MuJoCoLib.mjMOUSE_MOVE_V;
            double scale = 1.0 / Math.max(1, getWindowSizeHeight(window));
            simulation.withNativeState((model, data) -> {
                MuJoCoLib.mjv_moveCamera(model, horizontalAction, dx * scale, 0.0, camera);
                MuJoCoLib.mjv_moveCamera(model, verticalAction, 0.0, dy * scale, camera);
            });
        } else if (GLFW.glfwGetMouseButton(window, GLFW_MOUSE_BUTTON_RIGHT) == GLFW_PRESS) {
            double scale = 1.0 / Math.max(1, getWindowSizeHeight(window));
            simulation.withNativeState((model, data) ->
                    MuJoCoLib.mjv_moveCamera(
                            model, MuJoCoLib.mjMOUSE_ZOOM, 0.0, dy * scale, camera));
        }
    }

    private static int getWindowSizeHeight(long window) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer width = stack.mallocInt(1);
            IntBuffer height = stack.mallocInt(1);
            GLFW.glfwGetWindowSize(window, width, height);
            return height.get(0);
        }
    }

    private static double[] getCursorPosition(long window) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var x = stack.mallocDouble(1);
            var y = stack.mallocDouble(1);
            GLFW.glfwGetCursorPos(window, x, y);
            return new double[] {x.get(0), y.get(0)};
        }
    }

    private static void closePointer(Pointer pointer) {
        if (pointer != null && !pointer.isNull()) {
            pointer.close();
        }
    }

    private static final class ScrollCallbackHolder {
        private GLFWScrollCallback value;
    }
}
