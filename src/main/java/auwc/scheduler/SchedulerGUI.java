package auwc.scheduler;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SchedulerGUI extends JFrame {

    // Lunch break in Ethiopian time is 6:00 - 8:00 -> 12:00 - 14:00 (24-hour clock)
    private static final LocalTime LUNCH_START = LocalTime.of(12, 0);
    private static final LocalTime LUNCH_END = LocalTime.of(14, 0);

    private record TimeSlot(DayOfWeek day, LocalTime start, LocalTime end) {
        String key() {
            return day + "|" + start + "|" + end;
        }

        boolean overlapsLunchBreak() {
            return start.isBefore(LUNCH_END) && end.isAfter(LUNCH_START);
        }
    }

    private static final Color HEADER_DARK = new Color(15, 23, 42);
    private static final Color HEADER_ACCENT = new Color(30, 58, 138);
    private static final Color BG_WINDOW = new Color(226, 232, 240);
    private static final Color BG_TAB_PANEL = new Color(238, 242, 246);
    private static final Color BG_CARD = Color.WHITE;
    private static final Color BG_CARD_HEADER = new Color(241, 245, 249);
    private static final Color BG_ROW_EVEN = Color.WHITE;
    private static final Color BG_ROW_ODD = new Color(248, 250, 252);
    private static final Color BG_SELECTION = new Color(219, 234, 254);

    private static final Color BTN_PRIMARY = new Color(37, 99, 235);
    private static final Color BTN_PRIMARY_HOVER = new Color(29, 78, 216);
    private static final Color BTN_SUCCESS = new Color(13, 148, 136);
    private static final Color BTN_SUCCESS_HOVER = new Color(15, 118, 110);
    private static final Color BTN_NEUTRAL = new Color(71, 85, 105);
    private static final Color BTN_NEUTRAL_HOVER = new Color(51, 65, 85);
    private static final Color BTN_DANGER = new Color(220, 38, 38);
    private static final Color BTN_DANGER_HOVER = new Color(185, 28, 28);

    private static final Color BORDER_LIGHT = new Color(203, 213, 225);
    private static final Color TEXT_DARK = new Color(15, 23, 42);
    private static final Color TEXT_MUTED = new Color(71, 85, 105);
    private static final Color BADGE_SOFT = new Color(224, 242, 254);

    private static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 19);
    private static final Font FONT_SUBTITLE = new Font("SansSerif", Font.PLAIN, 12);
    private static final Font FONT_CARD_TITLE = new Font("SansSerif", Font.BOLD, 13);
    private static final Font FONT_LABEL = new Font("SansSerif", Font.BOLD, 12);
    private static final Font FONT_BODY = new Font("SansSerif", Font.PLAIN, 13);
    private static final Font FONT_BUTTON = new Font("SansSerif", Font.BOLD, 12);

    private final List<Classroom> classrooms = new ArrayList<>();
    private final List<CourseSection> sections = new ArrayList<>();
    private final Map<String, String> sectionDepartments = new HashMap<>();
    private final List<TimeSlot> timeSlots;

    private final DefaultTableModel roomTableModel;
    private final DefaultTableModel sectionTableModel;
    private final DefaultTableModel scheduleTableModel;
    private final JTextArea warningArea;
    private final JLabel statusSummaryLabel;

    private JTable roomTable;
    private JTable sectionTable;
    private JTable scheduleTable;
    private JComboBox<String> academicYearBox;
    private JComboBox<String> semesterBox;
    private JComboBox<String> scheduleModeBox;
    private JComboBox<String> deptFilterBox;
    private JTextField searchFilterField;
    private List<ScheduleSlot> allGeneratedSlots = new ArrayList<>();
    private List<ScheduleSlot> lastGeneratedSlots = new ArrayList<>();

    public SchedulerGUI() {
        super("AUWC Classroom Allocation & Scheduling System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1260, 760);
        setMinimumSize(new Dimension(1060, 660));
        setLocationRelativeTo(null);
        getContentPane().setBackground(BG_WINDOW);
        setLayout(new BorderLayout(0, 0));

        this.timeSlots = defaultTimeSlots();
        this.classrooms.addAll(defaultClassrooms());
        loadDefaultSections();

        this.roomTableModel = createNonEditableModel(
                new Object[]{"Room ID", "Building", "Capacity", "Type"}
        );
        this.sectionTableModel = createNonEditableModel(
                new Object[]{"Department", "Code", "Title", "Section", "Instructor", "Students", "Lab", "Sessions/Wk"}
        );
        this.scheduleTableModel = createNonEditableModel(
                new Object[]{"Academic Year", "Semester", "Day", "Start", "End", "Department", "Classroom", "Building", "Course / Exam", "Section", "Instructor", "Students"}
        );

        this.warningArea = new JTextArea(4, 60);
        this.warningArea.setEditable(false);
        this.warningArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        this.warningArea.setBackground(BG_ROW_ODD);
        this.warningArea.setForeground(TEXT_DARK);
        this.warningArea.setBorder(new EmptyBorder(8, 10, 8, 10));

        this.statusSummaryLabel = new JLabel("Ready");
        this.statusSummaryLabel.setFont(FONT_SUBTITLE);
        this.statusSummaryLabel.setForeground(Color.WHITE);

        add(buildTopHeader(), BorderLayout.NORTH);

        var tabs = new JTabbedPane();
        tabs.setFont(FONT_BUTTON);
        tabs.setBackground(BG_WINDOW);
        tabs.setForeground(TEXT_DARK);
        tabs.setBorder(new EmptyBorder(10, 14, 10, 14));

        tabs.addTab("  Classrooms  ", buildClassroomsPanel());
        tabs.addTab("  Departments & Courses  ", buildSectionsPanel());
        tabs.addTab("  Schedule & Export  ", buildSchedulePanel());

        add(tabs, BorderLayout.CENTER);
        add(buildFooterBar(), BorderLayout.SOUTH);

        refreshRoomTable();
        refreshSectionTable();
        refreshDepartmentFilterOptions();
        generateAndDisplaySchedule();
    }

    private void loadDefaultSections() {
        addSectionWithDept("IT", new CourseSection("ITEC-301", "Object Oriented Programming", "A", "Dr. Tadesse", 42, false, 2));
        addSectionWithDept("IT", new CourseSection("ITEC-301", "Object Oriented Programming", "B", "Dr. Tadesse", 48, false, 2));
        addSectionWithDept("IT", new CourseSection("ITEC-305", "Database Systems Lab", "A", "Mekdes", 38, true, 1));
        addSectionWithDept("IT", new CourseSection("ITEC-310", "Computer Networks", "A", "Abebe", 65, false, 2));
        addSectionWithDept("IT", new CourseSection("ITEC-315", "Web Technologies", "A", "Hanna", 35, true, 1));
    }

    private void addSectionWithDept(String department, CourseSection section) {
        sections.add(section);
        sectionDepartments.put(sectionKey(section), department);
    }

    private static String sectionKey(CourseSection section) {
        return section.courseCode() + "|" + section.section();
    }

    private String getDepartmentFor(CourseSection section) {
        return sectionDepartments.getOrDefault(sectionKey(section), "General");
    }

    private boolean isFinalExamMode() {
        return scheduleModeBox != null && "Final Exam Schedule".equals(scheduleModeBox.getSelectedItem());
    }

    private String getSelectedAcademicYear() {
        if (academicYearBox == null || academicYearBox.getSelectedItem() == null) {
            return "2026/2027";
        }
        String val = academicYearBox.getSelectedItem().toString().trim();
        return val.isEmpty() ? "2026/2027" : val;
    }

    private String getSelectedSemester() {
        if (semesterBox == null || semesterBox.getSelectedItem() == null) {
            return "Semester I";
        }
        String val = semesterBox.getSelectedItem().toString().trim();
        return val.isEmpty() ? "Semester I" : val;
    }

    private void refreshDepartmentFilterOptions() {
        if (deptFilterBox == null) {
            return;
        }
        String previousSelection = (String) deptFilterBox.getSelectedItem();
        Set<String> depts = new LinkedHashSet<>();
        depts.add("All");
        for (CourseSection sec : sections) {
            depts.add(getDepartmentFor(sec));
        }
        deptFilterBox.removeAllItems();
        for (String d : depts) {
            deptFilterBox.addItem(d);
        }
        if (previousSelection != null && depts.contains(previousSelection)) {
            deptFilterBox.setSelectedItem(previousSelection);
        } else {
            deptFilterBox.setSelectedItem("All");
        }
    }

    private JPanel buildTopHeader() {
        var header = new JPanel(new BorderLayout());
        header.setBackground(HEADER_DARK);
        header.setBorder(new CompoundBorder(
                new LineBorder(HEADER_ACCENT, 1, false),
                new EmptyBorder(14, 22, 14, 22)
        ));

        var titleGroup = new JPanel(new GridBagLayout());
        titleGroup.setOpaque(false);

        var gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.WEST;

        var titleLabel = new JLabel("AUWC Classroom Allocation & Scheduling System");
        titleLabel.setFont(FONT_TITLE);
        titleLabel.setForeground(Color.WHITE);
        titleGroup.add(titleLabel, gbc);

        gbc.gridy = 1;
        gbc.insets = new Insets(3, 0, 0, 0);
        var subtitleLabel = new JLabel("Ambo University • Waliso Campus  |  Academic Year, Semester, Mid & Final Exams  |  Lunch Excluded: 6:00–8:00 ET");
        subtitleLabel.setFont(FONT_SUBTITLE);
        subtitleLabel.setForeground(new Color(148, 163, 184));
        titleGroup.add(subtitleLabel, gbc);

        var campusBadge = new JLabel("  Lunch Off: 6:00–8:00 ET  ");
        campusBadge.setFont(FONT_LABEL);
        campusBadge.setForeground(HEADER_DARK);
        campusBadge.setBackground(BADGE_SOFT);
        campusBadge.setOpaque(true);
        campusBadge.setBorder(new CompoundBorder(
                new LineBorder(new Color(125, 211, 252), 1, true),
                new EmptyBorder(5, 10, 5, 10)
        ));

        header.add(titleGroup, BorderLayout.WEST);
        header.add(campusBadge, BorderLayout.EAST);
        return header;
    }

    private JPanel buildFooterBar() {
        var footer = new JPanel(new BorderLayout());
        footer.setBackground(HEADER_ACCENT);
        footer.setBorder(new EmptyBorder(7, 20, 7, 20));
        footer.add(statusSummaryLabel, BorderLayout.WEST);

        var rightInfo = new JLabel("AUWC IT • Lunch Break Protected (6:00–8:00 ET)");
        rightInfo.setFont(FONT_SUBTITLE);
        rightInfo.setForeground(new Color(224, 242, 254));
        footer.add(rightInfo, BorderLayout.EAST);
        return footer;
    }

    private JComboBox<String> createEditableComboBox(String[] options, String tooltip) {
        var box = new JComboBox<>(options);
        box.setEditable(true);
        box.setFont(FONT_BODY);
        box.setBackground(Color.WHITE);
        box.setForeground(TEXT_DARK);
        box.setPreferredSize(new Dimension(130, 32));
        box.setToolTipText(tooltip);
        return box;
    }

    private JPanel buildClassroomsPanel() {
        var root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(BG_TAB_PANEL);
        root.setBorder(new EmptyBorder(6, 6, 6, 6));

        var card = createCardPanel("Add New Classroom");
        var form = new JPanel(new GridBagLayout());
        form.setOpaque(false);

        var roomIdField = createStyledTextField("Placeholder: e.g. R-206");
        var buildingBox = createEditableComboBox(
                new String[]{"NEW Block", "OLD Block"},
                "Placeholder: Select NEW Block or OLD Block (or type another building)"
        );
        var capacitySpinner = new JSpinner(new SpinnerNumberModel(45, 1, 500, 5));
        styleSpinner(capacitySpinner);
        var labCheckBox = new JCheckBox("Lab Room");
        styleCheckBox(labCheckBox);

        var addButton = createActionButton(
                "+ Add Classroom",
                BTN_PRIMARY,
                BTN_PRIMARY_HOVER,
                "Placeholder: Add a new classroom and regenerate schedule"
        );
        var clearButton = createActionButton(
                "Clear",
                BTN_NEUTRAL,
                BTN_NEUTRAL_HOVER,
                "Placeholder: Reset classroom input fields"
        );

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.22; form.add(createFieldLabel("Room ID"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.26; form.add(createFieldLabel("Building (NEW / OLD)"), gbc);
        gbc.gridx = 2; gbc.weightx = 0.15; form.add(createFieldLabel("Capacity"), gbc);
        gbc.gridx = 3; gbc.weightx = 0.15; form.add(createFieldLabel("Room Type"), gbc);
        gbc.gridx = 4; gbc.weightx = 0.22; form.add(createFieldLabel("Actions"), gbc);

        var btnGroup = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btnGroup.setOpaque(false);
        btnGroup.add(addButton);
        btnGroup.add(clearButton);

        gbc.gridx = 0; gbc.gridy = 1; form.add(roomIdField, gbc);
        gbc.gridx = 1; form.add(buildingBox, gbc);
        gbc.gridx = 2; form.add(capacitySpinner, gbc);
        gbc.gridx = 3; form.add(labCheckBox, gbc);
        gbc.gridx = 4; form.add(btnGroup, gbc);

        var tableCard = createCardPanel("Registered Classrooms (Double-click or click 'Edit Selected' to edit any classroom field)");
        roomTable = createStyledTable(roomTableModel);
        roomTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && roomTable.getSelectedRow() >= 0) {
                    editSelectedClassroomRow();
                }
            }
        });
        tableCard.add(createScrollPane(roomTable), BorderLayout.CENTER);

        var editRoomBtn = createActionButton(
                "Edit Selected",
                BTN_PRIMARY,
                BTN_PRIMARY_HOVER,
                "Placeholder: Edit room ID, building, capacity, or type of selected classroom"
        );
        var deleteRoomBtn = createActionButton(
                "Remove Selected",
                BTN_DANGER,
                BTN_DANGER_HOVER,
                "Placeholder: Delete the selected classroom from the list"
        );
        var tableActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        tableActions.setOpaque(false);
        tableActions.add(editRoomBtn);
        tableActions.add(deleteRoomBtn);
        tableCard.add(tableActions, BorderLayout.SOUTH);

        clearButton.addActionListener(e -> {
            roomIdField.setText("");
            buildingBox.setSelectedIndex(0);
            capacitySpinner.setValue(45);
            labCheckBox.setSelected(false);
            roomIdField.requestFocusInWindow();
        });

        addButton.addActionListener(e -> {
            try {
                Object bldgObj = buildingBox.getSelectedItem();
                String building = bldgObj == null ? "" : bldgObj.toString().trim();

                var room = new Classroom(
                        roomIdField.getText().trim(),
                        building,
                        (Integer) capacitySpinner.getValue(),
                        labCheckBox.isSelected()
                );
                classrooms.add(room);
                refreshRoomTable();
                generateAndDisplaySchedule();
                roomIdField.setText("");
                labCheckBox.setSelected(false);
                JOptionPane.showMessageDialog(this, "Classroom added successfully: " + room.roomId() + " (" + room.building() + ")");
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Input Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        editRoomBtn.addActionListener(e -> editSelectedClassroomRow());

        deleteRoomBtn.addActionListener(e -> {
            int row = roomTable.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(this, "Please select a classroom row to remove.", "Selection Required", JOptionPane.WARNING_MESSAGE);
                return;
            }
            classrooms.remove(row);
            refreshRoomTable();
            generateAndDisplaySchedule();
        });

        card.add(form, BorderLayout.CENTER);
        root.add(card, BorderLayout.NORTH);
        root.add(tableCard, BorderLayout.CENTER);
        return root;
    }

    private void editSelectedClassroomRow() {
        int row = roomTable.getSelectedRow();
        if (row < 0 || row >= classrooms.size()) {
            JOptionPane.showMessageDialog(this, "Please select a classroom row to edit.", "Selection Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Classroom currentRoom = classrooms.get(row);
        JDialog dialog = new JDialog(this, "Edit Classroom — " + currentRoom.roomId(), true);
        dialog.setSize(430, 290);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(12, 14, 8, 14));
        form.setBackground(Color.WHITE);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField roomIdField = createStyledTextField("Placeholder: e.g. R-206");
        roomIdField.setText(currentRoom.roomId());

        JComboBox<String> buildingBox = createEditableComboBox(
                new String[]{"NEW Block", "OLD Block"},
                "Placeholder: Select NEW Block or OLD Block (or type another building)"
        );
        buildingBox.setSelectedItem(currentRoom.building());

        JSpinner capacitySpinner = new JSpinner(new SpinnerNumberModel(currentRoom.capacity(), 1, 500, 1));
        styleSpinner(capacitySpinner);

        JCheckBox labBox = new JCheckBox("Lab Room");
        labBox.setSelected(currentRoom.lab());
        styleCheckBox(labBox);

        int r = 0;
        gbc.gridy = r; gbc.gridx = 0; gbc.weightx = 0.35; form.add(createFieldLabel("Room ID"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.65; form.add(roomIdField, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Building"), gbc);
        gbc.gridx = 1; form.add(buildingBox, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Capacity"), gbc);
        gbc.gridx = 1; form.add(capacitySpinner, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Room Type"), gbc);
        gbc.gridx = 1; form.add(labBox, gbc);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        actions.setBackground(BG_CARD_HEADER);

        JButton saveBtn = createActionButton("Save Changes", BTN_SUCCESS, BTN_SUCCESS_HOVER, "Save edited classroom");
        JButton cancelBtn = createActionButton("Cancel", BTN_NEUTRAL, BTN_NEUTRAL_HOVER, "Cancel editing");

        saveBtn.addActionListener(ev -> {
            try {
                String newRoomId = roomIdField.getText().trim();
                Object bldgObj = buildingBox.getSelectedItem();
                String newBuilding = bldgObj == null ? "" : bldgObj.toString().trim();
                int newCapacity = (Integer) capacitySpinner.getValue();
                boolean newLab = labBox.isSelected();

                Classroom updatedRoom = new Classroom(newRoomId, newBuilding, newCapacity, newLab);
                for (int i = 0; i < classrooms.size(); i++) {
                    if (i != row && classrooms.get(i).roomId().equalsIgnoreCase(updatedRoom.roomId())) {
                        JOptionPane.showMessageDialog(dialog, "Another classroom already uses Room ID '" + updatedRoom.roomId() + "'.", "Duplicate Room ID", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                }

                classrooms.set(row, updatedRoom);
                refreshRoomTable();
                generateAndDisplaySchedule();
                dialog.dispose();
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Input Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        cancelBtn.addActionListener(ev -> dialog.dispose());
        actions.add(cancelBtn);
        actions.add(saveBtn);

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(actions, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private JPanel buildSectionsPanel() {
        var root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(BG_TAB_PANEL);
        root.setBorder(new EmptyBorder(6, 6, 6, 6));

        var card = createCardPanel("Add Department, Course & Instructor");
        var form = new JPanel(new GridBagLayout());
        form.setOpaque(false);

        var departmentBox = createEditableComboBox(
                new String[]{"IT", "CS", "IS", "SE", "Management", "Economics", "Other"},
                "Placeholder: Select or type a department (e.g. IT, CS)"
        );
        var codeField = createStyledTextField("Placeholder: e.g. ITEC-320");
        var titleField = createStyledTextField("Placeholder: e.g. Distributed Systems");
        var sectionBox = createEditableComboBox(
                new String[]{"A", "B", "C", "D"},
                "Placeholder: Select section A, B, C, or D (or type custom)"
        );
        var instructorField = createStyledTextField("Placeholder: Instructor full name");
        var studentsSpinner = new JSpinner(new SpinnerNumberModel(40, 1, 400, 5));
        styleSpinner(studentsSpinner);
        var sessionsSpinner = new JSpinner(new SpinnerNumberModel(2, 1, 5, 1));
        styleSpinner(sessionsSpinner);
        var labCheckBox = new JCheckBox("Requires Lab Room");
        styleCheckBox(labCheckBox);

        var addButton = createActionButton("+ Add Course", BTN_PRIMARY, BTN_PRIMARY_HOVER, "Add course section");
        var clearButton = createActionButton("Clear", BTN_NEUTRAL, BTN_NEUTRAL_HOVER, "Clear inputs");

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridy = 0;
        gbc.gridx = 0; gbc.weightx = 0.14; form.add(createFieldLabel("Department"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.24; form.add(departmentBox, gbc);
        gbc.gridx = 2; gbc.weightx = 0.14; form.add(createFieldLabel("Course Code"), gbc);
        gbc.gridx = 3; gbc.weightx = 0.24; form.add(codeField, gbc);

        gbc.gridy = 1;
        gbc.gridx = 0; form.add(createFieldLabel("Course Title"), gbc);
        gbc.gridx = 1; form.add(titleField, gbc);
        gbc.gridx = 2; form.add(createFieldLabel("Section"), gbc);
        gbc.gridx = 3; form.add(sectionBox, gbc);

        gbc.gridy = 2;
        gbc.gridx = 0; form.add(createFieldLabel("Instructor"), gbc);
        gbc.gridx = 1; form.add(instructorField, gbc);
        gbc.gridx = 2; form.add(createFieldLabel("Students"), gbc);
        gbc.gridx = 3; form.add(studentsSpinner, gbc);

        gbc.gridy = 3;
        gbc.gridx = 0; form.add(createFieldLabel("Sessions / Week"), gbc);
        gbc.gridx = 1; form.add(sessionsSpinner, gbc);
        gbc.gridx = 2; form.add(labCheckBox, gbc);

        var btnGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        btnGroup.setOpaque(false);
        btnGroup.add(clearButton);
        btnGroup.add(addButton);
        gbc.gridx = 3; form.add(btnGroup, gbc);

        var tableCard = createCardPanel("Registered Departments, Courses & Instructors (Double-click or click 'Edit Selected' to edit any field)");
        sectionTable = createStyledTable(sectionTableModel);
        sectionTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && sectionTable.getSelectedRow() >= 0) {
                    editSelectedSectionRow();
                }
            }
        });
        tableCard.add(createScrollPane(sectionTable), BorderLayout.CENTER);

        var editSectionBtn = createActionButton("Edit Selected", BTN_PRIMARY, BTN_PRIMARY_HOVER, "Edit selected course section");
        var deleteSectionBtn = createActionButton("Remove Selected", BTN_DANGER, BTN_DANGER_HOVER, "Remove selected course section");
        var tableActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        tableActions.setOpaque(false);
        tableActions.add(editSectionBtn);
        tableActions.add(deleteSectionBtn);
        tableCard.add(tableActions, BorderLayout.SOUTH);

        clearButton.addActionListener(e -> {
            codeField.setText("");
            titleField.setText("");
            sectionBox.setSelectedIndex(0);
            instructorField.setText("");
            studentsSpinner.setValue(40);
            sessionsSpinner.setValue(2);
            labCheckBox.setSelected(false);
            codeField.requestFocusInWindow();
        });

        addButton.addActionListener(e -> {
            try {
                Object deptVal = departmentBox.getSelectedItem();
                String dept = (deptVal == null || deptVal.toString().isBlank()) ? "General" : deptVal.toString().trim();
                Object secVal = sectionBox.getSelectedItem();
                String secName = secVal == null ? "" : secVal.toString().trim();

                var sec = new CourseSection(
                        codeField.getText().trim(),
                        titleField.getText().trim(),
                        secName,
                        instructorField.getText().trim(),
                        (Integer) studentsSpinner.getValue(),
                        labCheckBox.isSelected(),
                        (Integer) sessionsSpinner.getValue()
                );
                addSectionWithDept(dept, sec);
                refreshSectionTable();
                refreshDepartmentFilterOptions();
                generateAndDisplaySchedule();
                codeField.setText("");
                titleField.setText("");
                instructorField.setText("");
                labCheckBox.setSelected(false);
                JOptionPane.showMessageDialog(this, "Course section added: " + sec.courseCode() + " [" + sec.section() + "] (" + dept + ")");
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Input Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        editSectionBtn.addActionListener(e -> editSelectedSectionRow());

        deleteSectionBtn.addActionListener(e -> {
            int row = sectionTable.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(this, "Please select a course section row to remove.", "Selection Required", JOptionPane.WARNING_MESSAGE);
                return;
            }
            var removed = sections.remove(row);
            sectionDepartments.remove(sectionKey(removed));
            refreshSectionTable();
            refreshDepartmentFilterOptions();
            generateAndDisplaySchedule();
        });

        card.add(form, BorderLayout.CENTER);
        root.add(card, BorderLayout.NORTH);
        root.add(tableCard, BorderLayout.CENTER);
        return root;
    }

    private void editSelectedSectionRow() {
        int row = sectionTable.getSelectedRow();
        if (row < 0 || row >= sections.size()) {
            JOptionPane.showMessageDialog(this, "Please select a course section row to edit.", "Selection Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        CourseSection currentSec = sections.get(row);
        String currentDept = getDepartmentFor(currentSec);

        JDialog dialog = new JDialog(this, "Edit Department & Course — " + currentSec.courseCode() + " [" + currentSec.section() + "]", true);
        dialog.setSize(470, 410);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(12, 14, 8, 14));
        form.setBackground(Color.WHITE);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JComboBox<String> deptBox = createEditableComboBox(
                new String[]{"IT", "CS", "IS", "SE", "Management", "Economics", "Other"},
                "Placeholder: Select or type Department"
        );
        deptBox.setSelectedItem(currentDept);

        JTextField codeField = createStyledTextField("Placeholder: e.g. ITEC-320");
        codeField.setText(currentSec.courseCode());

        JTextField titleField = createStyledTextField("Placeholder: e.g. Distributed Systems");
        titleField.setText(currentSec.courseTitle());

        JComboBox<String> secBox = createEditableComboBox(
                new String[]{"A", "B", "C", "D"},
                "Placeholder: Select or type Section"
        );
        secBox.setSelectedItem(currentSec.section());

        JTextField instructorField = createStyledTextField("Placeholder: Instructor full name");
        instructorField.setText(currentSec.instructor());

        JSpinner studentsSpinner = new JSpinner(new SpinnerNumberModel(currentSec.studentCount(), 1, 500, 1));
        styleSpinner(studentsSpinner);

        JSpinner sessionsSpinner = new JSpinner(new SpinnerNumberModel(currentSec.sessionsPerWeek(), 1, 7, 1));
        styleSpinner(sessionsSpinner);

        JCheckBox labBox = new JCheckBox("Requires Lab Room");
        labBox.setSelected(currentSec.requiresLab());
        styleCheckBox(labBox);

        int r = 0;
        gbc.gridy = r; gbc.gridx = 0; gbc.weightx = 0.35; form.add(createFieldLabel("Department"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.65; form.add(deptBox, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Course Code"), gbc);
        gbc.gridx = 1; form.add(codeField, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Course Title"), gbc);
        gbc.gridx = 1; form.add(titleField, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Section"), gbc);
        gbc.gridx = 1; form.add(secBox, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Instructor"), gbc);
        gbc.gridx = 1; form.add(instructorField, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Students"), gbc);
        gbc.gridx = 1; form.add(studentsSpinner, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Sessions / Week"), gbc);
        gbc.gridx = 1; form.add(sessionsSpinner, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Lab Requirement"), gbc);
        gbc.gridx = 1; form.add(labBox, gbc);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        actions.setBackground(BG_CARD_HEADER);

        JButton saveBtn = createActionButton("Save Changes", BTN_SUCCESS, BTN_SUCCESS_HOVER, "Save edited course section");
        JButton cancelBtn = createActionButton("Cancel", BTN_NEUTRAL, BTN_NEUTRAL_HOVER, "Cancel editing");

        saveBtn.addActionListener(ev -> {
            try {
                Object deptObj = deptBox.getSelectedItem();
                String newDept = (deptObj == null || deptObj.toString().isBlank()) ? "General" : deptObj.toString().trim();
                Object secObj = secBox.getSelectedItem();
                String newSecName = secObj == null ? "" : secObj.toString().trim();

                CourseSection updatedSec = new CourseSection(
                        codeField.getText().trim(),
                        titleField.getText().trim(),
                        newSecName,
                        instructorField.getText().trim(),
                        (Integer) studentsSpinner.getValue(),
                        labBox.isSelected(),
                        (Integer) sessionsSpinner.getValue()
                );

                String oldKey = sectionKey(currentSec);
                String newKey = sectionKey(updatedSec);

                for (int i = 0; i < sections.size(); i++) {
                    if (i != row && sectionKey(sections.get(i)).equalsIgnoreCase(newKey)) {
                        JOptionPane.showMessageDialog(dialog, "Another course entry already uses " + updatedSec.courseCode() + " [" + updatedSec.section() + "].", "Duplicate Section", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                }

                sections.set(row, updatedSec);
                sectionDepartments.remove(oldKey);
                sectionDepartments.put(newKey, newDept);

                refreshSectionTable();
                refreshDepartmentFilterOptions();
                generateAndDisplaySchedule();
                dialog.dispose();
            } catch (IllegalArgumentException ex) {
                JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Input Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        cancelBtn.addActionListener(ev -> dialog.dispose());
        actions.add(cancelBtn);
        actions.add(saveBtn);

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(actions, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private JPanel buildSchedulePanel() {
        var panel = new JPanel(new BorderLayout(12, 12));
        panel.setBackground(BG_TAB_PANEL);
        panel.setBorder(new EmptyBorder(6, 6, 6, 6));

        var topCard = new JPanel(new BorderLayout(10, 8));
        topCard.setBackground(BG_CARD);
        topCard.setBorder(new CompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));

        var termAndModeBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        termAndModeBar.setOpaque(false);

        academicYearBox = createEditableComboBox(
                new String[]{"2026/2027", "2025/2026", "2024/2025"},
                "Placeholder: Select or type Academic Year (e.g. 2026/2027)"
        );
        academicYearBox.setPreferredSize(new Dimension(115, 32));
        academicYearBox.addActionListener(e -> applyScheduleFilter());

        semesterBox = createEditableComboBox(
                new String[]{"Semester I", "Semester II"},
                "Placeholder: Select or type Semester (Semester I or Semester II)"
        );
        semesterBox.setPreferredSize(new Dimension(120, 32));
        semesterBox.addActionListener(e -> applyScheduleFilter());

        scheduleModeBox = new JComboBox<>(new String[]{"Mid Exam Schedule", "Final Exam Schedule"});
        scheduleModeBox.setFont(FONT_BODY);
        scheduleModeBox.setBackground(Color.WHITE);
        scheduleModeBox.setForeground(TEXT_DARK);
        scheduleModeBox.setPreferredSize(new Dimension(170, 32));
        scheduleModeBox.addActionListener(e -> generateAndDisplaySchedule());

        var generateButton = createActionButton("Generate Schedule", BTN_PRIMARY, BTN_PRIMARY_HOVER, "Generate schedule");
        var editButton = createActionButton("Edit Selected", BTN_PRIMARY, BTN_PRIMARY_HOVER, "Edit selected schedule row");
        var exportButton = createActionButton("Export CSV", BTN_SUCCESS, BTN_SUCCESS_HOVER, "Export schedule to CSV");
        var clearNotesButton = createActionButton("Clear Notes", BTN_NEUTRAL, BTN_NEUTRAL_HOVER, "Clear warnings");

        generateButton.addActionListener(e -> generateAndDisplaySchedule());
        editButton.addActionListener(e -> editSelectedScheduleRow());
        exportButton.addActionListener(e -> exportCurrentSchedule());
        clearNotesButton.addActionListener(e -> warningArea.setText(""));

        termAndModeBar.add(createFieldLabel("Year:"));
        termAndModeBar.add(academicYearBox);
        termAndModeBar.add(createFieldLabel("Semester:"));
        termAndModeBar.add(semesterBox);
        termAndModeBar.add(createFieldLabel("Mode:"));
        termAndModeBar.add(scheduleModeBox);
        termAndModeBar.add(generateButton);
        termAndModeBar.add(editButton);
        termAndModeBar.add(exportButton);
        termAndModeBar.add(clearNotesButton);

        var filterBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        filterBar.setOpaque(false);

        deptFilterBox = new JComboBox<>(new String[]{"All", "IT"});
        deptFilterBox.setFont(FONT_BODY);
        deptFilterBox.setPreferredSize(new Dimension(100, 32));
        deptFilterBox.addActionListener(e -> applyScheduleFilter());

        searchFilterField = createStyledTextField("Placeholder: Search instructor, course, or room");
        searchFilterField.setPreferredSize(new Dimension(165, 32));
        searchFilterField.addActionListener(e -> applyScheduleFilter());

        var resetFilterBtn = createActionButton("Reset Filter", BTN_NEUTRAL, BTN_NEUTRAL_HOVER, "Reset filter");
        resetFilterBtn.addActionListener(e -> {
            deptFilterBox.setSelectedItem("All");
            searchFilterField.setText("");
            applyScheduleFilter();
        });

        filterBar.add(createFieldLabel("Dept:"));
        filterBar.add(deptFilterBox);
        filterBar.add(createFieldLabel("Search:"));
        filterBar.add(searchFilterField);
        filterBar.add(resetFilterBtn);

        topCard.add(termAndModeBar, BorderLayout.WEST);
        topCard.add(filterBar, BorderLayout.EAST);

        var tableCard = createCardPanel("Generated Exam Timetable (Double-click or click 'Edit Selected' to edit • Lunch Excluded: 6:00–8:00 ET)");
        scheduleTable = createStyledTable(scheduleTableModel);
        scheduleTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && scheduleTable.getSelectedRow() >= 0) {
                    editSelectedScheduleRow();
                }
            }
        });
        tableCard.add(createScrollPane(scheduleTable), BorderLayout.CENTER);

        var bottomCard = createCardPanel("Warnings / Unscheduled Notes");
        bottomCard.add(createScrollPane(warningArea), BorderLayout.CENTER);

        var centerSplit = new JPanel(new BorderLayout(12, 12));
        centerSplit.setOpaque(false);
        centerSplit.add(tableCard, BorderLayout.CENTER);
        centerSplit.add(bottomCard, BorderLayout.SOUTH);

        panel.add(topCard, BorderLayout.NORTH);
        panel.add(centerSplit, BorderLayout.CENTER);
        return panel;
    }

    private void generateAndDisplaySchedule() {
        warningArea.setText("");
        boolean finalExam = isFinalExamMode();
        String modeLabel = finalExam ? "Final Exam Schedule" : "Mid Exam Schedule";
        String examKind = finalExam ? "final exam" : "mid exam";

        List<ScheduleSlot> generated = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        List<TimeSlot> allowedSlots = timeSlots.stream()
                .filter(ts -> !ts.overlapsLunchBreak())
                .toList();

        Set<String> busyRoomsAtSlot = new HashSet<>();
        Set<String> busyInstructorsAtSlot = new HashSet<>();
        Set<String> busyDepartmentsAtSlot = new HashSet<>();

        List<CourseSection> orderedSections = new ArrayList<>(sections);
        orderedSections.sort((a, b) -> {
            if (a.requiresLab() != b.requiresLab()) {
                return a.requiresLab() ? -1 : 1;
            }
            return Integer.compare(b.studentCount(), a.studentCount());
        });

        for (CourseSection sec : orderedSections) {
            String dept = getDepartmentFor(sec);
            String deptKey = dept.toLowerCase(Locale.ROOT);
            String instructorKey = sec.instructor().trim().toLowerCase(Locale.ROOT);

            boolean assigned = false;
            Set<DayOfWeek> usedDays = new HashSet<>();

            for (TimeSlot ts : allowedSlots) {
                if (usedDays.contains(ts.day())) {
                    continue;
                }
                String slotKey = ts.key();
                if (busyDepartmentsAtSlot.contains(deptKey + "@" + slotKey)
                        || busyInstructorsAtSlot.contains(instructorKey + "@" + slotKey)) {
                    continue;
                }

                Classroom chosenRoom = null;
                for (Classroom room : classrooms) {
                    if (room.lab() != sec.requiresLab() || room.capacity() < sec.studentCount()) {
                        continue;
                    }
                    String roomBusyKey = room.roomId().toLowerCase(Locale.ROOT) + "@" + slotKey;
                    if (busyRoomsAtSlot.contains(roomBusyKey)) {
                        continue;
                    }
                    if (chosenRoom == null || room.capacity() < chosenRoom.capacity()) {
                        chosenRoom = room;
                    }
                }

                if (chosenRoom != null) {
                    busyDepartmentsAtSlot.add(deptKey + "@" + slotKey);
                    busyInstructorsAtSlot.add(instructorKey + "@" + slotKey);
                    busyRoomsAtSlot.add(chosenRoom.roomId().toLowerCase(Locale.ROOT) + "@" + slotKey);
                    generated.add(new ScheduleSlot(ts.day(), ts.start(), ts.end(), chosenRoom, sec));
                    usedDays.add(ts.day());
                    assigned = true;
                    break;
                }
            }

            if (!assigned) {
                warnings.add("Warning: " + sec.courseCode() + " [" + sec.section() + "] (" + dept + ", "
                        + sec.instructor() + ", " + sec.studentCount() + " students, lab=" + sec.requiresLab()
                        + ") could not be assigned a " + examKind + " slot outside lunch hours (6:00–8:00 ET / 12:00–14:00).");
            }
        }

        generated.sort((a, b) -> {
            int dayCmp = a.day().compareTo(b.day());
            if (dayCmp != 0) return dayCmp;
            int timeCmp = a.startTime().compareTo(b.startTime());
            if (timeCmp != 0) return timeCmp;
            return getDepartmentFor(a.courseSection()).compareToIgnoreCase(getDepartmentFor(b.courseSection()));
        });

        this.allGeneratedSlots = List.copyOf(generated);

        String termLabel = getSelectedAcademicYear() + " • " + getSelectedSemester();
        if (warnings.isEmpty()) {
            warningArea.setForeground(new Color(21, 128, 61));
            warningArea.setText("All " + modeLabel.toLowerCase(Locale.ROOT) + "s for " + termLabel
                    + " scheduled cleanly (lunch 6:00–8:00 ET excluded).");
        } else {
            warningArea.setForeground(new Color(180, 83, 9));
            for (String w : warnings) {
                warningArea.append(w + "\n");
            }
        }

        applyScheduleFilter();
    }

    private void exportCurrentSchedule() {
        if (lastGeneratedSlots.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No schedule slots available to export.", "Export Info", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        String academicYear = getSelectedAcademicYear();
        String semester = getSelectedSemester();
        boolean finalExam = isFinalExamMode();
        String modeLabel = finalExam ? "Final Exam Schedule" : "Mid Exam Schedule";
        String tagPrefix = finalExam ? "[FINAL EXAM] " : "[MID EXAM] ";

        try {
            String safeYear = academicYear.replace('/', '-').replace('\\', '-');
            String safeSem = semester.replace(' ', '_');
            String prefix = finalExam ? "auwc_final_exam" : "auwc_mid_exam";
            Path outputPath = Path.of(prefix + "_" + safeYear + "_" + safeSem + ".csv");

            List<String> lines = new ArrayList<>();
            lines.add("Academic Year,Semester,Mode,Day,Start,End,Department,Classroom,Building,Course,Section,Instructor,Students");

            for (ScheduleSlot slot : lastGeneratedSlots) {
                CourseSection sec = slot.courseSection();
                String dept = getDepartmentFor(sec);
                String courseDisplay = tagPrefix + sec.courseCode() + " - " + sec.courseTitle();

                lines.add(String.join(",",
                        escapeCsv(academicYear),
                        escapeCsv(semester),
                        escapeCsv(modeLabel),
                        escapeCsv(slot.day().toString()),
                        escapeCsv(slot.startTime().toString()),
                        escapeCsv(slot.endTime().toString()),
                        escapeCsv(dept),
                        escapeCsv(slot.classroom().roomId()),
                        escapeCsv(slot.classroom().building()),
                        escapeCsv(courseDisplay),
                        escapeCsv(sec.section()),
                        escapeCsv(sec.instructor()),
                        String.valueOf(sec.studentCount())
                ));
            }

            Files.write(outputPath, lines, StandardCharsets.UTF_8);
            JOptionPane.showMessageDialog(
                    this,
                    "CSV exported (" + academicYear + " • " + semester + "):\n" + outputPath.toAbsolutePath()
            );
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Failed to save CSV file: " + ex.getMessage(), "Export Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private static String escapeCsv(String value) {
        if (value == null) return "";
        String escaped = value.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }

    private void editSelectedScheduleRow() {
        int selectedRow = scheduleTable.getSelectedRow();
        if (selectedRow < 0 || selectedRow >= lastGeneratedSlots.size()) {
            JOptionPane.showMessageDialog(this, "Please select a schedule row to edit.", "Selection Required", JOptionPane.WARNING_MESSAGE);
            return;
        }

        ScheduleSlot currentSlot = lastGeneratedSlots.get(selectedRow);
        CourseSection currentSec = currentSlot.courseSection();
        String dept = getDepartmentFor(currentSec);

        JDialog dialog = new JDialog(this, "Edit Scheduled Slot — " + currentSec.courseCode() + " [" + currentSec.section() + "]", true);
        dialog.setSize(450, 360);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(10, 10));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(new EmptyBorder(12, 14, 8, 14));
        form.setBackground(Color.WHITE);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JComboBox<DayOfWeek> dayBox = new JComboBox<>(new DayOfWeek[]{
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY
        });
        dayBox.setSelectedItem(currentSlot.day());
        dayBox.setFont(FONT_BODY);

        JTextField startField = createStyledTextField("Placeholder: HH:mm (e.g. 08:30)");
        startField.setText(currentSlot.startTime().toString());

        JTextField endField = createStyledTextField("Placeholder: HH:mm (e.g. 10:00)");
        endField.setText(currentSlot.endTime().toString());

        List<String> roomChoices = new ArrayList<>();
        for (Classroom c : classrooms) {
            roomChoices.add(c.roomId());
        }
        if (!roomChoices.contains(currentSlot.classroom().roomId())) {
            roomChoices.add(0, currentSlot.classroom().roomId());
        }
        JComboBox<String> roomBox = createEditableComboBox(roomChoices.toArray(new String[0]), "Placeholder: Select or type Room ID");
        roomBox.setSelectedItem(currentSlot.classroom().roomId());

        JComboBox<String> buildingBox = createEditableComboBox(new String[]{"NEW Block", "OLD Block"}, "Placeholder: Select NEW Block or OLD Block");
        buildingBox.setSelectedItem(currentSlot.classroom().building());

        JTextField instructorField = createStyledTextField("Placeholder: Instructor name");
        instructorField.setText(currentSec.instructor());

        JSpinner studentsSpinner = new JSpinner(new SpinnerNumberModel(currentSec.studentCount(), 1, 500, 1));
        styleSpinner(studentsSpinner);

        int r = 0;
        gbc.gridy = r; gbc.gridx = 0; gbc.weightx = 0.35; form.add(createFieldLabel("Day"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.65; form.add(dayBox, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Start Time (24h)"), gbc);
        gbc.gridx = 1; form.add(startField, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("End Time (24h)"), gbc);
        gbc.gridx = 1; form.add(endField, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Classroom"), gbc);
        gbc.gridx = 1; form.add(roomBox, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Building"), gbc);
        gbc.gridx = 1; form.add(buildingBox, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Instructor"), gbc);
        gbc.gridx = 1; form.add(instructorField, gbc);

        r++;
        gbc.gridy = r; gbc.gridx = 0; form.add(createFieldLabel("Students"), gbc);
        gbc.gridx = 1; form.add(studentsSpinner, gbc);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        actions.setBackground(BG_CARD_HEADER);

        JButton saveBtn = createActionButton("Save Changes", BTN_SUCCESS, BTN_SUCCESS_HOVER, "Save changes");
        JButton cancelBtn = createActionButton("Cancel", BTN_NEUTRAL, BTN_NEUTRAL_HOVER, "Cancel");

        saveBtn.addActionListener(ev -> {
            try {
                DayOfWeek newDay = (DayOfWeek) dayBox.getSelectedItem();
                LocalTime newStart = LocalTime.parse(startField.getText().trim());
                LocalTime newEnd = LocalTime.parse(endField.getText().trim());

                if (!newEnd.isAfter(newStart)) {
                    JOptionPane.showMessageDialog(dialog, "End time must be after start time.", "Time Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                TimeSlot editedSlot = new TimeSlot(newDay, newStart, newEnd);
                if (editedSlot.overlapsLunchBreak()) {
                    JOptionPane.showMessageDialog(dialog, "Lunch break (6:00–8:00 Ethiopian Time / 12:00–14:00) is excluded.", "Lunch Break Protected", JOptionPane.WARNING_MESSAGE);
                    return;
                }

                String newRoomId = roomBox.getSelectedItem() == null ? "" : roomBox.getSelectedItem().toString().trim();
                String newBuilding = buildingBox.getSelectedItem() == null ? "" : buildingBox.getSelectedItem().toString().trim();
                String newInstructor = instructorField.getText().trim();
                int newStudents = (Integer) studentsSpinner.getValue();

                if (newRoomId.isEmpty() || newBuilding.isEmpty() || newInstructor.isEmpty()) {
                    JOptionPane.showMessageDialog(dialog, "Classroom, Building, and Instructor cannot be empty.", "Input Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                Classroom matchedRoom = classrooms.stream()
                        .filter(c -> c.roomId().equalsIgnoreCase(newRoomId))
                        .findFirst()
                        .orElse(null);

                int roomCap = matchedRoom != null ? matchedRoom.capacity() : Math.max(newStudents, currentSlot.classroom().capacity());
                boolean isLab = matchedRoom != null ? matchedRoom.lab() : currentSec.requiresLab();
                Classroom updatedRoom = new Classroom(newRoomId, newBuilding, roomCap, isLab);

                CourseSection updatedSection = new CourseSection(
                        currentSec.courseCode(),
                        currentSec.courseTitle(),
                        currentSec.section(),
                        newInstructor,
                        newStudents,
                        currentSec.requiresLab(),
                        currentSec.sessionsPerWeek()
                );

                ScheduleSlot updatedSlot = new ScheduleSlot(newDay, newStart, newEnd, updatedRoom, updatedSection);

                List<String> conflictNotes = new ArrayList<>();
                if (matchedRoom != null && matchedRoom.capacity() < newStudents) {
                    conflictNotes.add("Room " + matchedRoom.roomId() + " capacity (" + matchedRoom.capacity() + ") is less than " + newStudents + " students.");
                }

                for (ScheduleSlot other : allGeneratedSlots) {
                    if (other == currentSlot) continue;
                    boolean sameTimeAndDay = other.day() == newDay
                            && newStart.isBefore(other.endTime())
                            && newEnd.isAfter(other.startTime());
                    if (!sameTimeAndDay) continue;
                    if (other.classroom().roomId().equalsIgnoreCase(newRoomId)) {
                        conflictNotes.add("Classroom " + newRoomId + " is already assigned to " + other.courseSection().courseCode() + " at this time.");
                    }
                    if (other.courseSection().instructor().equalsIgnoreCase(newInstructor)) {
                        conflictNotes.add("Instructor " + newInstructor + " already has " + other.courseSection().courseCode() + " at this time.");
                    }
                    if (getDepartmentFor(other.courseSection()).equalsIgnoreCase(dept)) {
                        conflictNotes.add("Department " + dept + " already has " + other.courseSection().courseCode() + " at this time.");
                    }
                }

                if (!conflictNotes.isEmpty()) {
                    int choice = JOptionPane.showConfirmDialog(
                            dialog,
                            "Potential conflict detected:\n• " + String.join("\n• ", conflictNotes) + "\n\nSave edit anyway?",
                            "Conflict Warning",
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.WARNING_MESSAGE
                    );
                    if (choice != JOptionPane.YES_OPTION) return;
                    warningArea.setForeground(new Color(180, 83, 9));
                    warningArea.append("Manual edit note (" + updatedSection.courseCode() + " [" + updatedSection.section() + "]): "
                            + String.join(" | ", conflictNotes) + "\n");
                }

                List<ScheduleSlot> mutableAll = new ArrayList<>(allGeneratedSlots);
                int idx = mutableAll.indexOf(currentSlot);
                if (idx >= 0) mutableAll.set(idx, updatedSlot);
                mutableAll.sort((a, b) -> {
                    int dayCmp = a.day().compareTo(b.day());
                    if (dayCmp != 0) return dayCmp;
                    int timeCmp = a.startTime().compareTo(b.startTime());
                    if (timeCmp != 0) return timeCmp;
                    return getDepartmentFor(a.courseSection()).compareToIgnoreCase(getDepartmentFor(b.courseSection()));
                });

                this.allGeneratedSlots = List.copyOf(mutableAll);
                applyScheduleFilter();
                dialog.dispose();
            } catch (DateTimeParseException ex) {
                JOptionPane.showMessageDialog(dialog, "Use valid 24-hour time format HH:mm (e.g. 08:30 or 14:00).", "Time Format Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        cancelBtn.addActionListener(ev -> dialog.dispose());
        actions.add(cancelBtn);
        actions.add(saveBtn);

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(actions, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void applyScheduleFilter() {
        scheduleTableModel.setRowCount(0);
        boolean finalExam = isFinalExamMode();
        String tag = finalExam ? "[FINAL EXAM] " : "[MID EXAM] ";
        String academicYear = getSelectedAcademicYear();
        String semester = getSelectedSemester();

        String selectedDept = deptFilterBox != null && deptFilterBox.getSelectedItem() != null
                ? deptFilterBox.getSelectedItem().toString()
                : "All";
        String query = searchFilterField != null
                ? searchFilterField.getText().trim().toLowerCase(Locale.ROOT)
                : "";

        List<ScheduleSlot> filtered = new ArrayList<>();
        for (var slot : allGeneratedSlots) {
            var sec = slot.courseSection();
            String dept = getDepartmentFor(sec);

            boolean matchesDept = "All".equalsIgnoreCase(selectedDept) || dept.equalsIgnoreCase(selectedDept);
            boolean matchesQuery = query.isEmpty()
                    || sec.instructor().toLowerCase(Locale.ROOT).contains(query)
                    || sec.courseCode().toLowerCase(Locale.ROOT).contains(query)
                    || sec.courseTitle().toLowerCase(Locale.ROOT).contains(query)
                    || slot.classroom().roomId().toLowerCase(Locale.ROOT).contains(query)
                    || dept.toLowerCase(Locale.ROOT).contains(query);

            if (matchesDept && matchesQuery) {
                filtered.add(slot);
                String courseDisplay = tag + sec.courseCode() + " - " + sec.courseTitle();

                scheduleTableModel.addRow(new Object[]{
                        academicYear,
                        semester,
                        slot.day(),
                        slot.startTime(),
                        slot.endTime(),
                        dept,
                        slot.classroom().roomId(),
                        slot.classroom().building(),
                        courseDisplay,
                        sec.section(),
                        sec.instructor(),
                        sec.studentCount()
                });
            }
        }

        this.lastGeneratedSlots = List.copyOf(filtered);
        updateStatusSummary();
    }

    private void refreshRoomTable() {
        roomTableModel.setRowCount(0);
        for (var room : classrooms) {
            roomTableModel.addRow(new Object[]{
                    room.roomId(),
                    room.building(),
                    room.capacity(),
                    room.lab() ? "Lab" : "Lecture"
            });
        }
    }

    private void refreshSectionTable() {
        sectionTableModel.setRowCount(0);
        for (var sec : sections) {
            sectionTableModel.addRow(new Object[]{
                    getDepartmentFor(sec),
                    sec.courseCode(),
                    sec.courseTitle(),
                    sec.section(),
                    sec.instructor(),
                    sec.studentCount(),
                    sec.requiresLab() ? "Yes" : "No",
                    sec.sessionsPerWeek()
            });
        }
    }

    private void updateStatusSummary() {
        String modeName = isFinalExamMode() ? "Final Exam Schedule" : "Mid Exam Schedule";
        statusSummaryLabel.setText(
                getSelectedAcademicYear() + " • " + getSelectedSemester()
                        + "  |  Mode: " + modeName
                        + "  |  Classrooms: " + classrooms.size()
                        + "  |  Course Sections: " + sections.size()
                        + "  |  Showing Slots: " + lastGeneratedSlots.size() + " / " + allGeneratedSlots.size()
        );
    }

    private DefaultTableModel createNonEditableModel(Object[] columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JPanel createCardPanel(String title) {
        var card = new JPanel(new BorderLayout(8, 8));
        card.setBackground(BG_CARD);
        card.setBorder(new CompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(10, 14, 12, 14)
        ));

        var titleBar = new JPanel(new BorderLayout());
        titleBar.setBackground(BG_CARD_HEADER);
        titleBar.setBorder(new CompoundBorder(
                new LineBorder(new Color(226, 232, 240), 1, true),
                new EmptyBorder(6, 10, 6, 10)
        ));

        var heading = new JLabel(title);
        heading.setFont(FONT_CARD_TITLE);
        heading.setForeground(TEXT_DARK);
        titleBar.add(heading, BorderLayout.WEST);

        card.add(titleBar, BorderLayout.NORTH);
        return card;
    }

    private JLabel createFieldLabel(String text) {
        var label = new JLabel(text);
        label.setFont(FONT_LABEL);
        label.setForeground(TEXT_MUTED);
        return label;
    }

    private JTextField createStyledTextField(String placeholder) {
        var field = new JTextField();
        field.setFont(FONT_BODY);
        field.setForeground(TEXT_DARK);
        field.setBackground(Color.WHITE);
        field.setToolTipText(placeholder);
        field.setPreferredSize(new Dimension(120, 32));
        field.setBorder(new CompoundBorder(
                new LineBorder(BORDER_LIGHT, 1, true),
                new EmptyBorder(4, 8, 4, 8)
        ));
        return field;
    }

    private void styleSpinner(JSpinner spinner) {
        spinner.setFont(FONT_BODY);
        spinner.setPreferredSize(new Dimension(90, 32));
        JComponent editor = spinner.getEditor();
        if (editor instanceof JSpinner.DefaultEditor defaultEditor) {
            defaultEditor.getTextField().setFont(FONT_BODY);
            defaultEditor.getTextField().setBackground(Color.WHITE);
            defaultEditor.getTextField().setForeground(TEXT_DARK);
        }
    }

    private void styleCheckBox(JCheckBox checkBox) {
        checkBox.setFont(FONT_BODY);
        checkBox.setForeground(TEXT_DARK);
        checkBox.setOpaque(false);
        checkBox.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private JButton createActionButton(String text, Color baseColor, Color hoverColor, String placeholder) {
        var button = new JButton(text);
        button.setFont(FONT_BUTTON);
        button.setForeground(Color.WHITE);
        button.setBackground(baseColor);
        button.setToolTipText(placeholder);
        button.setFocusPainted(false);
        button.setContentAreaFilled(true);
        button.setOpaque(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setBorder(new CompoundBorder(
                new LineBorder(baseColor.darker(), 1, true),
                new EmptyBorder(7, 14, 7, 14)
        ));

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.setBackground(hoverColor);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                button.setBackground(baseColor);
            }
        });
        return button;
    }

    private JTable createStyledTable(DefaultTableModel model) {
        var table = new JTable(model);
        table.setFont(FONT_BODY);
        table.setRowHeight(28);
        table.setShowGrid(true);
        table.setGridColor(new Color(226, 232, 240));
        table.setSelectionBackground(BG_SELECTION);
        table.setSelectionForeground(TEXT_DARK);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_LABEL);
        header.setBackground(BG_CARD_HEADER);
        header.setForeground(TEXT_DARK);
        header.setPreferredSize(new Dimension(header.getWidth(), 34));
        header.setReorderingAllowed(false);

        DefaultTableCellRenderer cellRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? BG_ROW_EVEN : BG_ROW_ODD);
                    c.setForeground(TEXT_DARK);
                }
                setHorizontalAlignment(value instanceof Number ? SwingConstants.CENTER : SwingConstants.LEFT);
                setBorder(new EmptyBorder(0, 8, 0, 8));
                return c;
            }
        };

        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(cellRenderer);
        }
        return table;
    }

    private JScrollPane createScrollPane(Component view) {
        var scrollPane = new JScrollPane(view);
        scrollPane.setBorder(new LineBorder(BORDER_LIGHT, 1, true));
        scrollPane.getViewport().setBackground(Color.WHITE);
        return scrollPane;
    }

    private static List<Classroom> defaultClassrooms() {
        return List.of(
                new Classroom("R-101", "OLD Block", 45, false),
                new Classroom("R-102", "OLD Block", 60, false),
                new Classroom("R-205", "NEW Block", 80, false),
                new Classroom("LAB-01", "NEW Block", 40, true),
                new Classroom("LAB-02", "NEW Block", 50, true)
        );
    }

    private static List<TimeSlot> defaultTimeSlots() {
        var workDays = List.of(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY
        );

        var slotTimes = List.of(
                new LocalTime[]{LocalTime.of(8, 30), LocalTime.of(10, 0)},
                new LocalTime[]{LocalTime.of(10, 15), LocalTime.of(11, 45)},
                new LocalTime[]{LocalTime.of(14, 0), LocalTime.of(16, 0)}
        );

        return workDays.stream()
                .flatMap(day -> slotTimes.stream().map(times -> new TimeSlot(day, times[0], times[1])))
                .toList();
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(() -> new SchedulerGUI().setVisible(true));
    }
}