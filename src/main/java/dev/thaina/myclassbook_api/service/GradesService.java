package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.grades.GradesCreateRequest;
import dev.thaina.myclassbook_api.dto.grades.GradesResponse;
import dev.thaina.myclassbook_api.dto.grades.GradesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.exceptions.BusinessRuleException;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.GradesMapper;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.GradesRepository;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class GradesService {

    private static final Logger log = LoggerFactory.getLogger(GradesService.class);

    private final GradesRepository gradesRepository;
    private final GradesMapper gradesMapper;
    private final StudentsRepository studentsRepository;
    private final DisciplinesRepository disciplinesRepository;

    public GradesService(GradesRepository gradesRepository, GradesMapper gradesMapper,
                        StudentsRepository studentsRepository, DisciplinesRepository disciplinesRepository) {
        this.gradesRepository = gradesRepository;
        this.gradesMapper = gradesMapper;
        this.studentsRepository = studentsRepository;
        this.disciplinesRepository = disciplinesRepository;
    }

    @Transactional(readOnly = true)
    public List<GradesResponse> findAll(Long studentId, Long disciplineId) {
        List<Grades> grades;
        if (studentId != null && disciplineId != null) {
            grades = gradesRepository.findByStudentIdAndDisciplineId(studentId, disciplineId);
        } else if (studentId != null) {
            grades = gradesRepository.findByStudentId(studentId);
        } else if (disciplineId != null) {
            grades = gradesRepository.findByDisciplineId(disciplineId);
        } else {
            grades = gradesRepository.findAll();
        }
        log.info("event=GRADES_LISTED studentId={} disciplineId={} count={}", studentId, disciplineId, grades.size());
        return grades.stream()
                .map(gradesMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public GradesResponse findById(Long id) {
        GradesResponse grade = gradesMapper.toResponse(getGrade(id));
        log.info("event=GRADE_VIEWED gradeId={}", id);
        return grade;
    }

    @Transactional
    public GradesResponse create(GradesCreateRequest request) {
        Students student = studentsRepository.findById(request.studentId())
                .orElseThrow(() -> {
                    log.warn("event=STUDENT_NOT_FOUND studentId={}", request.studentId());
                    return new ResourceNotFoundException("Student not found with id " + request.studentId());
                });
        Disciplines discipline = disciplinesRepository.findById(request.disciplineId())
                .orElseThrow(() -> {
                    log.warn("event=DISCIPLINE_NOT_FOUND disciplineId={}", request.disciplineId());
                    return new ResourceNotFoundException("Discipline not found with id " + request.disciplineId());
                });

        // A grade can only be given to a student enrolled in the discipline (disciplines_students)
        if (!disciplinesRepository.existsByIdAndStudentsId(discipline.getId(), student.getId())) {
            log.warn("event=GRADE_REJECTED reason=STUDENT_NOT_ENROLLED studentId={} disciplineId={}",
                    student.getId(), discipline.getId());
            throw new BusinessRuleException("Student " + student.getId()
                    + " is not enrolled in discipline " + discipline.getId());
        }

        Grades grade = gradesRepository.save(gradesMapper.toEntity(request, student, discipline));
        log.info("event=GRADE_CREATED gradeId={} studentId={} disciplineId={}",
                grade.getId(), student.getId(), discipline.getId());
        return gradesMapper.toResponse(grade);
    }

    @Transactional
    public GradesResponse update(Long id, GradesUpdateRequest request) {
        Grades grade = getGrade(id);
        gradesMapper.updateEntity(grade, request);
        log.info("event=GRADE_UPDATED gradeId={}", id);
        return gradesMapper.toResponse(grade);
    }

    @Transactional
    public void delete(Long id) {
        gradesRepository.delete(getGrade(id));
        log.info("event=GRADE_DELETED gradeId={}", id);
    }

    private Grades getGrade(Long id) {
        return gradesRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("event=GRADE_NOT_FOUND gradeId={}", id);
                    return new ResourceNotFoundException("Grade not found with id " + id);
                });
    }
}
