package dev.flanegan.nobot;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.junit.jupiter.api.Test;
import org.mujoco.MuJoCoModelManager;

class SceneLoadTest {

    @Test
    void loadsSceneAndExposesJointNames() throws Exception {
        File scene = new File("..", "scene.xml");
        assertTrue(scene.exists(), "scene.xml not found at " + scene.getAbsolutePath());
        MuJoCoModelManager manager = new MuJoCoModelManager(scene);
        try {
            assertNotNull(manager.getJointNames());
            assertTrue(manager.getJointNames().contains("pinion"));
            assertTrue(manager.getJointNames().contains("rack"));
        } finally {
            manager.close();
        }
    }
}
