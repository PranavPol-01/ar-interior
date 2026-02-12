package com.example.arinterior;

import android.util.Log;
import android.view.MotionEvent;

import com.google.ar.core.Frame;
import com.google.ar.core.HitResult;
import com.google.ar.core.Plane;
import com.google.ar.core.Pose;
import com.google.ar.core.Session;
import com.google.ar.core.TrackingState;

import java.util.List;

import io.github.sceneview.ar.ARSceneView;

/**
 * Handles touch gestures on the AR SceneView for model placement.
 */
public class GestureController {

    private static final String TAG = "GestureController";

    private ARSceneView sceneView;
    private Frame latestFrame;

    public interface PlaceListener {
        void onPlaceModel(HitResult hitResult);
    }

    private PlaceListener listener;

    public GestureController(ARSceneView sceneView, PlaceListener listener) {
        this.sceneView = sceneView;
        this.listener = listener;
    }

    /**
     * Call this from the onSessionUpdated callback to store the latest frame.
     */
    public void setLatestFrame(Frame frame) {
        this.latestFrame = frame;
    }

    /**
     * Perform a hit test against the latest frame at the given touch coordinates.
     * 
     * @return The best HitResult on a tracked plane, or null.
     */
    public HitResult hitTestOnPlane(MotionEvent event) {
        Frame frame = this.latestFrame;
        if (frame == null) {
            Log.d(TAG, "No frame available for hit test");
            return null;
        }

        try {
            List<HitResult> hitResults = frame.hitTest(event);
            if (hitResults != null) {
                for (HitResult hit : hitResults) {
                    if (hit.getTrackable() instanceof Plane) {
                        Plane plane = (Plane) hit.getTrackable();
                        if (plane.getTrackingState() == TrackingState.TRACKING) {
                            return hit;
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Hit test failed", e);
        }
        return null;
    }
}
