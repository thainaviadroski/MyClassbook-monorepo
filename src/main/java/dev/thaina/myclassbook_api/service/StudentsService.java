package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.students.StudentsCreateRequest;
import dev.thaina.myclassbook_api.dto.students.StudentsResponse;
import dev.thaina.myclassbook_api.dto.students.StudentsUpdateRequest;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.exceptions.InvalidFileException;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.StudentsMapper;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StudentsService {

    private static final Logger log = LoggerFactory.getLogger(StudentsService.class);

    private final StudentsRepository studentsRepository;
    private final StudentsMapper studentsMapper;
    private final DisciplinesRepository disciplinesRepository;

    public StudentsService(StudentsRepository studentsRepository, StudentsMapper studentsMapper,
                           DisciplinesRepository disciplinesRepository) {
        this.studentsRepository = studentsRepository;
        this.studentsMapper = studentsMapper;
        this.disciplinesRepository = disciplinesRepository;
    }

    @Transactional(readOnly = true)
    public List<StudentsResponse> findAll() {
        List<StudentsResponse> students = studentsRepository.findAll()
                .stream()
                .map(studentsMapper::toResponse)
                .toList();
        log.info("event=STUDENTS_LISTED count={}", students.size());
        return students;
    }

    @Transactional(readOnly = true)
    public StudentsResponse findById(Long id) {
        StudentsResponse student = studentsMapper.toResponse(getStudent(id));
        log.info("event=STUDENT_VIEWED studentId={}", id);
        return student;
    }

    @Transactional
    public StudentsResponse create(StudentsCreateRequest request) {
        disciplinesRepository.lockAcademicWrites();
        Students student = studentsRepository.save(studentsMapper.toEntity(request));
        log.info("event=STUDENT_CREATED studentId={}", student.getId());
        return studentsMapper.toResponse(student);
    }

    @Transactional
    public List<StudentsResponse> importCsv(Long disciplineId, MultipartFile file) {
        disciplinesRepository.lockAcademicWrites();
        log.info("event=STUDENTS_IMPORT_STARTED disciplineId={} fileSizeBytes={}",
                disciplineId, file == null ? 0 : file.getSize());
        Disciplines discipline = disciplinesRepository.findById(disciplineId)
                .orElseThrow(() -> {
                    log.warn("event=DISCIPLINE_NOT_FOUND disciplineId={}", disciplineId);
                    return new ResourceNotFoundException("Discipline not found with id " + disciplineId);
                });

        Map<String, String> namesByRa;
        try {
            namesByRa = readCsv(file);
        } catch (InvalidFileException ex) {
            log.warn("event=STUDENTS_IMPORT_REJECTED disciplineId={} reason=\"{}\"", disciplineId, ex.getMessage());
            throw ex;
        }
        List<Students> students = saveStudents(discipline, namesByRa);

        return students.stream()
                .map(studentsMapper::toResponse)
                .toList();
    }

    private Map<String, String> readCsv(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("CSV file is empty");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || !filename.toLowerCase().endsWith(".csv")) {
            throw new InvalidFileException("File must have .csv extension");
        }

        Map<String, String> namesByRa = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (lineNumber == 1) {
                    line = line.replace("\uFEFF", "");
                }
                if (line.isBlank()) {
                    continue;
                }

                String[] columns = line.split("[,;]", -1);
                if (columns.length != 2) {
                    throw new InvalidFileException("Line " + lineNumber + ": expected 2 columns (ra, name)");
                }
                String ra = unquote(columns[0]);
                String name = unquote(columns[1]);

                if (lineNumber == 1 && ra.equalsIgnoreCase("ra") && name.equalsIgnoreCase("name")) {
                    continue;
                }
                validateRow(lineNumber, ra, name);
                namesByRa.putIfAbsent(ra, name);
            }
        } catch (IOException ex) {
            throw new InvalidFileException("Could not read CSV file", ex);
        }

        if (namesByRa.isEmpty()) {
            throw new InvalidFileException("CSV file has no students");
        }
        return namesByRa;
    }

    private List<Students> saveStudents(Disciplines discipline, Map<String, String> namesByRa) {
        Map<String, Students> studentsByRa = new LinkedHashMap<>();
        for (Students existing : studentsRepository.findByRaIn(namesByRa.keySet())) {
            studentsByRa.putIfAbsent(existing.getRa(), existing);
        }

        List<Students> newStudents = new ArrayList<>();
        namesByRa.forEach((ra, name) -> {
            if (!studentsByRa.containsKey(ra)) {
                newStudents.add(studentsMapper.toEntity(new StudentsCreateRequest(name, ra)));
            }
        });
        int reusedCount = studentsByRa.size();
        studentsRepository.saveAll(newStudents)
                .forEach(saved -> studentsByRa.put(saved.getRa(), saved));

        List<Students> students = namesByRa.keySet().stream()
                .map(studentsByRa::get)
                .toList();
        discipline.getStudents().addAll(students);
        log.info("event=STUDENTS_IMPORTED disciplineId={} total={} created={} reused={}",
                discipline.getId(), students.size(), newStudents.size(), reusedCount);
        return students;
    }

    @Transactional
    public StudentsResponse update(Long id, StudentsUpdateRequest request) {
        disciplinesRepository.lockAcademicWrites();
        Students student = getStudent(id);
        studentsMapper.updateEntity(student, request);
        log.info("event=STUDENT_UPDATED studentId={}", id);
        return studentsMapper.toResponse(student);
    }

    @Transactional
    public void delete(Long id) {
        disciplinesRepository.lockAcademicWrites();
        studentsRepository.delete(getStudent(id));
        log.info("event=STUDENT_DELETED studentId={}", id);
    }

    private void validateRow(int lineNumber, String ra, String name) {
        if (ra.isEmpty() || name.isEmpty()) {
            throw new InvalidFileException("Line " + lineNumber + ": ra and name are required");
        }
        if (ra.length() > 20) {
            throw new InvalidFileException("Line " + lineNumber + ": ra must have at most 20 characters");
        }
        if (name.length() > 255) {
            throw new InvalidFileException("Line " + lineNumber + ": name must have at most 255 characters");
        }
    }

    private String unquote(String value) {
        String trimmed = value.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).replace("\"\"", "\"").trim();
        }
        return trimmed;
    }

    private Students getStudent(Long id) {
        return studentsRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("event=STUDENT_NOT_FOUND studentId={}", id);
                    return new ResourceNotFoundException("Student not found with id " + id);
                });
    }
}
