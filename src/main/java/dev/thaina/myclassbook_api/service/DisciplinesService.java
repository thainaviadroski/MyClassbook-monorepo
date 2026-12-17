package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.GradeDistributionRequest;
import dev.thaina.myclassbook_api.dto.students.StudentsResponse;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.GradeDistributions;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.DisciplineDuration;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.entities.enums.PeriodType;
import dev.thaina.myclassbook_api.exceptions.BusinessRuleException;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.DisciplinesMapper;
import dev.thaina.myclassbook_api.mappers.StudentsMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.GradeDistributionsRepository;
import dev.thaina.myclassbook_api.repositories.GradesRepository;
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
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class DisciplinesService {

    private static final Logger log = LoggerFactory.getLogger(DisciplinesService.class);

    // Limits of each period in the default distribution (see defaultDistribution)
    static final BigDecimal DEFAULT_FINAL_GRADE = new BigDecimal("10.00");
    static final BigDecimal DEFAULT_EXAM_GRADE = new BigDecimal("6.00");
    static final BigDecimal DEFAULT_ACADEMIC_WORKS_GRADE = new BigDecimal("4.00");

    private final DisciplinesRepository disciplinesRepository;
    private final DisciplinesMapper disciplinesMapper;
    private final CoursesRepository coursesRepository;
    private final StudentsRepository studentsRepository;
    private final StudentsMapper studentsMapper;
    private final GradesRepository gradesRepository;
    private final GradeDistributionsRepository gradeDistributionsRepository;

    public DisciplinesService(DisciplinesRepository disciplinesRepository, DisciplinesMapper disciplinesMapper,
                              CoursesRepository coursesRepository, StudentsRepository studentsRepository,
                              StudentsMapper studentsMapper, GradesRepository gradesRepository,
                              GradeDistributionsRepository gradeDistributionsRepository) {
        this.disciplinesRepository = disciplinesRepository;
        this.disciplinesMapper = disciplinesMapper;
        this.coursesRepository = coursesRepository;
        this.studentsRepository = studentsRepository;
        this.studentsMapper = studentsMapper;
        this.gradesRepository = gradesRepository;
        this.gradeDistributionsRepository = gradeDistributionsRepository;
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
        boolean defaultDistribution = request.gradeDistributions() == null;
        List<GradeDistributionRequest> distributions = defaultDistribution
                ? defaultDistribution(request.duration())
                : request.gradeDistributions();
        validateDistributions(null, request.duration(), distributions);
        Disciplines newDiscipline = disciplinesMapper.toEntity(request, getCourse(request.courseId()), distributions);
        Disciplines discipline = disciplinesRepository.save(newDiscipline);
        log.info("event=DISCIPLINE_CREATED disciplineId={} courseId={} duration={} periodType={} defaultDistribution={} recoveryGrade={}",
                discipline.getId(), request.courseId(), request.duration(), distributions.getFirst().periodType(),
                defaultDistribution, request.recoveryGrade());
        return disciplinesMapper.toResponse(discipline);
    }

    /**
     * Distribution used when a discipline is created without one: the duration's default period type
     * (BIMONTHLY: 2 periods in a SEMESTER discipline, 4 in an ANNUAL one), every period worth
     * {@link #DEFAULT_FINAL_GRADE}, split into {@link #DEFAULT_EXAM_GRADE} for the exam and
     * {@link #DEFAULT_ACADEMIC_WORKS_GRADE} for academic works.
     */
    static List<GradeDistributionRequest> defaultDistribution(DisciplineDuration duration) {
        PeriodType type = duration.defaultPeriodType();
        return IntStream.rangeClosed(1, duration.defaultPeriods())
                .mapToObj(period -> new GradeDistributionRequest(type, period, DEFAULT_FINAL_GRADE,
                        DEFAULT_EXAM_GRADE, DEFAULT_ACADEMIC_WORKS_GRADE))
                .toList();
    }

    @Transactional
    public DisciplinesResponse update(Long id, DisciplinesUpdateRequest request) {
        disciplinesRepository.lockAcademicWrites();
        Disciplines discipline = getDiscipline(id);
        boolean gradingChanged = request.gradeDistributions() != null || request.recoveryGrade() != null;
        DisciplineDuration duration = request.duration() != null ? request.duration() : discipline.getDuration();
        if (request.gradeDistributions() != null) {
            validateDistributions(id, duration, request.gradeDistributions());
        } else if (request.duration() != null) {
            ensureCurrentDistributionFits(discipline, duration);
        }
        // Loaded before the discipline changes, so no auto flush writes the new limits ahead of the checks
        List<Grades> grades = gradingChanged ? gradesRepository.findByDisciplineId(id) : List.of();

        disciplinesMapper.updateEntity(discipline, request);
        if (request.courseId() != null) {
            discipline.setCourse(getCourse(request.courseId()));
        }
        List<GradeDistributions> removed = request.gradeDistributions() != null
                ? replaceDistributions(discipline, request.gradeDistributions(), grades)
                : List.of();
        if (gradingChanged) {
            ensureGradesWithinNewLimits(discipline, grades);
        }
        gradeDistributionsRepository.deleteAll(removed);

        // Flush now so constraint violations surface here (mapped to 409) instead of failing at commit
        Disciplines updated = disciplinesRepository.saveAndFlush(discipline);
        log.info("event=DISCIPLINE_UPDATED disciplineId={} newCourseId={} duration={} recoveryGrade={} distributionReplaced={} periodsRemoved={}",
                id, request.courseId(), updated.getDuration(), updated.getRecoveryGrade(),
                request.gradeDistributions() != null, removed.size());
        return disciplinesMapper.toResponse(updated);
    }

    /**
     * A discipline's grade distribution uses a single period type allowed by its duration and has exactly the
     * periods 1 to the number of periods of that type in the duration; in each period
     * examGrade + academicWorksGrade cannot exceed finalGrade.
     */
    private void validateDistributions(Long disciplineId, DisciplineDuration duration,
                                       List<GradeDistributionRequest> distributions) {
        Set<PeriodType> types = distributions.stream()
                .map(GradeDistributionRequest::periodType)
                .collect(Collectors.toCollection(TreeSet::new));
        if (types.size() > 1) {
            rejectDistribution(disciplineId, "MIXED_PERIOD_TYPES",
                    "All grade distributions of a discipline must have the same periodType (found " + types + ")");
        }
        PeriodType type = types.iterator().next();
        int periods = periodsOrReject(disciplineId, duration, type);

        Map<Integer, Long> countByPeriod = distributions.stream()
                .collect(Collectors.groupingBy(GradeDistributionRequest::period, Collectors.counting()));
        List<Integer> repeated = countByPeriod.entrySet().stream()
                .filter(e -> e.getValue() > 1)
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        if (!repeated.isEmpty()) {
            rejectDistribution(disciplineId, "REPEATED_PERIODS", "Each period can appear only once (repeated: "
                    + repeated + ")");
        }
        List<Integer> outOfRange = countByPeriod.keySet().stream()
                .filter(p -> p > periods)
                .sorted()
                .toList();
        List<Integer> missing = IntStream.rangeClosed(1, periods)
                .filter(p -> !countByPeriod.containsKey(p))
                .boxed()
                .toList();
        if (!outOfRange.isEmpty() || !missing.isEmpty()) {
            rejectDistribution(disciplineId, "INCOMPLETE_PERIODS", "A " + type + " distribution of a " + duration
                    + " discipline has exactly periods 1 to " + periods + " (missing: " + missing
                    + ", out of range: " + outOfRange + ")");
        }

        for (GradeDistributionRequest d : distributions) {
            if (d.examGrade().add(d.academicWorksGrade()).compareTo(d.finalGrade()) > 0) {
                rejectDistribution(disciplineId, "GRADE_LIMITS_EXCEED_FINAL", "Period " + d.period() + ": examGrade ("
                        + d.examGrade() + ") + academicWorksGrade (" + d.academicWorksGrade()
                        + ") cannot exceed finalGrade (" + d.finalGrade() + ")");
            }
        }
    }

    // Number of periods of the type in the duration; rejects a type the duration does not allow
    private int periodsOrReject(Long disciplineId, DisciplineDuration duration, PeriodType type) {
        return duration.periodsOf(type).orElseThrow(() -> {
            log.warn("event=DISCIPLINE_REJECTED reason=PERIOD_TYPE_NOT_ALLOWED disciplineId={} duration={} periodType={}",
                    disciplineId, duration, type);
            return new BusinessRuleException("A " + duration + " discipline cannot use " + type
                    + " periods (allowed: " + new TreeSet<>(duration.allowedPeriodTypes()) + ")");
        });
    }

    /**
     * Changing only the duration keeps the current distribution, so it must already fit the new duration
     * (e.g. an ANNUAL discipline with 4 BIMONTHLY periods cannot become SEMESTER without a new distribution).
     */
    private void ensureCurrentDistributionFits(Disciplines discipline, DisciplineDuration duration) {
        List<GradeDistributions> current = discipline.getGradeDistributions();
        if (current.isEmpty()) {
            return;
        }
        PeriodType type = current.getFirst().getPeriodType();
        int periods = periodsOrReject(discipline.getId(), duration, type);
        if (current.size() != periods) {
            rejectDistribution(discipline.getId(), "DISTRIBUTION_DOES_NOT_FIT_DURATION", "The current distribution has "
                    + current.size() + " " + type + " periods, but a " + duration + " discipline has " + periods
                    + "; send gradeDistributions together with the new duration");
        }
    }

    private void rejectDistribution(Long disciplineId, String reason, String message) {
        log.warn("event=DISCIPLINE_REJECTED reason={} disciplineId={}", reason, disciplineId);
        throw new BusinessRuleException(message);
    }

    /**
     * Replaces the discipline's distribution, matching periods by number: existing periods get the new limits
     * (keeping their ids and the grades that reference them), new periods are added, and periods left out are
     * returned to be deleted. A period that still has grades cannot be left out.
     */
    private List<GradeDistributions> replaceDistributions(Disciplines discipline,
                                                          List<GradeDistributionRequest> requests,
                                                          List<Grades> grades) {
        Map<Integer, GradeDistributionRequest> byPeriod = requests.stream()
                .collect(Collectors.toMap(GradeDistributionRequest::period, Function.identity()));

        List<GradeDistributions> removed = discipline.getGradeDistributions().stream()
                .filter(d -> !byPeriod.containsKey(d.getPeriod()))
                .toList();
        Set<Integer> periodsWithGrades = grades.stream()
                .map(Grades::getPeriod)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        List<Integer> blocked = removed.stream()
                .map(GradeDistributions::getPeriod)
                .filter(periodsWithGrades::contains)
                .toList();
        if (!blocked.isEmpty()) {
            rejectDistribution(discipline.getId(), "PERIODS_WITH_GRADES_REMOVED", "Periods " + blocked
                    + " have grades and cannot be removed from the distribution; move or delete those grades first");
        }

        discipline.getGradeDistributions().removeAll(removed);
        for (GradeDistributionRequest request : requests) {
            discipline.distributionFor(request.period()).ifPresentOrElse(
                    existing -> disciplinesMapper.updateDistribution(existing, request),
                    () -> discipline.addGradeDistribution(disciplinesMapper.toDistribution(request)));
        }
        discipline.getGradeDistributions().sort(Comparator.comparing(GradeDistributions::getPeriod));
        return removed;
    }

    /**
     * Changing the grade distribution cannot leave a student's grades out of it: in each period the academic
     * works points (custom formulas applied) must stay within academicWorksGrade, and RECOVERY grades within
     * recoveryGrade. The exam value
     * (score × examGrade / 10) is calculated from the stored score, so a new examGrade applies without migrating
     * grades, and it never exceeds examGrade; examGrade + academicWorksGrade ≤ finalGrade then keeps the period
     * grade within finalGrade.
     */
    private void ensureGradesWithinNewLimits(Disciplines discipline, List<Grades> grades) {
        Map<Long, List<Grades>> gradesByStudent = grades.stream()
                .collect(Collectors.groupingBy(g -> g.getStudent().getId()));
        BigDecimal recoveryLimit = discipline.getRecoveryGrade();

        long students = 0;
        long aboveWorks = 0;
        long aboveRecovery = 0;
        for (List<Grades> studentGrades : gradesByStudent.values()) {
            boolean worksExceeded = discipline.getGradeDistributions().stream()
                    .anyMatch(d -> worksOutOfLimits(studentGrades, d));
            boolean recoveryExceeded = studentGrades.stream()
                    .anyMatch(g -> g.getType() == GradeType.RECOVERY && g.getGrade().compareTo(recoveryLimit) > 0);
            if (worksExceeded) {
                aboveWorks++;
            }
            if (recoveryExceeded) {
                aboveRecovery++;
            }
            if (worksExceeded || recoveryExceeded) {
                students++;
            }
        }

        if (students > 0) {
            log.warn("event=DISCIPLINE_REJECTED reason=GRADES_EXCEED_NEW_LIMITS disciplineId={} students={} aboveAcademicWorksGrade={} aboveRecoveryGrade={}",
                    discipline.getId(), students, aboveWorks, aboveRecovery);
            throw new BusinessRuleException("The new grade distribution would leave " + students
                    + " student(s) out of the limits (" + aboveWorks + " above a period academicWorksGrade, "
                    + aboveRecovery + " above recoveryGrade " + recoveryLimit + ")");
        }
    }

    /**
     * Academic works of the period, each through its custom formula evaluated with the new limits (a formula may
     * use academicWorksGrade, examGrade or finalGrade): out of limits when their total exceeds academicWorksGrade
     * or a formula gives a negative value. A formula that can no longer be evaluated (division by zero) rejects
     * the change with its own message.
     */
    private static boolean worksOutOfLimits(List<Grades> grades, GradeDistributions distribution) {
        List<BigDecimal> values = grades.stream()
                .filter(g -> g.getType().isAcademicWork() && Objects.equals(g.getPeriod(), distribution.getPeriod()))
                .map(g -> GradeWeights.academicWorkValue(g, distribution))
                .toList();
        BigDecimal total = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return total.compareTo(distribution.getAcademicWorksGrade()) > 0
                || values.stream().anyMatch(v -> v.signum() < 0);
    }

    @Transactional
    public void delete(Long id) {
        disciplinesRepository.lockAcademicWrites();
        // grade_distributions and grades are removed by the database (ON DELETE CASCADE)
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
        disciplinesRepository.lockAcademicWrites();
        Disciplines discipline = getDiscipline(id);
        Students student = getStudent(studentId);
        boolean added = discipline.getStudents().add(student);
        log.info("event=STUDENT_ENROLLED disciplineId={} studentId={} alreadyEnrolled={}", id, studentId, !added);
        return studentsMapper.toResponse(student);
    }

    // Removes the enrollment; the student's grades in this discipline are deleted with it (fk_grades_enrollment cascade)
    @Transactional
    public void unenrollStudent(Long id, Long studentId) {
        disciplinesRepository.lockAcademicWrites();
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
