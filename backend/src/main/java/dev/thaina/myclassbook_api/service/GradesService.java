package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.grades.GradesCreateRequest;
import dev.thaina.myclassbook_api.dto.grades.GradesResponse;
import dev.thaina.myclassbook_api.dto.grades.GradesUpdateRequest;
import dev.thaina.myclassbook_api.dto.grades.PeriodFinalGradeResponse;
import dev.thaina.myclassbook_api.dto.grades.StudentFinalGradeResponse;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.GradeComposition;
import dev.thaina.myclassbook_api.entities.GradeDistributions;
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
import java.util.Objects;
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
        disciplinesRepository.lockAcademicWrites();
        Students student = getStudent(request.studentId());
        Disciplines discipline = getDiscipline(request.disciplineId());

        Grades newGrade = gradesMapper.toEntity(request, student, discipline);
        ensureValidPeriod(newGrade);
        ensureValidFormula(newGrade);
        ensureValidComposition(newGrade, request.grade() != null);
        ensureWithinDisciplineLimits(newGrade);
        enrollIfNeeded(student, discipline);
        Grades grade = gradesRepository.save(newGrade);
        log.info("event=GRADE_CREATED gradeId={} studentId={} disciplineId={} period={}",
                grade.getId(), student.getId(), discipline.getId(), grade.getPeriod());
        return gradesMapper.toResponse(grade);
    }

    @Transactional
    public GradesResponse update(Long id, GradesUpdateRequest request) {
        disciplinesRepository.lockAcademicWrites();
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
        // A grade turned into RECOVERY leaves its period for the extra recovery period
        if (grade.getType().isRecovery() && request.period() == null) {
            grade.setPeriod(null);
        }
        // Likewise, a grade turned into EXAM or RECOVERY drops its formula, unless the request sends a new one
        if (!grade.getType().isAcademicWork() && request.formula() == null) {
            grade.setFormula(null);
        }
        // ...and its composition (written part + presentation), unless the request sends one
        if (!grade.getType().isAcademicWork() && request.composition() == null) {
            grade.setComposition(null);
        }
        // Checked before any query, so an invalid period or formula never reaches the database through an auto flush
        ensureValidPeriod(grade);
        ensureValidFormula(grade);
        ensureValidComposition(grade, request.grade() != null);
        ensureWithinDisciplineLimits(grade);

        // Flush now so constraint violations surface here (mapped to 409) instead of failing at commit
        Grades updated = gradesRepository.saveAndFlush(grade);
        log.info("event=GRADE_UPDATED gradeId={} studentId={} disciplineId={} period={}",
                id, updated.getStudent().getId(), updated.getDiscipline().getId(), updated.getPeriod());
        return gradesMapper.toResponse(updated);
    }

    /**
     * Final grade of the students enrolled in a discipline (or of one student, when studentId is given):
     * the grade of each period, their average and, when the average is below 7, the extra recovery period.
     * See {@link FinalGradeCalculator}.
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
                .map(student -> toFinalGradeResponse(discipline, student,
                        FinalGradeCalculator.calculate(discipline,
                                gradesByStudent.getOrDefault(student.getId(), List.of()))))
                .toList();
        log.info("event=FINAL_GRADES_CALCULATED disciplineId={} studentId={} count={}",
                disciplineId, studentId, result.size());
        return result;
    }

    @Transactional
    public void delete(Long id) {
        disciplinesRepository.lockAcademicWrites();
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
     * RECOVERY belongs to the extra recovery period and has no period; every other type needs a period
     * that exists in the discipline's grade distribution.
     */
    private void ensureValidPeriod(Grades grade) {
        Disciplines discipline = grade.getDiscipline();
        GradeType type = grade.getType();
        Integer period = grade.getPeriod();

        if (type.isRecovery()) {
            if (period != null) {
                rejectPeriod(grade, "RECOVERY_WITH_PERIOD", "RECOVERY grades belong to the extra recovery period "
                        + "and take no period");
            }
            return;
        }
        if (period == null) {
            rejectPeriod(grade, "PERIOD_REQUIRED", "period is required for " + type + " grades ("
                    + describePeriods(discipline) + ")");
        }
        if (discipline.distributionFor(period).isEmpty()) {
            rejectPeriod(grade, "PERIOD_NOT_IN_DISTRIBUTION", "Discipline " + discipline.getId()
                    + " has no period " + period + " (" + describePeriods(discipline) + ")");
        }
    }

    /**
     * A custom formula is optional and only for academic works (ASSIGNMENT / PROJECT / PARTICIPATION); its syntax,
     * variables and functions are checked here (see {@link GradeFormula}). Its result is checked against the
     * period limits by {@link #ensureWithinDisciplineLimits(Grades)}.
     */
    private void ensureValidFormula(Grades grade) {
        String formula = grade.getFormula();
        if (formula == null) {
            return;
        }
        if (!grade.getType().isAcademicWork()) {
            log.warn("event=GRADE_REJECTED reason=FORMULA_NOT_ALLOWED studentId={} disciplineId={} type={}",
                    grade.getStudent().getId(), grade.getDiscipline().getId(), grade.getType());
            throw new BusinessRuleException("Only academic works (" + GradeType.ACADEMIC_WORK_TYPES
                    + ") take a formula; " + grade.getType() + " grades are calculated by the discipline rules");
        }
        try {
            GradeFormula.parse(formula);
        } catch (GradeFormula.InvalidFormulaException e) {
            log.warn("event=GRADE_REJECTED reason=INVALID_FORMULA studentId={} disciplineId={} formula={}",
                    grade.getStudent().getId(), grade.getDiscipline().getId(), formula);
            throw e;
        }
    }

    /**
     * A composition (written part + presentation, see {@link WorkGradeCalculator}) is optional and only for academic
     * works. The grade's value comes either from the request or from the composition, never both: with a composition,
     * grade is calculated here (0 to 10, 2 decimals), before the period limits are checked against it, and the
     * custom formula, if any, applies to that value.
     *
     * @param gradeSent whether the request itself sent a grade value
     */
    private void ensureValidComposition(Grades grade, boolean gradeSent) {
        GradeComposition composition = grade.getComposition();
        if (composition == null) {
            if (grade.getGrade() == null) {
                rejectComposition(grade, "GRADE_REQUIRED", "grade is required unless a composition "
                        + "(written part + presentation) is sent");
            }
            return;
        }
        if (!grade.getType().isAcademicWork()) {
            rejectComposition(grade, "COMPOSITION_NOT_ALLOWED", "Only academic works ("
                    + GradeType.ACADEMIC_WORK_TYPES + ") take a composition; " + grade.getType()
                    + " grades are calculated by the discipline rules");
        }
        if (gradeSent) {
            rejectComposition(grade, "GRADE_WITH_COMPOSITION", "grade is calculated from the composition "
                    + "(written part + presentation) and cannot be sent with it; change the composition instead");
        }
        try {
            grade.setGrade(WorkGradeCalculator.calculate(GradesMapper.toCalculatorInput(composition)).finalScore());
        } catch (WorkGradeCalculator.InvalidWorkGradeException e) {
            log.warn("event=GRADE_REJECTED reason=INVALID_COMPOSITION studentId={} disciplineId={} detail={}",
                    grade.getStudent().getId(), grade.getDiscipline().getId(), e.getMessage());
            throw e;
        }
    }

    private void rejectComposition(Grades grade, String reason, String message) {
        log.warn("event=GRADE_REJECTED reason={} studentId={} disciplineId={} type={}",
                reason, grade.getStudent().getId(), grade.getDiscipline().getId(), grade.getType());
        throw new BusinessRuleException(message);
    }

    private void rejectPeriod(Grades grade, String reason, String message) {
        log.warn("event=GRADE_REJECTED reason={} studentId={} disciplineId={} type={} period={}",
                reason, grade.getStudent().getId(), grade.getDiscipline().getId(), grade.getType(), grade.getPeriod());
        throw new BusinessRuleException(message);
    }

    private static String describePeriods(Disciplines discipline) {
        List<GradeDistributions> distributions = discipline.getGradeDistributions();
        if (distributions.isEmpty()) {
            return "the discipline has no grade distribution";
        }
        return distributions.getFirst().getPeriodType() + " periods: "
                + distributions.stream().map(d -> String.valueOf(d.getPeriod())).collect(Collectors.joining(", "));
    }

    /**
     * Validates the grade (already holding its final type, period and value, on create and on PATCH) against
     * the grade distribution of its period. Values are compared without rounding.
     * <ul>
     *   <li>EXAM: one per student, discipline and period; the score (0 to 10, checked by the request) is worth
     *       score × examGrade / 10, so it never exceeds examGrade.</li>
     *   <li>ASSIGNMENT / PROJECT / PARTICIPATION: their points in the period (each one through its custom formula,
     *       when it has one) cannot exceed academicWorksGrade, and a formula cannot give a negative value.</li>
     *   <li>Since examGrade + academicWorksGrade ≤ finalGrade, a period grade within both never exceeds finalGrade.</li>
     *   <li>RECOVERY: see {@link #ensureRecoveryAllowed(Grades)}.</li>
     * </ul>
     */
    private void ensureWithinDisciplineLimits(Grades grade) {
        if (grade.getType().isRecovery()) {
            ensureRecoveryAllowed(grade);
            return;
        }

        Disciplines discipline = grade.getDiscipline();
        GradeType type = grade.getType();
        Integer period = grade.getPeriod();
        Long studentId = grade.getStudent().getId();
        // A new grade has no id yet; -1 excludes nothing
        Long excludeId = grade.getId() != null ? grade.getId() : -1L;
        GradeDistributions distribution = discipline.distributionFor(period).orElseThrow();

        if (type.isExam()) {
            if (gradesRepository.existsByStudentIdAndDisciplineIdAndPeriodAndTypeAndIdNot(
                    studentId, discipline.getId(), period, GradeType.EXAM, excludeId)) {
                log.warn("event=GRADE_REJECTED reason=DUPLICATE_EXAM studentId={} disciplineId={} period={}",
                        studentId, discipline.getId(), period);
                throw new BusinessRuleException("Student " + studentId + " already has an EXAM grade in period "
                        + period + " of discipline " + discipline.getId() + "; use PATCH /api/v1/grades/{id} to change it");
            }
            return;
        }

        BigDecimal value = GradeWeights.academicWorkValue(grade, distribution);
        if (value.signum() < 0) {
            log.warn("event=GRADE_REJECTED reason=NEGATIVE_FORMULA_RESULT studentId={} disciplineId={} period={} type={} value={}",
                    studentId, discipline.getId(), period, type, value);
            throw new BusinessRuleException("Formula '" + grade.getFormula() + "' gives " + GradeWeights.round(value)
                    + " for grade " + grade.getGrade() + "; an academic work cannot be worth less than 0");
        }

        // Points of the student's other works in the period (custom formulas applied); the grade being edited is
        // left out by id, since the query may return the managed instance with its new values
        List<Grades> otherWorkGrades = gradesRepository.findByStudentIdAndDisciplineId(studentId, discipline.getId())
                .stream()
                .filter(g -> g != grade && !Objects.equals(g.getId(), excludeId))
                .filter(g -> Objects.equals(g.getPeriod(), period))
                .toList();
        BigDecimal otherWorks = FinalGradeCalculator.worksOf(otherWorkGrades, distribution);
        BigDecimal works = otherWorks.add(value);
        BigDecimal worksLimit = distribution.getAcademicWorksGrade();
        if (works.compareTo(worksLimit) > 0) {
            log.warn("event=GRADE_REJECTED reason=EXCEEDS_ACADEMIC_WORKS_GRADE studentId={} disciplineId={} period={} type={} works={} limit={}",
                    studentId, discipline.getId(), period, type, works, worksLimit);
            throw new BusinessRuleException("Grade exceeds the period limit: academic works of period " + period
                    + " would total " + GradeWeights.round(works) + " but academicWorksGrade is " + worksLimit
                    + "; at most " + floor(worksLimit.subtract(otherWorks)) + " points still fit");
        }
    }

    /**
     * RECOVERY is the grade of the extra recovery period:
     * <ul>
     *   <li>at most the discipline's recoveryGrade;</li>
     *   <li>one per student and discipline;</li>
     *   <li>only for a student whose average of the periods is below 7.</li>
     * </ul>
     */
    private void ensureRecoveryAllowed(Grades grade) {
        Disciplines discipline = grade.getDiscipline();
        Long studentId = grade.getStudent().getId();
        Long excludeId = grade.getId() != null ? grade.getId() : -1L;

        BigDecimal limit = discipline.getRecoveryGrade();
        if (grade.getGrade().compareTo(limit) > 0) {
            log.warn("event=GRADE_REJECTED reason=EXCEEDS_RECOVERY_GRADE studentId={} disciplineId={} grade={} limit={}",
                    studentId, discipline.getId(), grade.getGrade(), limit);
            throw new BusinessRuleException("Grade exceeds the discipline limit: RECOVERY grade is "
                    + grade.getGrade() + " but recoveryGrade is " + limit);
        }

        if (gradesRepository.existsByStudentIdAndDisciplineIdAndTypeAndIdNot(
                studentId, discipline.getId(), GradeType.RECOVERY, excludeId)) {
            log.warn("event=GRADE_REJECTED reason=DUPLICATE_RECOVERY studentId={} disciplineId={}",
                    studentId, discipline.getId());
            throw new BusinessRuleException("Student " + studentId + " already has a RECOVERY grade in discipline "
                    + discipline.getId() + "; use PATCH /api/v1/grades/{id} to change it");
        }

        List<Grades> periodGrades = gradesRepository.findByStudentIdAndDisciplineId(studentId, discipline.getId())
                .stream()
                .filter(g -> g != grade && !Objects.equals(g.getId(), grade.getId()))
                .toList();
        BigDecimal average = FinalGradeCalculator.calculate(discipline, periodGrades).average();
        if (!FinalGradeCalculator.isBelowPassing(average)) {
            log.warn("event=GRADE_REJECTED reason=RECOVERY_NOT_REQUIRED studentId={} disciplineId={} average={}",
                    studentId, discipline.getId(), average);
            throw new BusinessRuleException("Student " + studentId + " does not need recovery in discipline "
                    + discipline.getId() + ": the average is " + GradeWeights.round(average)
                    + " and the recovery applies only below " + FinalGradeCalculator.PASSING_AVERAGE);
        }
    }

    // Room left shown in error messages: rounded down so the value informed is always accepted
    private static BigDecimal floor(BigDecimal value) {
        return value.max(BigDecimal.ZERO).setScale(2, RoundingMode.DOWN);
    }

    private StudentFinalGradeResponse toFinalGradeResponse(Disciplines discipline, Students student,
                                                           FinalGradeCalculator.Result result) {
        List<PeriodFinalGradeResponse> periods = result.periods().stream()
                .map(p -> new PeriodFinalGradeResponse(
                        p.distribution().getPeriodType(),
                        p.distribution().getPeriod(),
                        GradeWeights.round(p.examScore()),
                        GradeWeights.round(p.exam()),
                        p.distribution().getExamGrade(),
                        GradeWeights.round(p.works()),
                        p.distribution().getAcademicWorksGrade(),
                        GradeWeights.round(p.total()),
                        p.distribution().getFinalGrade()))
                .toList();
        return new StudentFinalGradeResponse(
                student.getId(),
                student.getName(),
                discipline.getId(),
                discipline.getDiscipline(),
                periods,
                GradeWeights.round(result.average()),
                result.recoveryRequired(),
                GradeWeights.round(result.recovery()),
                discipline.getRecoveryGrade(),
                GradeWeights.round(result.finalGrade())
        );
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
