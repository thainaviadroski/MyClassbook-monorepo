package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.grades.GradesCreateRequest;
import dev.thaina.myclassbook_api.dto.grades.GradesResponse;
import dev.thaina.myclassbook_api.dto.grades.GradesUpdateRequest;
import dev.thaina.myclassbook_api.dto.grades.StudentFinalGradeResponse;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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
        Students student = getStudent(request.studentId());
        Disciplines discipline = getDiscipline(request.disciplineId());

        Grades newGrade = gradesMapper.toEntity(request, student, discipline);
        ensureWithinDisciplineLimits(newGrade);
        enrollIfNeeded(student, discipline);
        Grades grade = gradesRepository.save(newGrade);
        log.info("event=GRADE_CREATED gradeId={} studentId={} disciplineId={}",
                grade.getId(), student.getId(), discipline.getId());
        return gradesMapper.toResponse(grade);
    }

    @Transactional
    public GradesResponse update(Long id, GradesUpdateRequest request) {
        Grades grade = getGrade(id);

        // Moving a grade to another student and/or discipline: the student is enrolled in the target discipline if needed
        if (request.studentId() != null || request.disciplineId() != null) {
            Students student = request.studentId() != null
                    ? getStudent(request.studentId()) : grade.getStudent();
            Disciplines discipline = request.disciplineId() != null
                    ? getDiscipline(request.disciplineId()) : grade.getDiscipline();
            enrollIfNeeded(student, discipline);
            grade.setStudent(student);
            grade.setDiscipline(discipline);
        }

        gradesMapper.updateEntity(grade, request);
        ensureWithinDisciplineLimits(grade);

        // Flush now so constraint violations surface here (mapped to 409) instead of failing at commit
        Grades updated = gradesRepository.saveAndFlush(grade);
        log.info("event=GRADE_UPDATED gradeId={} studentId={} disciplineId={}",
                id, updated.getStudent().getId(), updated.getDiscipline().getId());
        return gradesMapper.toResponse(updated);
    }

    /**
     * Final grade of the students enrolled in a discipline (or of one student, when studentId is given):
     * - exam part: exam score × examGrade / 10; a RECOVERY grade replaces it when higher
     * - academic works part: sum of ASSIGNMENT / PROJECT / PARTICIPATION grades
     * - final grade: exam part + academic works part
     */
    @Transactional(readOnly = true)
    public List<StudentFinalGradeResponse> finalGrades(Long disciplineId, Long studentId) {
        Disciplines discipline = getDiscipline(disciplineId);

        List<Students> students;
        List<Grades> grades;
        if (studentId != null) {
            Students student = getStudent(studentId);
            ensureEnrolled(student, discipline);
            students = List.of(student);
            grades = gradesRepository.findByStudentIdAndDisciplineId(studentId, disciplineId);
        } else {
            students = discipline.getStudents().stream()
                    .sorted(Comparator.comparing(Students::getName, Comparator.nullsLast(String::compareToIgnoreCase)))
                    .toList();
            grades = gradesRepository.findByDisciplineId(disciplineId);
        }

        Map<Long, List<Grades>> gradesByStudent = grades.stream()
                .collect(Collectors.groupingBy(g -> g.getStudent().getId()));

        List<StudentFinalGradeResponse> result = students.stream()
                .map(student -> calculateFinalGrade(discipline, student,
                        gradesByStudent.getOrDefault(student.getId(), List.of())))
                .toList();
        log.info("event=FINAL_GRADES_CALCULATED disciplineId={} studentId={} count={}",
                disciplineId, studentId, result.size());
        return result;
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

    private Students getStudent(Long studentId) {
        return studentsRepository.findById(studentId)
                .orElseThrow(() -> {
                    log.warn("event=STUDENT_NOT_FOUND studentId={}", studentId);
                    return new ResourceNotFoundException("Student not found with id " + studentId);
                });
    }

    private Disciplines getDiscipline(Long disciplineId) {
        return disciplinesRepository.findById(disciplineId)
                .orElseThrow(() -> {
                    log.warn("event=DISCIPLINE_NOT_FOUND disciplineId={}", disciplineId);
                    return new ResourceNotFoundException("Discipline not found with id " + disciplineId);
                });
    }

    /**
     * Validates the grade (already holding its final type and value, on create and on PATCH) against the
     * discipline's grade distribution. Values are compared without rounding.
     * <ul>
     *   <li>EXAM: one per student and discipline; the score (0 to 10, checked by the request) is worth
     *       score × examGrade / 10, so it never exceeds examGrade on its own.</li>
     *   <li>ASSIGNMENT / PROJECT / PARTICIPATION: their sum cannot exceed academicWorksGrade.</li>
     *   <li>EXAM value + academic works cannot exceed finalGrade.</li>
     *   <li>RECOVERY: rule still to be defined; keeps the previous check (on its own it cannot exceed examGrade).</li>
     * </ul>
     * Limits not configured (null) are not checked.
     */
    private void ensureWithinDisciplineLimits(Grades grade) {
        Disciplines discipline = grade.getDiscipline();
        GradeType type = grade.getType();
        Long studentId = grade.getStudent().getId();
        // A new grade has no id yet; -1 excludes nothing
        Long excludeId = grade.getId() != null ? grade.getId() : -1L;

        if (type == GradeType.RECOVERY) {
            ensureRecoveryWithinExamGrade(grade);
            return;
        }

        if (type.isExam() && gradesRepository.existsByStudentIdAndDisciplineIdAndTypeAndIdNot(
                studentId, discipline.getId(), GradeType.EXAM, excludeId)) {
            log.warn("event=GRADE_REJECTED reason=DUPLICATE_EXAM studentId={} disciplineId={}",
                    studentId, discipline.getId());
            throw new BusinessRuleException("Student " + studentId + " already has an EXAM grade in discipline "
                    + discipline.getId() + "; use PATCH /api/v1/grades/{id} to change it");
        }

        BigDecimal otherWorks = gradesRepository.sumGrades(studentId, discipline.getId(),
                GradeType.ACADEMIC_WORK_TYPES, excludeId);
        BigDecimal examValue;
        BigDecimal works;
        if (type.isExam()) {
            examValue = GradeWeights.examValue(grade.getGrade(), discipline);
            works = otherWorks;
        } else {
            BigDecimal examScore = gradesRepository.sumGrades(studentId, discipline.getId(),
                    GradeType.EXAM_TYPES, excludeId);
            examValue = GradeWeights.examValue(examScore, discipline);
            works = otherWorks.add(grade.getGrade());

            BigDecimal worksLimit = discipline.getAcademicWorksGrade();
            if (worksLimit != null && works.compareTo(worksLimit) > 0) {
                log.warn("event=GRADE_REJECTED reason=EXCEEDS_ACADEMIC_WORKS_GRADE studentId={} disciplineId={} type={} works={} limit={}",
                        studentId, discipline.getId(), type, works, worksLimit);
                throw new BusinessRuleException("Grade exceeds the discipline limit: academic works would total "
                        + GradeWeights.round(works) + " but academicWorksGrade is " + worksLimit
                        + "; at most " + floor(worksLimit.subtract(otherWorks)) + " points still fit");
            }
        }

        BigDecimal finalLimit = discipline.getFinalGrade();
        BigDecimal total = examValue.add(works);
        if (finalLimit != null && total.compareTo(finalLimit) > 0) {
            String stillFits = type.isExam()
                    ? "the highest exam score that still fits is "
                        + GradeWeights.maxExamScoreFor(finalLimit.subtract(works), discipline)
                    : "at most " + floor(finalLimit.subtract(examValue).subtract(otherWorks)) + " points still fit";
            log.warn("event=GRADE_REJECTED reason=EXCEEDS_FINAL_GRADE studentId={} disciplineId={} type={} total={} limit={}",
                    studentId, discipline.getId(), type, total, finalLimit);
            throw new BusinessRuleException("Grade exceeds the discipline limit: final grade would be "
                    + GradeWeights.round(total) + " but finalGrade is " + finalLimit + "; " + stillFits);
        }
    }

    // RECOVERY replaces the exam part in the final grade, so on its own it cannot exceed examGrade
    private void ensureRecoveryWithinExamGrade(Grades grade) {
        BigDecimal limit = grade.getDiscipline().getExamGrade();
        if (limit != null && grade.getGrade().compareTo(limit) > 0) {
            log.warn("event=GRADE_REJECTED reason=EXCEEDS_EXAM_GRADE studentId={} disciplineId={} type=RECOVERY grade={} limit={}",
                    grade.getStudent().getId(), grade.getDiscipline().getId(), grade.getGrade(), limit);
            throw new BusinessRuleException("Grade exceeds the discipline limit: RECOVERY grade is "
                    + grade.getGrade() + " but examGrade is " + limit);
        }
    }

    // Room left shown in error messages: rounded down so the value informed is always accepted
    private static BigDecimal floor(BigDecimal value) {
        return value.max(BigDecimal.ZERO).setScale(2, RoundingMode.DOWN);
    }

    private StudentFinalGradeResponse calculateFinalGrade(Disciplines discipline, Students student,
                                                          List<Grades> grades) {
        boolean hasExam = grades.stream().anyMatch(g -> g.getType().isExam());
        BigDecimal examScore = sumOf(grades, GradeType.EXAM_TYPES);
        BigDecimal worksSum = sumOf(grades, GradeType.ACADEMIC_WORK_TYPES);

        // The caps never apply to grades validated by ensureWithinDisciplineLimits; they keep the result
        // inside the distribution for RECOVERY grades and for disciplines without limits configured
        BigDecimal exam = cap(GradeWeights.examValue(examScore, discipline), discipline.getExamGrade());
        BigDecimal bestRecovery = grades.stream()
                .filter(g -> g.getType() == GradeType.RECOVERY)
                .map(Grades::getGrade)
                .max(Comparator.naturalOrder())
                .orElse(null);
        if (bestRecovery != null) {
            exam = exam.max(cap(bestRecovery, discipline.getExamGrade()));
        }

        BigDecimal works = cap(worksSum, discipline.getAcademicWorksGrade());
        BigDecimal finalGrade = cap(exam.add(works), discipline.getFinalGrade());

        return new StudentFinalGradeResponse(
                student.getId(),
                student.getName(),
                discipline.getId(),
                discipline.getDiscipline(),
                hasExam ? scale(examScore) : null,
                scale(exam),
                discipline.getExamGrade(),
                scale(works),
                discipline.getAcademicWorksGrade(),
                scale(finalGrade),
                discipline.getFinalGrade()
        );
    }

    private static BigDecimal sumOf(List<Grades> grades, Set<GradeType> types) {
        return grades.stream()
                .filter(g -> types.contains(g.getType()))
                .map(Grades::getGrade)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // Limits not configured (null) mean no cap
    private static BigDecimal cap(BigDecimal value, BigDecimal limit) {
        return limit == null ? value : value.min(limit);
    }

    private static BigDecimal scale(BigDecimal value) {
        return GradeWeights.round(value);
    }

    /**
     * A grade belongs to a student within a discipline, and the database requires that pair to exist in
     * disciplines_students (fk_grades_enrollment). Giving a grade enrolls the student automatically when needed.
     * The flush writes the join-table row before the grade INSERT, since Hibernate would otherwise insert
     * the grade first and violate the foreign key.
     */
    private void enrollIfNeeded(Students student, Disciplines discipline) {
        if (disciplinesRepository.existsByIdAndStudentsId(discipline.getId(), student.getId())) {
            return;
        }
        discipline.getStudents().add(student);
        disciplinesRepository.saveAndFlush(discipline);
        log.info("event=STUDENT_ENROLLED reason=GRADE_GIVEN disciplineId={} studentId={}",
                discipline.getId(), student.getId());
    }

    // Final grades are only calculated for students enrolled in the discipline
    private void ensureEnrolled(Students student, Disciplines discipline) {
        if (!disciplinesRepository.existsByIdAndStudentsId(discipline.getId(), student.getId())) {
            log.warn("event=GRADE_REJECTED reason=STUDENT_NOT_ENROLLED studentId={} disciplineId={}",
                    student.getId(), discipline.getId());
            throw new BusinessRuleException("Student " + student.getId()
                    + " is not enrolled in discipline " + discipline.getId());
        }
    }
}
