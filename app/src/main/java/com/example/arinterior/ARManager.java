package com.example.arinterior;

import com.google.ar.core.Config;
import io.github.sceneview.ar.ARSceneView;

/**
 * Configures the AR session with the needed settings.
 */
public class ARManager {

    private ARSceneView sceneView;

    public ARManager(ARSceneView sceneView) {
        this.sceneView = sceneView;
        configureSession();
    }

    private void configureSession() {
        sceneView.configureSession((session, config) -> {
            config.setPlaneFindingMode(Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL);
            config.setLightEstimationMode(Config.LightEstimationMode.ENVIRONMENTAL_HDR);
            config.setInstantPlacementMode(Config.InstantPlacementMode.LOCAL_Y_UP);
            return null;
        });
    }
}
