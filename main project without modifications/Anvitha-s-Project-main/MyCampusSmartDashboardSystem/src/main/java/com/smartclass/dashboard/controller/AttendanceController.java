package com.smartclass.dashboard.controller;

import com.smartclass.dashboard.entity.Attendance;
import com.smartclass.dashboard.entity.Student;
import com.smartclass.dashboard.entity.Timetable;
import com.smartclass.dashboard.exception.StudentNotFoundException;
import com.smartclass.dashboard.repository.AttendanceRepository;
import com.smartclass.dashboard.repository.StudentRepository;
import com.smartclass.dashboard.repository.TimetableRepository;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/attendance")
public class AttendanceController {

    private final AttendanceRepository attendanceRepository;
    private final StudentRepository studentRepository;
    private final TimetableRepository timetableRepository;

    public AttendanceController(AttendanceRepository attendanceRepository,
                                StudentRepository studentRepository,
                                TimetableRepository timetableRepository) {
        this.attendanceRepository = attendanceRepository;
        this.studentRepository = studentRepository;
        this.timetableRepository = timetableRepository;
    }

    @GetMapping
    public List<Attendance> getAllAttendance() {
        return attendanceRepository.findAll();
    }

    @PostMapping
    public Attendance markAttendanceRfidDefault(
            @RequestParam Map<String, String> params,
            @RequestBody(required = false) Map<String, Object> data
    ) {
        String rfidUid = firstString(params, "rfidUid", "rfid", "uid", "cardUid", "card", "tagUid", "tag");
        String subject = firstString(params, "subject", "sub");
        String status = firstString(params, "status");
        String sectionId = firstString(params, "sectionId", "section_id");
        String sectionName = firstString(params, "sectionName", "section_name");
        Boolean autoAbsent = parseBoolean(params.get("autoAbsent"));

        if (data != null) {
            if (rfidUid == null) rfidUid = firstString(data, "rfidUid", "rfid", "uid", "cardUid", "card", "tagUid", "tag");
            if (subject == null) subject = firstString(data, "subject", "sub");
            if (status == null) status = firstString(data, "status");
            if (sectionId == null) sectionId = firstString(data, "sectionId", "section_id");
            if (sectionName == null) sectionName = firstString(data, "sectionName", "section_name");
            if (autoAbsent == null) autoAbsent = parseBoolean(data.get("autoAbsent"));
        }

        if (rfidUid == null || subject == null) {
            throw new IllegalArgumentException("rfidUid and subject are required for attendance marking.");
        }

        Attendance attendance = saveOrUpdateAttendance(getStudentByRfid(rfidUid), subject, parseStatus(status), false);
        if (Boolean.TRUE.equals(autoAbsent) && (sectionId != null || sectionName != null)) {
            markSectionAbsentExcept(rfidUid, subject, sectionId, sectionName);
        }

        return attendance;
    }

    @RequestMapping(path = "/scan", method = {RequestMethod.GET, RequestMethod.POST})
    public Attendance scanAttendance(
            @RequestParam Map<String, String> params,
            @RequestBody(required = false) Map<String, Object> data
    ) {
        return markAttendanceRfidDefault(params, data);
    }

    @RequestMapping(path = "/teacher-scan", method = {RequestMethod.GET, RequestMethod.POST})
    public Map<String, Object> teacherScanAttendance(
            @RequestParam Map<String, String> params,
            @RequestBody(required = false) Map<String, Object> data
    ) {
        String teacherId = firstString(params, "teacherId", "teacher_id", "teacher");
        String sectionId = firstString(params, "sectionId", "section_id", "section");
        String sectionName = firstString(params, "sectionName", "section_name");
        String subject = firstString(params, "subject", "sub");
        String time = firstString(params, "time");
        String day = firstString(params, "day");
        List<String> rfidUids = firstStringList(params, data, "rfidUids", "rfid_uid", "rfids", "uids", "cards", "tags", "rfidList", "scannedRfids");
        String singleRfid = firstString(params, "rfidUid", "rfid", "uid", "cardUid", "card", "tagUid", "tag");

        if (data != null) {
            if (teacherId == null) teacherId = firstString(data, "teacherId", "teacher_id", "teacher");
            if (sectionId == null) sectionId = firstString(data, "sectionId", "section_id", "section");
            if (sectionName == null) sectionName = firstString(data, "sectionName", "section_name");
            if (subject == null) subject = firstString(data, "subject", "sub");
            if (time == null) time = firstString(data, "time");
            if (day == null) day = firstString(data, "day");
            if (rfidUids.isEmpty()) {
                rfidUids = firstStringList(params, data, "rfidUids", "rfid_uid", "rfids", "uids", "cards", "tags", "rfidList", "scannedRfids");
            }
            if (singleRfid == null) singleRfid = firstString(data, "rfidUid", "rfid", "uid", "cardUid", "card", "tagUid", "tag");
        }

        if (rfidUids.isEmpty() && singleRfid != null) {
            rfidUids = List.of(singleRfid.trim());
        }

        return processTeacherScan(teacherId, sectionId, sectionName, subject, day, time, rfidUids);
    }

    @PostMapping("/teacher-scan/firebase")
    public Map<String, Object> teacherScanAttendanceFromFirebase(
            @RequestBody Map<String, Object> payload
    ) {
        String teacherId = firstString(payload, "teacherId", "teacher_id", "teacher");
        String sectionId = firstString(payload, "sectionId", "section_id", "section");
        String sectionName = firstString(payload, "sectionName", "section_name");
        String subject = firstString(payload, "subject", "sub");
        String time = firstString(payload, "time");
        String day = firstString(payload, "day");

        List<String> rfidUids = firstStringList(null, payload, "rfidUids", "rfid_uid", "rfids", "uids", "cards", "tags", "rfidList", "scannedRfids");
        if (rfidUids.isEmpty()) {
            rfidUids = extractRfidsFromFirebasePayload(payload);
        }

        return processTeacherScan(teacherId, sectionId, sectionName, subject, day, time, rfidUids);
    }

    private Map<String, Object> processTeacherScan(
            String teacherId,
            String sectionId,
            String sectionName,
            String subject,
            String day,
            String time,
            List<String> rfidUids
    ) {
        if (teacherId == null) {
            throw new IllegalArgumentException("teacherId is required for teacher section attendance.");
        }
        if (rfidUids == null || rfidUids.isEmpty()) {
            throw new IllegalArgumentException("rfidUids is required for teacher section attendance.");
        }

        rfidUids = rfidUids.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toList());

        if (rfidUids.isEmpty()) {
            throw new IllegalArgumentException("rfidUids is required for teacher section attendance.");
        }

        LocalDate today = LocalDate.now();
        if (day == null) {
            day = today.getDayOfWeek().name();
            day = day.charAt(0) + day.substring(1).toLowerCase();
        }

        List<Student> scannedStudents = rfidUids.stream()
                .map(this::getStudentByRfid)
                .collect(Collectors.toList());

        if (sectionId == null && sectionName == null) {
            String candidateSectionId = scannedStudents.get(0).getSectionId();
            String candidateSectionName = scannedStudents.get(0).getSectionName();
            boolean sameSectionId = candidateSectionId != null && scannedStudents.stream().allMatch(s -> Objects.equals(candidateSectionId, s.getSectionId()));
            boolean sameSectionName = candidateSectionName != null && scannedStudents.stream().allMatch(s -> s.getSectionName() != null && s.getSectionName().equalsIgnoreCase(candidateSectionName));
            if (sameSectionId) sectionId = candidateSectionId;
            if (sameSectionName) sectionName = candidateSectionName;
        }

        Timetable timetableSlot = findTeacherTimetableSlot(teacherId, sectionId, sectionName, day, time, subject, scannedStudents);
        if (timetableSlot == null) {
            throw new IllegalArgumentException("Unable to find timetable slot for teacher, section and day. Provide subject, sectionId, sectionName, or valid timetable day/time.");
        }
        if (subject == null) subject = timetableSlot.getSubject();
        if (sectionId == null) sectionId = timetableSlot.getSectionId();
        if (sectionName == null) sectionName = timetableSlot.getSection();

        List<Student> sectionStudents = sectionId != null
                ? studentRepository.findBySectionId(sectionId)
                : studentRepository.findBySectionName(sectionName);

        if (sectionStudents == null || sectionStudents.isEmpty()) {
            throw new IllegalArgumentException("No students found for the target section.");
        }

        Map<String, Student> scannedStudentsByRfid = scannedStudents.stream()
                .peek(student -> {
                    if (sectionId != null && !sectionId.equals(student.getSectionId())) {
                        throw new IllegalArgumentException("Scanned student " + student.getRfidUid() + " does not belong to sectionId " + sectionId + ".");
                    }
                    if (sectionName != null && student.getSectionName() != null && !sectionName.equalsIgnoreCase(student.getSectionName())) {
                        throw new IllegalArgumentException("Scanned student " + student.getRfidUid() + " does not belong to sectionName " + sectionName + ".");
                    }
                })
                .collect(Collectors.toMap(s -> s.getRfidUid().trim(), s -> s, (existing, replacement) -> existing));

        int presentCount = 0;
        int absentCount = 0;
        for (Student student : sectionStudents) {
            String studentRfid = student.getRfidUid() != null ? student.getRfidUid().trim() : null;
            char status = (studentRfid != null && scannedStudentsByRfid.containsKey(studentRfid)) ? 'P' : 'A';
            saveOrUpdateAttendance(student, subject, status, false);
            if (status == 'P') presentCount++; else absentCount++;
        }

        return Map.of(
                "teacherId", teacherId,
                "subject", subject,
                "sectionId", sectionId,
                "sectionName", sectionName,
                "presentCount", presentCount,
                "absentCount", absentCount,
                "rfidUids", rfidUids
        );
    }

    private List<String> extractRfidsFromFirebasePayload(Map<String, Object> payload) {
        List<String> found = new ArrayList<>();
        if (payload == null) {
            return List.of();
        }

        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (isPossibleUid(key) && (value instanceof Boolean || value instanceof Number || value instanceof String || value == null)) {
                found.add(key.trim());
            }

            if (value instanceof String) {
                String text = ((String) value).trim();
                if (!text.isBlank()) {
                    found.addAll(Arrays.stream(text.split("[,;\\s]+"))
                            .map(String::trim)
                            .filter(this::isPossibleUid)
                            .collect(Collectors.toList()));
                }
            } else if (value instanceof Map<?, ?>) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nested = (Map<String, Object>) value;
                found.addAll(extractRfidsFromFirebasePayload(nested));
            } else if (value instanceof List<?>) {
                for (Object item : (List<?>) value) {
                    if (item instanceof String) {
                        String text = ((String) item).trim();
                        if (!text.isBlank()) {
                            found.addAll(Arrays.stream(text.split("[,;\\s]+"))
                                    .map(String::trim)
                                    .filter(this::isPossibleUid)
                                    .collect(Collectors.toList()));
                        }
                    } else if (item instanceof Map<?, ?>) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> nested = (Map<String, Object>) item;
                        found.addAll(extractRfidsFromFirebasePayload(nested));
                    }
                }
            }
        }

        return found.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toList());
    }

    private boolean isPossibleUid(String value) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        if (text.length() < 3 || text.length() > 40) {
            return false;
        }
        return text.chars().allMatch(ch -> Character.isLetterOrDigit(ch));
    }

    private Timetable findTeacherTimetableSlot(String teacherId, String sectionId, String sectionName, String day, String time, String subject, List<Student> scannedStudents) {
        List<Timetable> slots = timetableRepository.findByTeacherId(teacherId);
        if (slots == null || slots.isEmpty()) {
            return null;
        }

        List<Timetable> candidates = slots.stream()
                .filter(t -> t.getDay() != null && t.getDay().equalsIgnoreCase(day))
                .filter(t -> subject == null || (t.getSubject() != null && t.getSubject().equalsIgnoreCase(subject)))
                .filter(t -> sectionId == null || sectionId.equals(t.getSectionId()))
                .filter(t -> sectionName == null || (t.getSection() != null && t.getSection().equalsIgnoreCase(sectionName)))
                .collect(Collectors.toList());

        if (candidates.isEmpty()) {
            return null;
        }

        if (time != null) {
            return candidates.stream()
                    .filter(t -> t.getTime() != null && t.getTime().equalsIgnoreCase(time))
                    .findFirst()
                    .orElse(null);
        }

        if (sectionId != null || sectionName != null) {
            if (candidates.size() == 1) {
                return candidates.get(0);
            }
            return candidates.stream().findFirst().orElse(null);
        }

        if (scannedStudents != null && !scannedStudents.isEmpty()) {
            String candidateSectionId = scannedStudents.get(0).getSectionId();
            String candidateSectionName = scannedStudents.get(0).getSectionName();
            boolean sameSectionId = candidateSectionId != null && scannedStudents.stream().allMatch(s -> Objects.equals(candidateSectionId, s.getSectionId()));
            boolean sameSectionName = candidateSectionName != null && scannedStudents.stream().allMatch(s -> s.getSectionName() != null && s.getSectionName().equalsIgnoreCase(candidateSectionName));

            if (sameSectionId) {
                return candidates.stream()
                        .filter(t -> candidateSectionId.equals(t.getSectionId()))
                        .findFirst()
                        .orElse(null);
            }
            if (sameSectionName) {
                return candidates.stream()
                        .filter(t -> t.getSection() != null && t.getSection().equalsIgnoreCase(candidateSectionName))
                        .findFirst()
                        .orElse(null);
            }
        }

        if (candidates.size() == 1) {
            return candidates.get(0);
        }

        return null;
    }

    // =========================
    // MARK ATTENDANCE (RFID)
    // =========================
    @RequestMapping(path = "/mark-rfid", method = {RequestMethod.GET, RequestMethod.POST})
    public Attendance markAttendanceRfid(
            @RequestParam String rfidUid,
            @RequestParam String subject,
            @RequestParam String status
    ) {
        return saveOrUpdateAttendance(getStudentByRfid(rfidUid), subject, parseStatus(status), false);
    }

    // =========================
    // MARK ATTENDANCE (MANUAL)
    // =========================
    @PostMapping("/mark-manual")
    public Attendance markAttendanceManual(@RequestBody Map<String, Object> data) {
        String studentId = (String) data.get("studentId");
        String subject = (String) data.get("subject");
        String statusStr = (String) data.get("status");
        char status = (statusStr != null && !statusStr.isEmpty()) ? statusStr.charAt(0) : 'P';

        Student student = studentRepository.findById(studentId).orElseThrow(() -> new StudentNotFoundException("Student ID not found: " + studentId));
        return saveOrUpdateAttendance(student, subject, status, false);
    }
    
    // Admin Override Endpoint
    @PostMapping("/admin-update")
    public Attendance adminUpdateAttendance(@RequestBody Map<String, Object> data) {
        String studentId = (String) data.get("studentId");
        String subject = (String) data.get("subject");
        String statusStr = (String) data.get("status");
        char status = (statusStr != null && !statusStr.isEmpty()) ? statusStr.charAt(0) : 'P';

        Student student = studentRepository.findById(studentId).orElseThrow(() -> new StudentNotFoundException("Student ID not found: " + studentId));
        return saveOrUpdateAttendance(student, subject, status, true);
    }

    private Attendance saveOrUpdateAttendance(Student student, String subject, char status, boolean isAdmin) {
        LocalDate today = LocalDate.now();
        List<Attendance> existing = attendanceRepository.findByStudentAndSubject(student, subject);

        Attendance record = existing.stream()
                .filter(a -> a.getDate().equals(today))
                .findFirst()
                .orElse(null);

        if (record == null) {
            record = new Attendance();
        }

        record.setStudent(student);
        record.setSubject(subject);
        record.setDate(today);
        record.setStatus(status);
        record.setTimestamp(LocalDateTime.now());

        return attendanceRepository.save(record);
    }

    private void markSectionAbsentExcept(String presentRfidUid, String subject, String sectionId, String sectionName) {
        Student presentStudent = getStudentByRfid(presentRfidUid);
        List<Student> sectionStudents = sectionId != null
                ? studentRepository.findBySectionId(sectionId)
                : studentRepository.findBySectionName(sectionName);

        if (sectionStudents == null || sectionStudents.isEmpty()) {
            return;
        }

        LocalDate today = LocalDate.now();
        for (Student student : sectionStudents) {
            if (student.getId().equals(presentStudent.getId())) {
                continue;
            }
            Attendance existing = attendanceRepository.findByStudentAndSubjectAndDate(student, subject, today)
                    .stream().findFirst().orElse(null);
            if (existing == null) {
                Attendance record = new Attendance();
                record.setStudent(student);
                record.setSubject(subject);
                record.setDate(today);
                record.setStatus('A');
                record.setTimestamp(LocalDateTime.now());
                attendanceRepository.save(record);
            }
        }
    }

    private Student getStudentByRfid(String rfidUid) {
        Student student = studentRepository.findByRfidUid(rfidUid.trim());
        if (student == null) {
            throw new StudentNotFoundException("Student not found for RFID: " + rfidUid);
        }
        return student;
    }

    private Boolean parseBoolean(Object value) {
        if (value == null) {
            return null;
        }
        String text = value.toString().trim().toLowerCase();
        if (text.isBlank()) {
            return null;
        }
        return text.equals("true") || text.equals("1") || text.equals("yes") || text.equals("y");
    }

    private String firstString(Map<?, ?> data, String... keys) {
        if (data == null) {
            return null;
        }
        for (String key : keys) {
            Object value = data.get(key);
            if (value instanceof String) {
                String text = ((String) value).trim();
                if (!text.isBlank()) {
                    return text;
                }
            }
        }
        return null;
    }

    private List<String> firstStringList(Map<String, String> params, Map<String, Object> data, String... keys) {
        if (params != null) {
            for (String key : keys) {
                String value = params.get(key);
                if (value != null && !value.isBlank()) {
                    return Arrays.stream(value.split("[,;\\s]+"))
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .collect(Collectors.toList());
                }
            }
        }

        if (data != null) {
            for (String key : keys) {
                Object value = data.get(key);
                if (value instanceof List<?>) {
                    return ((List<?>) value).stream()
                            .filter(Objects::nonNull)
                            .map(Object::toString)
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .collect(Collectors.toList());
                }
                if (value instanceof String) {
                    String text = ((String) value).trim();
                    if (!text.isBlank()) {
                        return Arrays.stream(text.split("[,;\\s]+"))
                                .map(String::trim)
                                .filter(s -> !s.isEmpty())
                                .collect(Collectors.toList());
                    }
                }
            }
        }

        return List.of();
    }

    private List<String> extractRfidsFromFirebasePayload(Map<String, Object> payload) {
        List<String> found = new ArrayList<>();
        if (payload == null) {
            return List.of();
        }

        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (isPossibleUid(key) && (value instanceof Boolean || value instanceof Number || value instanceof String || value == null)) {
                found.add(key.trim());
            }

            if (value instanceof String) {
                String text = ((String) value).trim();
                if (!text.isBlank()) {
                    found.addAll(Arrays.stream(text.split("[,;\\s]+"))
                            .map(String::trim)
                            .filter(this::isPossibleUid)
                            .collect(Collectors.toList()));
                }
            } else if (value instanceof Map<?, ?>) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nested = (Map<String, Object>) value;
                found.addAll(extractRfidsFromFirebasePayload(nested));
            } else if (value instanceof List<?>) {
                for (Object item : (List<?>) value) {
                    if (item instanceof String) {
                        String text = ((String) item).trim();
                        if (!text.isBlank()) {
                            found.addAll(Arrays.stream(text.split("[,;\\s]+"))
                                    .map(String::trim)
                                    .filter(this::isPossibleUid)
                                    .collect(Collectors.toList()));
                        }
                    } else if (item instanceof Map<?, ?>) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> nested = (Map<String, Object>) item;
                        found.addAll(extractRfidsFromFirebasePayload(nested));
                    }
                }
            }
        }

        return found.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .collect(Collectors.toList());
    }

    private boolean isPossibleUid(String value) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        if (text.length() < 3 || text.length() > 40) {
            return false;
        }
        return text.chars().allMatch(ch -> Character.isLetterOrDigit(ch));
    }

    private char parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return 'P';
        }
        return Character.toUpperCase(status.trim().charAt(0));
    }

    @GetMapping("/percentage")
    public Map<String, Object> getAttendancePercentage(
            @RequestParam String rfidUid,
            @RequestParam String subject
    ) {
        Student student = studentRepository.findByRfidUid(rfidUid);
        if (student == null) throw new StudentNotFoundException("Student not found.");

        long totalClasses = attendanceRepository.countByStudentAndSubject(student, subject);
        if (totalClasses == 0) {
            return Map.of("studentName", student.getName(), "subjectName", subject, "totalClasses", 0, "presentClasses", 0, "attendancePercentage", 0.0);
        }

        long presentClasses = attendanceRepository.countByStudentAndSubjectAndStatus(student, subject, 'P');
        double percentage = (presentClasses * 100.0) / totalClasses;

        return Map.of("studentName", student.getName(), "subjectName", subject, "totalClasses", totalClasses, "presentClasses", presentClasses, "attendancePercentage", percentage);
    }
}
