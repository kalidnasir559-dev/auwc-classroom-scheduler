package auwc.scheduler;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public class ClassroomScheduler {

    public record TimeBlock(DayOfWeek day, LocalTime startTime, LocalTime endTime) {
        public TimeBlock {
            Objects.requireNonNull(day, "Day cannot be null.");
            Objects.requireNonNull(startTime, "Start time cannot be null.");
            Objects.requireNonNull(endTime, "End time cannot be null.");
            if (!endTime.isAfter(startTime)) {
                throw new IllegalArgumentException("End time must be after start time.");
            }
        }
    }

    public record ScheduleResult(List<ScheduleSlot> scheduledSlots, List<String> unscheduledWarnings) {
        public ScheduleResult {
            scheduledSlots = List.copyOf(scheduledSlots);
            unscheduledWarnings = List.copyOf(unscheduledWarnings);
        }
    }

    private final List<Classroom> classrooms;
    private final List<TimeBlock> timeBlocks;

    public ClassroomScheduler(List<Classroom> classrooms, List<TimeBlock> timeBlocks) {
        Objects.requireNonNull(classrooms, "Classrooms list cannot be null.");
        Objects.requireNonNull(timeBlocks, "Time blocks list cannot be null.");
        if (classrooms.isEmpty()) {
            throw new IllegalArgumentException("At least one classroom is required.");
        }
        if (timeBlocks.isEmpty()) {
            throw new IllegalArgumentException("At least one time block is required.");
        }

        this.classrooms = classrooms.stream()
                .sorted(Comparator.comparingInt(Classroom::capacity))
                .toList();
        this.timeBlocks = List.copyOf(timeBlocks);
    }

    public ScheduleResult generateSchedule(List<CourseSection> sections) {
        Objects.requireNonNull(sections, "Sections list cannot be null.");

        var scheduled = new ArrayList<ScheduleSlot>();
        var warnings = new ArrayList<String>();

        var orderedSections = sections.stream()
                .sorted(Comparator.comparingInt(CourseSection::studentCount).reversed())
                .toList();

        for (var section : orderedSections) {
            int neededSessions = section.sessionsPerWeek();
            int assignedSessions = 0;

            for (var block : timeBlocks) {
                if (assignedSessions >= neededSessions) {
                    break;
                }
                if (hasSectionOnDay(scheduled, section, block.day())) {
                    continue;
                }
                if (hasInstructorConflict(scheduled, section.instructor(), block)) {
                    continue;
                }

                var chosenRoom = findAvailableClassroom(scheduled, section, block);
                if (chosenRoom != null) {
                    scheduled.add(new ScheduleSlot(
                            block.day(),
                            block.startTime(),
                            block.endTime(),
                            chosenRoom,
                            section
                    ));
                    assignedSessions++;
                }
            }

            if (assignedSessions < neededSessions) {
                warnings.add("WARNING: %s (Sec %s) needed %d session(s), but only %d could be scheduled."
                        .formatted(section.courseCode(), section.section(), neededSessions, assignedSessions));
            }
        }

        scheduled.sort(Comparator
                .comparing(ScheduleSlot::day)
                .thenComparing(ScheduleSlot::startTime)
                .thenComparing(slot -> slot.classroom().roomId()));

        return new ScheduleResult(scheduled, warnings);
    }

    private boolean hasSectionOnDay(List<ScheduleSlot> scheduled, CourseSection section, DayOfWeek day) {
        return scheduled.stream()
                .anyMatch(slot -> slot.day() == day && slot.courseSection().sameSectionAs(section));
    }

    private boolean hasInstructorConflict(List<ScheduleSlot> scheduled, String instructor, TimeBlock block) {
        return scheduled.stream()
                .filter(slot -> slot.courseSection().instructor().equalsIgnoreCase(instructor))
                .anyMatch(slot -> slot.overlapsInTime(block.day(), block.startTime(), block.endTime()));
    }

    private Classroom findAvailableClassroom(List<ScheduleSlot> scheduled, CourseSection section, TimeBlock block) {
        for (var room : classrooms) {
            if (section.requiresLab() && !room.lab()) {
                continue;
            }
            if (room.capacity() < section.studentCount()) {
                continue;
            }
            boolean roomBusy = scheduled.stream()
                    .filter(slot -> slot.classroom().sameRoomAs(room))
                    .anyMatch(slot -> slot.overlapsInTime(block.day(), block.startTime(), block.endTime()));

            if (!roomBusy) {
                return room;
            }
        }
        return null;
    }
}