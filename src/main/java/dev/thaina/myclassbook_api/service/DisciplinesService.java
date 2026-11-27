package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.dto.students.StudentsResponse;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.exceptions.BusinessRuleException;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.DisciplinesMapper;
import dev.thaina.myclassbook_api.mappers.StudentsMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.GradesRepository;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import dev.thaina.myclassbook_api.specifications.DisciplinesSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DisciplinesService {

    private static final Logger log = LoggerFactory.getLogger(DisciplinesService.class);

    private final DisciplinesRepository disciplinesRepository;
    private final DisciplinesMapper disciplinesMapper;
    private final CoursesRepository coursesRepository;
    private final StudentsRepository studentsRepository;
    private final StudentsMapper studentsMapper;
    private final GradesRepository gradesRepository;

    public DisciplinesService(DisciplinesRepository disciplinesRepository, DisciplinesMapper disciplinesMapper,
                              CoursesRepository coursesRepository, StudentsRepository studentsRepository,
                              StudentsMapper studentsMapper, GradesRepository gradesRepository) {
        this.disciplinesRepository = disciplinesRepository;
        this.disciplinesMapper = disciplinesMapper;
        this.coursesRepository = coursesRepository;
        this.studentsRepository = studentsRepository;
        this.studentsMapper = studentsMapper;
        this.gradesRepository = gradesRepository;
    }

    @Transactional(readOnly = true)
    public List<DisciplinesResponse> findAll(String discipline, String academicTerm, Long courseId) {
        List<DisciplinesResponse> disciplines = disciplinesRepository
                .findAll(DisciplinesSpecifications.withFilters(discipline, academicTerm, courseId))
                .stream()
                .map(disciplinesMapper::toResponse)
                .toList();
        log.info("event=DISCIPLINES_LISTED count={} courseId={} filteredByName={} filteredByTerm={}",
                disciplines.size(), courseId, discipline != null, academicTerm != null);
        return disciplines;
    }

    @Transactional(readOnly = true)
    public DisciplinesResponse findById(Long id) {
        DisciplinesResponse discipline = disciplinesMapper.toResponse(getDiscipline(id));
        log.info("event=DISCIPLINE_VIEWED disciplineId={}", id);
        return discipline;
    }

    @Transactional
    public DisciplinesResponse create(DisciplinesCreateRequest request) {
        Disciplines newDiscipline = disciplinesMapper.toEntity(request, getCourse(request.courseId()));
        validateGradeLimits(newDiscipline);
        Disciplines discipline = disciplinesRepository.save(newDiscipline);
        log.info("event=DISCIPLINE_CREATED disciplineId={} courseId={}", discipline.getId(), request.courseId());
        return disciplinesMapper.toResponse(discipline);
    }

    @Transactional
    public DisciplinesResponse update(Long id, DisciplinesUpdateRequest request) {
        Disciplines discipline = getDiscipline(id);
        disciplinesMapper.updateEntity(discipline, request);
        if (request.courseId() != null) {
            discipline.setCourse(getCourse(request.courseId()));
        }
        validateGradeLimits(discipline);
        if (request.finalGrade() != null || request.examGrade() != null || request.academicWorksGrade() != null) {
            ensureGradesWithinNewLimits(discipline);
        }

        // Flush now so constraint violations surface here (mapped to 409) instead of failing at commit
        Disciplines updated = disciplinesRepository.saveAndFlush(discipline);
        log.info("event=DISCIPLINE_UPDATED disciplineId={} newCourseId={} finalGrade={} examGrade={} academicWorksGrade={}",
                id, request.courseId(), updated.getFinalGrade(), updated.getExamGrade(), updated.getAcademicWorksGrade());
        return disciplinesMapper.toResponse(updated);
    }

    // examGrade + academicWorksGrade cannot exceed the discipline's maximum finalGrade
    private void validateGradeLimits(Disciplines discipline) {
        BigDecimal finalGrade = discipline.getFinalGrade();
        BigDecimal examGrade = discipline.getExamGrade();
        BigDecimal academicWorksGrade = discipline.getAcademicWorksGrade();
        if (finalGrade == null || examGrade == null || academicWorksGrade == null) {
            return;
        }
        if (examGrade.add(academicWorksGrade).compareTo(finalGrade) > 0) {
            log.warn("event=DISCIPLINE_REJECTED reason=GRADE_LIMITS_EXCEED_FINAL disciplineId={} finalGrade={} examGrade={} academicWorksGrade={}",
                    discipline.getId(), finalGrade, examGrade, academicWorksGrade);
            throw new BusinessRuleException("examGrade (" + examGrade + ") + academicWorksGrade ("
                    + academicWorksGrade + ") cannot exceed finalGrade (" + finalGrade + ")");
        }
    }

    /**
     * Changing the grade distribution cannot leave a student's grades out of it: the academic works sum must stay
     * within academicWorksGrade and the exam value (score × examGrade / 10) + works within finalGrade.
     * The exam value is calculated from the stored score, so a new examGrade applies without migrating grades.
     * RECOVERY grades are not considered (rule still to be defined).
     */
    private void ensureGradesWithinNewLimits(Disciplines discipline) {
        BigDecimal worksLimit = discipline.getAcademicWorksGrade();
        BigDecimal finalLimit = discipline.getFinalGrade();
        if (worksLimit == null && finalLimit == null) {
            return;
        }

        Map<Long, List<Grades>> gradesByStudent = gradesRepository.findByDisciplineId(discipline.getId()).stream()
                .collect(Collectors.groupingBy(g -> g.getStudent().getId()));

        long students = 0;
        long aboveWorks = 0;
        long aboveFinal = 0;
        for (List<Grades> grades : gradesByStudent.values()) {
            BigDecimal examScore = sumOf(grades, GradeType.EXAM);
            BigDecimal works = grades.stream()
                    .filter(g -> g.getType().isAcademicWork())
                    .map(Grades::getGrade)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal total = GradeWeights.examValue(examScore, discipline).add(works);
            boolean worksExceeded = worksLimit != null && works.compareTo(worksLimit) > 0;
            boolean finalExceeded = finalLimit != null && total.compareTo(finalLimit) > 0;
            if (worksExceeded) {
                aboveWorks++;
            }
            if (finalExceeded) {
                aboveFinal++;
            }
            if (worksExceeded || finalExceeded) {
                students++;
            }
        }

        if (students > 0) {
            log.warn("event=DISCIPLINE_REJECTED reason=GRADES_EXCEED_NEW_LIMITS disciplineId={} students={} aboveAcademicWorksGrade={} aboveFinalGrade={}",
                    discipline.getId(), students, aboveWorks, aboveFinal);
            throw new BusinessRuleException("The new grade distribution would leave " + students
                    + " student(s) out of the limits (" + aboveWorks + " above academicWorksGrade "
                    + worksLimit + ", " + aboveFinal + " above finalGrade " + finalLimit + ")");
        }
    }

    private static BigDecimal sumOf(List<Grades> grades, GradeType type) {
        return grades.stream()
                .filter(g -> g.getType() == type)
                .map(Grades::getGrade)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Transactional
    public void delete(Long id) {
        disciplinesRepository.delete(getDiscipline(id));
        log.info("event=DISCIPLINE_DELETED disciplineId={}", id);
    }

    // Students enrolled in the discipline (giving a grade enrolls the student automatically)
    @Transactional(readOnly = true)
    public List<StudentsResponse> findStudents(Long id) {
        List<StudentsResponse> students = getDiscipline(id).getStudents().stream()
                .sorted(Comparator.comparing(Students::getName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(studentsMapper::toResponse)
                .toList();
        log.info("event=DISCIPLINE_STUDENTS_LISTED disciplineId={} count={}", id, students.size());
        return students;
    }

    // Enrolls a student in the discipline (disciplines_students); enrolling twice is a no-op
    @Transactional
    public StudentsResponse enrollStudent(Long id, Long studentId) {
        Disciplines discipline = getDiscipline(id);
        Students student = getStudent(studentId);
        boolean added = discipline.getStudents().add(student);
        log.info("event=STUDENT_ENROLLED disciplineId={} studentId={} alreadyEnrolled={}", id, studentId, !added);
        return studentsMapper.toResponse(student);
    }

    // Removes the enrollment; the student's grades in this discipline are deleted with it (fk_grades_enrollment cascade)
    @Transactional
    public void unenrollStudent(Long id, Long studentId) {
        Disciplines discipline = getDiscipline(id);
        Students student = getStudent(studentId);
        if (!discipline.getStudents().remove(student)) {
            log.warn("event=STUDENT_NOT_ENROLLED disciplineId={} studentId={}", id, studentId);
            throw new ResourceNotFoundException("Student " + studentId + " is not enrolled in discipline " + id);
        }
        log.info("event=STUDENT_UNENROLLED disciplineId={} studentId={}", id, studentId);
    }

    private Students getStudent(Long id) {
        return studentsRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("event=STUDENT_NOT_FOUND studentId={}", id);
                    return new ResourceNotFoundException("Student not found with id " + id);
                });
    }

    private Disciplines getDiscipline(Long id) {
        return disciplinesRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("event=DISCIPLINE_NOT_FOUND disciplineId={}", id);
                    return new ResourceNotFoundException("Discipline not found with id " + id);
                });
    }

    private Courses getCourse(Long id) {
        return coursesRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("event=COURSE_NOT_FOUND courseId={}", id);
                    return new ResourceNotFoundException("Course not found with id " + id);
                });
    }
}
