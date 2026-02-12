package com.example.arinterior;

import java.util.ArrayList;
import java.util.List;

/**
 * Provides AI-based furniture arrangement suggestions based on detected room
 * size.
 */
public class RoomSuggestionEngine {

    public static class FurnitureSuggestion {
        public String modelFile;
        public String displayName;
        public float offsetX; // offset from room center in meters
        public float offsetZ;

        public FurnitureSuggestion(String modelFile, String displayName, float offsetX, float offsetZ) {
            this.modelFile = modelFile;
            this.displayName = displayName;
            this.offsetX = offsetX;
            this.offsetZ = offsetZ;
        }
    }

    public static class RoomSuggestion {
        public String roomType;
        public String description;
        public List<FurnitureSuggestion> items;

        public RoomSuggestion(String roomType, String description) {
            this.roomType = roomType;
            this.description = description;
            this.items = new ArrayList<>();
        }
    }

    /**
     * Analyze room dimensions and suggest furniture arrangements.
     * 
     * @param roomWidthM  room width in meters
     * @param roomLengthM room length in meters
     * @return A RoomSuggestion with recommended furniture layout
     */
    public static RoomSuggestion suggestLayout(float roomWidthM, float roomLengthM) {
        float area = roomWidthM * roomLengthM;

        if (area < 0.5f) {
            // Room too small or not properly detected
            RoomSuggestion s = new RoomSuggestion("Unknown",
                    "Room not fully detected. Move camera around to scan more area.");
            return s;
        }

        if (area < 6.0f) {
            // Small room (< 6 sq m) - compact setup
            RoomSuggestion s = new RoomSuggestion("Small Room",
                    "Compact layout: 1 Chair + 1 Side Table");
            s.items.add(new FurnitureSuggestion("Chair.glb", "Chair", 0.0f, 0.0f));
            s.items.add(new FurnitureSuggestion("table.glb", "Side Table", 0.6f, 0.0f));
            return s;
        }

        if (area < 15.0f) {
            // Medium room (6-15 sq m) - living room style
            RoomSuggestion s = new RoomSuggestion("Medium Living Room",
                    "Standard layout: 1 Sofa + 1 Table + 1 Chair");
            s.items.add(new FurnitureSuggestion("sofa.glb", "Sofa", 0.0f, -0.5f));
            s.items.add(new FurnitureSuggestion("table.glb", "Coffee Table", 0.0f, 0.5f));
            s.items.add(new FurnitureSuggestion("Chair.glb", "Chair", 1.0f, 0.5f));
            return s;
        }

        // Large room (> 15 sq m) - full arrangement
        RoomSuggestion s = new RoomSuggestion("Large Living Room",
                "Full layout: 1 Sofa + 1 Table + 2 Chairs");
        s.items.add(new FurnitureSuggestion("sofa.glb", "Sofa", 0.0f, -1.0f));
        s.items.add(new FurnitureSuggestion("table.glb", "Coffee Table", 0.0f, 0.0f));
        s.items.add(new FurnitureSuggestion("Chair.glb", "Chair 1", -1.0f, 0.5f));
        s.items.add(new FurnitureSuggestion("Chair.glb", "Chair 2", 1.0f, 0.5f));
        return s;
    }

    /**
     * Get a formatted description of the suggestion for display in a dialog.
     */
    public static String formatSuggestion(RoomSuggestion suggestion) {
        StringBuilder sb = new StringBuilder();
        sb.append("Room Type: ").append(suggestion.roomType).append("\n\n");
        sb.append(suggestion.description).append("\n\n");

        if (!suggestion.items.isEmpty()) {
            sb.append("Furniture items:\n");
            for (FurnitureSuggestion item : suggestion.items) {
                sb.append("  • ").append(item.displayName).append("\n");
            }
        }
        return sb.toString();
    }
}
