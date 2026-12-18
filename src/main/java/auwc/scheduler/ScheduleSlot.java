package auwc.scheduler;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Objects;

public record ScheduleSlot(
        DayOfWeek day,
        LocalTime startTime,
        LocalTime endTime,
        Classroom classroom,
        CourseSection courseSection
) {

    public ScheduleSlot {
        Objects.requireNonNull(day, "Day cannot be null.");
        Objects.requireNonNull(startTime, "Start time cannot be null.");
        Objects.requireNonNull(endTime, "End time cannot be null.");
        Objects.requireNonNull(classroom, "Classroom cannot be null.");
        Objects.requireNonNull(courseSection, "CourseSection cannot be null.");
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("End time must be after start time.");
        }
    }

    public boolean overlapsInTime(DayOfWeek otherDay, LocalTime otherStart, LocalTime otherEnd) {
        if (otherDay == null || otherStart == null || otherEnd == null || this.day != otherDay) {
            return false;
        }
        return this.startTime.isBefore(otherEnd) && otherStart.isBefore(this.endTime);
    }

    @Override
    public String toString() {
        return "%-9s | %s - %s | %-28s | %s".formatted(
                day, startTime, endTime, classroom, courseSection);
    }
}