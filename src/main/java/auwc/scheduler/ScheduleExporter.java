package auwc.scheduler;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public final class ScheduleExporter {

    private ScheduleExporter() {
    }

    public static Path exportToCsv(List<ScheduleSlot> slots, Path targetFile) throws IOException {
        Objects.requireNonNull(slots, "Slots list cannot be null.");
        Objects.requireNonNull(targetFile, "Target file path cannot be null.");

        Path parent = targetFile.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        try (BufferedWriter writer = Files.newBufferedWriter(targetFile, StandardCharsets.UTF_8)) {
            writer.write("Day,Start Time,End Time,Classroom,Building,Course Code,Course Title,Section,Instructor,Students,Room Type");
            writer.newLine();

            for (ScheduleSlot slot : slots) {
                CourseSection sec = slot.courseSection();
                Classroom room = slot.classroom();

                String line = String.join(",",
                        escapeCsv(slot.day().toString()),
                        escapeCsv(slot.startTime().toString()),
                        escapeCsv(slot.endTime().toString()),
                        escapeCsv(room.roomId()),
                        escapeCsv(room.building()),
                        escapeCsv(sec.courseCode()),
                        escapeCsv(sec.courseTitle()),
                        escapeCsv(sec.section()),
                        escapeCsv(sec.instructor()),
                        escapeCsv(String.valueOf(sec.studentCount())),
                        escapeCsv(room.lab() ? "Lab" : "Lecture")
                );
                writer.write(line);
                writer.newLine();
            }
        }

        return targetFile;
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        String escaped = value.replace("\"", "\"\"");
        return needsQuotes ? "\"" + escaped + "\"" : escaped;
    }
}