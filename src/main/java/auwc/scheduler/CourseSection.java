package auwc.scheduler;

public record CourseSection(
        String courseCode,
        String courseTitle,
        String section,
        String instructor,
        int studentCount,
        boolean requiresLab,
        int sessionsPerWeek
) {

    public CourseSection {
        if (courseCode == null || courseCode.isBlank()) {
            throw new IllegalArgumentException("Course code cannot be null or blank.");
        }
        if (courseTitle == null || courseTitle.isBlank()) {
            throw new IllegalArgumentException("Course title cannot be null or blank.");
        }
        if (section == null || section.isBlank()) {
            throw new IllegalArgumentException("Section cannot be null or blank.");
        }
        if (instructor == null || instructor.isBlank()) {
            throw new IllegalArgumentException("Instructor cannot be null or blank.");
        }
        if (studentCount <= 0) {
            throw new IllegalArgumentException("Student count must be greater than zero.");
        }
        if (sessionsPerWeek <= 0) {
            throw new IllegalArgumentException("Sessions per week must be greater than zero.");
        }

        courseCode = courseCode.trim();
        courseTitle = courseTitle.trim();
        section = section.trim();
        instructor = instructor.trim();
    }

    public boolean sameSectionAs(CourseSection other) {
        return other != null
                && courseCode.equalsIgnoreCase(other.courseCode)
                && section.equalsIgnoreCase(other.section);
    }

    @Override
    public String toString() {
        return "%s - %s [Sec %s] (%d students, %s)".formatted(
                courseCode, courseTitle, section, studentCount,
                requiresLab ? "Lab Required" : "Lecture");
    }
}