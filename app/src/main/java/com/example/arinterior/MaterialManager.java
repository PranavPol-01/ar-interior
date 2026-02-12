package com.example.arinterior;

import android.util.Log;

import com.google.android.filament.MaterialInstance;

import io.github.sceneview.node.ModelNode;

/**
 * Manages material/color changes on placed 3D models.
 */
public class MaterialManager {

    private static final String TAG = "MaterialManager";

    // Preset colors as RGBA float arrays
    public static final float[] COLOR_WOOD = { 0.545f, 0.271f, 0.075f, 1.0f };
    public static final float[] COLOR_WHITE = { 0.96f, 0.96f, 0.96f, 1.0f };
    public static final float[] COLOR_GRAY = { 0.50f, 0.50f, 0.50f, 1.0f };
    public static final float[] COLOR_BLUE = { 0.20f, 0.40f, 0.60f, 1.0f };
    public static final float[] COLOR_RED = { 0.80f, 0.20f, 0.20f, 1.0f };
    public static final float[] COLOR_GREEN = { 0.20f, 0.60f, 0.20f, 1.0f };

    /**
     * Apply a base color tint to all material instances of a ModelNode.
     */
    public static void applyColor(ModelNode modelNode, float[] rgba) {
        try {
            if (modelNode == null || modelNode.getModelInstance() == null)
                return;

            MaterialInstance[] materials = modelNode.getModelInstance().getMaterialInstances();
            if (materials != null) {
                for (MaterialInstance mat : materials) {
                    if (mat == null)
                        continue;
                    // Only use standard PBR metallic-roughness (glTF) parameter.
                    // Setting non-existent parameters ("baseColor", "color") causes a native
                    // Filament crash (SIGABRT).
                    mat.setParameter("baseColorFactor", rgba[0], rgba[1], rgba[2], rgba[3]);
                }
            }
            Log.d(TAG, "Applied color to model");
        } catch (Throwable t) {
            Log.e(TAG, "Failed to apply color", t);
        }
    }

    /**
     * Get color name from color array.
     */
    public static String getColorName(float[] color) {
        if (color == COLOR_WOOD)
            return "Wood";
        if (color == COLOR_WHITE)
            return "White";
        if (color == COLOR_GRAY)
            return "Gray";
        if (color == COLOR_BLUE)
            return "Blue";
        if (color == COLOR_RED)
            return "Red";
        if (color == COLOR_GREEN)
            return "Green";
        return "Custom";
    }
}
