package auwc.scheduler;

public record Classroom(String roomId, String building, int capacity, boolean lab) {

    public Classroom {
        if (roomId == null || roomId.isBlank()) {
            throw new IllegalArgumentException("Room ID cannot be null or blank.");
        }
        if (building == null || building.isBlank()) {
            throw new IllegalArgumentException("Building cannot be null or blank.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be greater than zero.");
        }
        roomId = roomId.trim();
        building = building.trim();
    }

    @Override
    public String toString() {
        return "%s (%s, Cap: %d, %s)".formatted(
                roomId, building, capacity, lab ? "Lab" : "Lecture");
    }

    public boolean sameRoomAs(Classroom other) {
        return other != null && roomId.equalsIgnoreCase(other.roomId);
    }
}