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
import java.util.*;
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

    // =========================
    // RFID DEFAULT
    // =========================
    @PostMapping
    public Attendance markAttendanceRfidDefault(
            @RequestParam Map<String, String> params,
            @RequestBody(required = false) Map<String, Object> data
    ) {
        String rfidUid = firstString(params, "rfidUid");
        String subject = firstString(params, "subject");

        if (rfidUid == null || subject == null) {
            throw new IllegalArgumentException("rfidUid and subject required");
        }

        return saveOrUpdateAttendance(getStudentByRfid(rfidUid), subject, 'P', false);
    }

    // =========================
    // TEACHER SCAN
    // =========================
    @PostMapping("/teacher-scan")
    public Map<String, Object> teacherScanAttendance(@RequestBody Map<String, Object> payload) {

        List<String> rfids = extractRfidsFromFirebasePayload(payload);

        if (rfids.isEmpty()) {
            throw new IllegalArgumentException("No RFID found");
        }

        List<Student> students = rfids.stream()
                .map(this::getStudentByRfid)
                .collect(Collectors.toList());

        int present = 0;

        for (Student s : students) {
            saveOrUpdateAttendance(s, "Subject", 'P', false);
            present++;
        }

        return Map.of(
                "presentCount", present,
                "rfids", rfids
        );
    }

    // =========================
    // SAVE OR UPDATE
    // =========================
    private Attendance saveOrUpdateAttendance(Student student, String subject, char status, boolean isAdmin) {
        LocalDate today = LocalDate.now();

        List<Attendance> existing = attendanceRepository.findByStudentAndSubject(student, subject);

        Attendance record = existing.stream()
                .filter(a -> a.getDate().equals(today))
                .findFirst()
                .orElse(new Attendance());

        record.setStudent(student);
        record.setSubject(subject);
        record.setDate(today);
        record.setStatus(status);
        record.setTimestamp(LocalDateTime.now());

        return attendanceRepository.save(record);
    }

    // =========================
    // STUDENT BY RFID
    // =========================
    private Student getStudentByRfid(String rfidUid) {
        Student student = studentRepository.findByRfidUid(rfidUid.trim());
        if (student == null) {
            throw new StudentNotFoundException("Student not found: " + rfidUid);
        }
        return student;
    }

    // =========================
    // UTILS
    // =========================
    private String firstString(Map<?, ?> data, String key) {
        if (data == null) return null;
        Object val = data.get(key);
        if (val instanceof String) return ((String) val).trim();
        return null;
    }

    // =========================
    // FIXED METHOD (ONLY ONE)
    // =========================
    private List<String> extractRfidsFromFirebasePayload(Map<String, Object> payload) {
        List<String> found = new ArrayList<>();
        if (payload == null) return List.of();

        for (Map.Entry<String, Object> entry : payload.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();

            if (isPossibleUid(key)) {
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
            }
        }

        return found.stream()
                .distinct()
                .collect(Collectors.toList());
    }

    // =========================
    // FIXED METHOD (ONLY ONE)
    // =========================
    private boolean isPossibleUid(String value) {
        if (value == null) return false;
        String text = value.trim();
        if (text.length() < 3 || text.length() > 40) return false;
        return text.chars().allMatch(Character::isLetterOrDigit);
    }
}