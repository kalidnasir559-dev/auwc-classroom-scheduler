package auwc.scheduler;

import auwc.scheduler.ClassroomScheduler.TimeBlock;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        var classrooms = new ArrayList<>(defaultClassrooms());
        var sections = new ArrayList<>(defaultSections());
        var timeBlocks = defaultTimeBlocks();

        try (var scanner = new Scanner(System.in)) {
            boolean running = true;

            while (running) {
                printMenu(classrooms.size(), sections.size());
                System.out.print("Filannoo keessan galchaa (0-4): ");
                var choice = scanner.nextLine().trim();

                switch (choice) {
                    case "1" -> {
                        var room = readClassroom(scanner);
                        if (room != null) {
                            classrooms.add(room);
                            System.out.println("Kutaa haaraan daballameera: " + room);
                        }
                    }
                    case "2" -> {
                        var section = readCourseSection(scanner);
                        if (section != null) {
                            sections.add(section);
                            System.out.println("Sekshiiniin haaraan daballameera: " + section);
                        }
                    }
                    case "3" -> printSchedule(
                            defaultClassrooms(),
                            timeBlocks,
                            defaultSections()
                    );
                    case "4" -> printSchedule(classrooms, timeBlocks, sections);
                    case "0" -> {
                        System.out.println("Nagaatti! Pirojektii AUWC irratti deebina.");
                        running = false;
                    }
                    default -> System.out.println("Filannoo sirrii hin taane! Maaloo 0 hanga 4 gidduutti galchaa.");
                }
            }
        }
    }

    private static void printMenu(int roomCount, int sectionCount) {
        System.out.println("\n====================================================");
        System.out.println(" AUWC AUTOMATIC CLASSROOM ALLOCATION & SCHEDULER");
        System.out.println(" Kutaalee qophaa'an: " + roomCount + " | Sekshiiniiwwan qophaa'an: " + sectionCount);
        System.out.println("====================================================");
        System.out.println("1. Kutaa (Classroom) haaraa dabaluu");
        System.out.println("2. Koorsii / Sekshinii (CourseSection) haaraa dabaluu");
        System.out.println("3. Schedule bu'uuraa (Default AUWC Data) baasuu");
        System.out.println("4. Odeeffannoo amma jiruun (Default + Kan Daballame) Schedule baasuu");
        System.out.println("0. Bahuu");
    }

    private static Classroom readClassroom(Scanner scanner) {
        try {
            System.out.print("Room ID (fkn R-105 ykn LAB-03): ");
            var roomId = scanner.nextLine().trim();

            System.out.print("Building (fkn Main Block ykn ICT Block): ");
            var building = scanner.nextLine().trim();

            System.out.print("Capacity (lakkoofsa barattootaa, fkn 50): ");
            int capacity = Integer.parseInt(scanner.nextLine().trim());

            System.out.print("Kutaa Labii ti? (y/n): ");
            var labInput = scanner.nextLine().trim().toLowerCase();
            boolean isLab = labInput.equals("y") || labInput.equals("yes") || labInput.equals("eeyyee");

            return new Classroom(roomId, building, capacity, isLab);
        } catch (IllegalArgumentException ex) {
            System.out.println("Dogoggora galtee: " + ex.getMessage());
            return null;
        }
    }

    private static CourseSection readCourseSection(Scanner scanner) {
        try {
            System.out.print("Course Code (fkn ITEC-320): ");
            var code = scanner.nextLine().trim();

            System.out.print("Course Title (fkn Distributed Systems): ");
            var title = scanner.nextLine().trim();

            System.out.print("Section (fkn A): ");
            var section = scanner.nextLine().trim();

            System.out.print("Instructor (maqaa barsiisaa): ");
            var instructor = scanner.nextLine().trim();

            System.out.print("Student count (fkn 40): ");
            int students = Integer.parseInt(scanner.nextLine().trim());

            System.out.print("Lab barbaadaa? (y/n): ");
            var labInput = scanner.nextLine().trim().toLowerCase();
            boolean requiresLab = labInput.equals("y") || labInput.equals("yes") || labInput.equals("eeyyee");

            System.out.print("Sessions per week (torbanitti yeroo meeqa, fkn 2): ");
            int sessions = Integer.parseInt(scanner.nextLine().trim());

            return new CourseSection(code, title, section, instructor, students, requiresLab, sessions);
        } catch (IllegalArgumentException ex) {
            System.out.println("Dogoggora galtee: " + ex.getMessage());
            return null;
        }
    }

    private static void printSchedule(
            List<Classroom> classrooms,
            List<TimeBlock> timeBlocks,
            List<CourseSection> sections
    ) {
        try {
            var scheduler = new ClassroomScheduler(classrooms, timeBlocks);
            var result = scheduler.generateSchedule(sections);

            System.out.println("\n=== AUWC AUTOMATIC CLASSROOM ALLOCATION & SCHEDULE ===");
            for (var slot : result.scheduledSlots()) {
                System.out.println(slot);
            }

            if (!result.unscheduledWarnings().isEmpty()) {
                System.out.println("\n=== SCHEDULING WARNINGS ===");
                for (var warning : result.unscheduledWarnings()) {
                    System.out.println(warning);
                }
            }
        } catch (IllegalArgumentException ex) {
            System.out.println("Schedule uumuu hin dandeenye: " + ex.getMessage());
        }
    }

    private static List<Classroom> defaultClassrooms() {
        return List.of(
                new Classroom("R-101", "Main Block", 45, false),
                new Classroom("R-102", "Main Block", 60, false),
                new Classroom("R-205", "ICT Block", 80, false),
                new Classroom("LAB-01", "ICT Block", 40, true),
                new Classroom("LAB-02", "ICT Block", 50, true)
        );
    }

    private static List<TimeBlock> defaultTimeBlocks() {
        var workDays = List.of(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY
        );

        var slotTimes = List.of(
                new LocalTime[]{LocalTime.of(8, 30), LocalTime.of(10, 30)},
                new LocalTime[]{LocalTime.of(10, 45), LocalTime.of(12, 45)},
                new LocalTime[]{LocalTime.of(14, 0), LocalTime.of(16, 0)}
        );

        return workDays.stream()
                .flatMap(day -> slotTimes.stream().map(times -> new TimeBlock(day, times[0], times[1])))
                .toList();
    }

    private static List<CourseSection> defaultSections() {
        return List.of(
                new CourseSection("ITEC-301", "Object Oriented Programming", "A", "Dr. Tadesse", 42, false, 2),
                new CourseSection("ITEC-301", "Object Oriented Programming", "B", "Dr. Tadesse", 48, false, 2),
                new CourseSection("ITEC-305", "Database Systems Lab", "A", "Mekdes", 38, true, 1),
                new CourseSection("ITEC-310", "Computer Networks", "A", "Abebe", 65, false, 2),
                new CourseSection("ITEC-315", "Web Technologies", "A", "Hanna", 35, true, 1)
        );
    }
} 