package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.GradeDistributionRequest;
import dev.thaina.myclassbook_api.dto.disciplines.GradeDistributionResponse;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.GradeDistributions;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.DisciplineDuration;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.entities.enums.PeriodType;
import dev.thaina.myclassbook_api.exceptions.BusinessRuleException;
import dev.thaina.myclassbook_api.mappers.DisciplinesMapper;
import dev.thaina.myclassbook_api.mappers.StudentsMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.GradeDistributionsRepository;
import dev.thaina.myclassbook_api.repositories.GradesRepository;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static dev.thaina.myclassbook_api.support.GradeFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DisciplinesServiceTest {

    @Mock
    private DisciplinesRepository disciplinesRepository;
    @Mock
    private CoursesRepository coursesRepository;
    @Mock
    private StudentsRepository studentsRepository;
    @Mock
    private GradesRepository gradesRepository;
    @Mock
    private GradeDistributionsRepository gradeDistributionsRepository;

    private DisciplinesService service;
    private Disciplines discipline;

    @BeforeEach
    void setUp() {
        service = new DisciplinesService(disciplinesRepository, new DisciplinesMapper(), coursesRepository,
                studentsRepository, new StudentsMapper(), gradesRepository, gradeDistributionsRepository);
        // SEMESTER, examGrade 6, academicWorksGrade 4, finalGrade 10; period 1: exam score 8 and a work of 3
        discipline = discipline("6", "4", "10");
        Students student = student();
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(discipline));
        when(disciplinesRepository.saveAndFlush(any(Disciplines.class))).thenAnswer(inv -> inv.getArgument(0));
        when(disciplinesRepository.save(any(Disciplines.class))).thenAnswer(inv -> inv.getArgument(0));
        when(coursesRepository.findById(5L)).thenReturn(Optional.of(Courses.builder().id(5L).course("CS").build()));
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(
                grade(10L, student, discipline, GradeType.EXAM, "8"),
                grade(11L, student, discipline, GradeType.ASSIGNMENT, "3"),
                grade(12L, student, discipline, GradeType.RECOVERY, "8")));
    }

    // Every period of the type (as many as in an ANNUAL discipline) with the same limits
    private static List<GradeDistributionRequest> distribution(PeriodType type, String finalGrade, String examGrade,
                                                               String worksGrade) {
        return distribution(DisciplineDuration.ANNUAL, type, finalGrade, examGrade, worksGrade);
    }

    private static List<GradeDistributionRequest> distribution(DisciplineDuration duration, PeriodType type,
                                                               String finalGrade, String examGrade, String worksGrade) {
        return new ArrayList<>(IntStream.rangeClosed(1, duration.periodsOf(type).orElseThrow())
                .mapToObj(p -> new GradeDistributionRequest(type, p, bd(finalGrade), bd(examGrade), bd(worksGrade)))
                .toList());
    }

    private static DisciplinesUpdateRequest update(String recoveryGrade, List<GradeDistributionRequest> distributions) {
        return update(null, recoveryGrade, distributions);
    }

    private static DisciplinesUpdateRequest update(DisciplineDuration duration, String recoveryGrade,
                                                   List<GradeDistributionRequest> distributions) {
        return new DisciplinesUpdateRequest(null, null, null, null, duration, bd(recoveryGrade), distributions);
    }

    private static DisciplinesCreateRequest create(List<GradeDistributionRequest> distributions) {
        return create(DisciplineDuration.ANNUAL, distributions);
    }

    private static DisciplinesCreateRequest create(DisciplineDuration duration,
                                                   List<GradeDistributionRequest> distributions) {
        return new DisciplinesCreateRequest("Algorithms", 5L, "A1", "2026/2", duration, bd("10"), distributions);
    }

    @Test
    @DisplayName("Create without distribution uses the default periods of the duration (ANNUAL: 4, SEMESTER: 2 bimonthly)")
    void createWithoutDistributionUsesTheDurationDefault() {
        DisciplinesResponse annual = service.create(create(DisciplineDuration.ANNUAL, null));
        DisciplinesResponse semester = service.create(create(DisciplineDuration.SEMESTER, null));

        assertThat(annual.duration()).isEqualTo(DisciplineDuration.ANNUAL);
        assertThat(annual.gradeDistributions()).extracting(GradeDistributionResponse::period)
                .containsExactly(1, 2, 3, 4);
        assertThat(semester.duration()).isEqualTo(DisciplineDuration.SEMESTER);
        assertThat(semester.gradeDistributions()).extracting(GradeDistributionResponse::period)
                .containsExactly(1, 2);
        assertThat(semester.gradeDistributions()).allSatisfy(d -> {
            assertThat(d.periodType()).isEqualTo(PeriodType.BIMONTHLY);
            assertThat(d.finalGrade()).isEqualByComparingTo("10");
            assertThat(d.examGrade()).isEqualByComparingTo("6");
            assertThat(d.academicWorksGrade()).isEqualByComparingTo("4");
        });
    }

    @Test
    @DisplayName("SEMESTER discipline accepts a distribution with 2 BIMONTHLY periods")
    void semesterDisciplineAcceptsTwoBimonthlyPeriods() {
        DisciplinesResponse response = service.create(create(DisciplineDuration.SEMESTER,
                distribution(DisciplineDuration.SEMESTER, PeriodType.BIMONTHLY, "10", "7", "3")));

        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::examGrade)
                .allSatisfy(exam -> assertThat(exam).isEqualByComparingTo("7"))
                .hasSize(2);
    }

    @Test
    @DisplayName("SEMESTER discipline rejects period types only allowed in ANNUAL disciplines (e.g. TRIMESTER)")
    void semesterDisciplineRejectsAnnualPeriodTypes() {
        assertThatThrownBy(() -> service.create(create(DisciplineDuration.SEMESTER,
                distribution(PeriodType.TRIMESTER, "10", "6", "4"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("A SEMESTER discipline cannot use TRIMESTER periods (allowed: [BIMONTHLY])");
        verify(disciplinesRepository, never()).save(any());
    }

    @Test
    @DisplayName("SEMESTER discipline rejects 4 BIMONTHLY periods (only periods 1 to 2 are allowed)")
    void semesterDisciplineRejectsFourBimonthlyPeriods() {
        assertThatThrownBy(() -> service.create(create(DisciplineDuration.SEMESTER,
                distribution(PeriodType.BIMONTHLY, "10", "6", "4"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("periods 1 to 2")
                .hasMessageContaining("out of range: [3, 4]");
    }

    @Test
    @DisplayName("Changing the duration is accepted when the current distribution fits the new duration")
    void changingTheDurationWithAFittingDistributionIsAccepted() {
        Disciplines twoBimonthly = Disciplines.builder()
                .id(DISCIPLINE_ID)
                .course(Courses.builder().id(5L).course("CS").build())
                .duration(DisciplineDuration.ANNUAL)
                .recoveryGrade(bd("10"))
                .gradeDistributions(new ArrayList<>(List.of(
                        GradeDistributions.builder().period(1).periodType(PeriodType.BIMONTHLY)
                                .finalGrade(bd("10")).examGrade(bd("6")).academicWorksGrade(bd("4")).build(),
                        GradeDistributions.builder().period(2).periodType(PeriodType.BIMONTHLY)
                                .finalGrade(bd("10")).examGrade(bd("6")).academicWorksGrade(bd("4")).build())))
                .build();
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(twoBimonthly));

        DisciplinesResponse response = service.update(DISCIPLINE_ID, update(DisciplineDuration.SEMESTER, null, null));

        assertThat(response.duration()).isEqualTo(DisciplineDuration.SEMESTER);
    }

    @Test
    @DisplayName("Changing the duration is rejected when the current distribution does not fit and nothing is saved")
    void changingTheDurationWithoutAFittingDistributionIsRejected() {
        Disciplines bimonthly = discipline(PeriodType.BIMONTHLY, "6", "4", "10");
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(bimonthly));

        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update(DisciplineDuration.SEMESTER, null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("has 4 BIMONTHLY periods, but a SEMESTER discipline has 2");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Changing the duration together with a new distribution replaces the old distribution")
    void changingTheDurationWithANewDistributionReplacesIt() {
        DisciplinesResponse response = service.update(DISCIPLINE_ID, update(DisciplineDuration.SEMESTER, null,
                distribution(DisciplineDuration.SEMESTER, PeriodType.BIMONTHLY, "10", "6", "4")));

        assertThat(response.duration()).isEqualTo(DisciplineDuration.SEMESTER);
        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::periodType)
                .containsExactly(PeriodType.BIMONTHLY, PeriodType.BIMONTHLY);
    }

    @Test
    @DisplayName("Create saves one grade distribution per period, linked to the discipline")
    void createSavesOneDistributionPerPeriod() {
        DisciplinesResponse response = service.create(create(distribution(PeriodType.BIMONTHLY, "10", "6", "4")));

        assertThat(response.recoveryGrade()).isEqualByComparingTo("10");
        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::period)
                .containsExactly(1, 2, 3, 4);
        verify(disciplinesRepository).save(argThat(d -> d.getGradeDistributions().stream()
                .allMatch(g -> g.getDiscipline() == d && g.getPeriodType() == PeriodType.BIMONTHLY)));
    }

    @Test
    @DisplayName("Distribution mixing different period types is rejected")
    void mixedPeriodTypesAreRejected() {
        List<GradeDistributionRequest> distributions = distribution(PeriodType.SEMESTER, "10", "6", "4");
        distributions.set(1, new GradeDistributionRequest(PeriodType.TRIMESTER, 2, bd("10"), bd("6"), bd("4")));

        assertThatThrownBy(() -> service.create(create(distributions)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("same periodType");
    }

    @Test
    @DisplayName("Distribution missing a period of its type is rejected")
    void incompletePeriodsAreRejected() {
        List<GradeDistributionRequest> distributions = distribution(PeriodType.TRIMESTER, "10", "6", "4");
        distributions.remove(2);

        assertThatThrownBy(() -> service.create(create(distributions)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("periods 1 to 3")
                .hasMessageContaining("missing: [3]");
    }

    @Test
    @DisplayName("Distribution with a period beyond the limit of its type is rejected")
    void periodBeyondTheTypeIsRejected() {
        List<GradeDistributionRequest> distributions = distribution(PeriodType.SEMESTER, "10", "6", "4");
        distributions.add(new GradeDistributionRequest(PeriodType.SEMESTER, 3, bd("10"), bd("6"), bd("4")));

        assertThatThrownBy(() -> service.create(create(distributions)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("out of range: [3]");
    }

    @Test
    @DisplayName("Distribution with a repeated period is rejected")
    void repeatedPeriodsAreRejected() {
        List<GradeDistributionRequest> distributions = distribution(PeriodType.SEMESTER, "10", "6", "4");
        distributions.set(1, new GradeDistributionRequest(PeriodType.SEMESTER, 1, bd("10"), bd("6"), bd("4")));

        assertThatThrownBy(() -> service.create(create(distributions)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("repeated: [1]");
    }

    @Test
    @DisplayName("Exam + academic works limits above the period final grade are rejected")
    void limitsAboveTheFinalGradeAreRejected() {
        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.SEMESTER, "7", "6", "4"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("cannot exceed finalGrade (7)");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Reducing the academic works limit below a student's current works total is rejected")
    void reducingTheWorksLimitBelowAStudentWorksIsRejected() {
        // works limit 1 < 3
        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.SEMESTER, "7", "6", "1"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("would leave 1 student(s) out of the limits")
                .hasMessageContaining("1 above a period academicWorksGrade");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Reducing the works limit is accepted when a work's formula scales with academicWorksGrade")
    void formulaScalingWithTheWorksLimitFollowsTheNewLimit() {
        Grades scaled = grade(11L, student(), discipline, GradeType.ASSIGNMENT, "10");
        scaled.setFormula("grade / 10 * academicWorksGrade");
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(scaled));

        // Worth 4 with the current limit 4, and 2 with the new limit 2
        DisciplinesResponse response = service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.SEMESTER, "10", "8", "2")));

        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::academicWorksGrade)
                .allSatisfy(works -> assertThat(works).isEqualByComparingTo("2"));
    }

    @Test
    @DisplayName("A distribution change is rejected when a work's formula would exceed the new works limit")
    void formulaExceedingTheNewWorksLimitIsRejected() {
        Grades fixed = grade(11L, student(), discipline, GradeType.ASSIGNMENT, "10");
        fixed.setFormula("grade / 10 * 3");
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(fixed));

        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.SEMESTER, "10", "8", "2"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("1 above a period academicWorksGrade");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("A distribution change is rejected when a work's formula would divide by zero with the new limits")
    void formulaDividingByZeroWithTheNewLimitsIsRejected() {
        Grades byExam = grade(11L, student(), discipline, GradeType.ASSIGNMENT, "3");
        byExam.setFormula("grade / examGrade");
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(byExam));

        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.SEMESTER, "10", "0", "4"))))
                .isInstanceOf(GradeFormula.InvalidFormulaException.class)
                .hasMessageContaining("of grade 11")
                .hasMessageContaining("divides by zero");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Reducing the recovery grade below a student's current recovery grade is rejected")
    void reducingTheRecoveryGradeBelowAStudentRecoveryIsRejected() {
        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update("7", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("1 above recoveryGrade 7");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("Changing the exam grade updates the existing period rows in place (same ids)")
    void changingTheExamGradeUpdatesThePeriodsInPlace() {
        GradeDistributions period1 = discipline.distributionFor(1).orElseThrow();

        DisciplinesResponse response = service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.SEMESTER, "10", "5", "4")));

        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::examGrade)
                .allSatisfy(exam -> assertThat(exam).isEqualByComparingTo("5"));
        // Same row (same id), so the grades of the period keep referencing it
        assertThat(discipline.distributionFor(1).orElseThrow()).isSameAs(period1);
        assertThat(response.gradeDistributions().getFirst().id()).isEqualTo(period1.getId());
    }

    @Test
    @DisplayName("Switching from SEMESTER to TRIMESTER periods adds the third period")
    void switchingToTrimesterAddsTheThirdPeriod() {
        DisciplinesResponse response = service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.TRIMESTER, "10", "6", "4")));

        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::period)
                .containsExactly(1, 2, 3);
        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::periodType)
                .containsOnly(PeriodType.TRIMESTER);
    }

    @Test
    @DisplayName("Removing a period that has no grades deletes its distribution")
    void removingAPeriodWithoutGradesDeletesIt() {
        Disciplines bimonthly = discipline(PeriodType.BIMONTHLY, "6", "4", "10");
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(bimonthly));
        GradeDistributions period4 = bimonthly.distributionFor(4).orElseThrow();

        DisciplinesResponse response = service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.TRIMESTER, "10", "6", "4")));

        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::period)
                .containsExactly(1, 2, 3);
        verify(gradeDistributionsRepository).deleteAll(argThat(removed ->
                removed instanceof List<?> list && list.size() == 1 && list.getFirst() == period4));
    }

    @Test
    @DisplayName("Removing a period that already has grades is rejected and nothing is deleted")
    void removingAPeriodWithGradesIsRejected() {
        Disciplines bimonthly = discipline(PeriodType.BIMONTHLY, "6", "4", "10");
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(bimonthly));
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(
                grade(10L, student(), bimonthly, GradeType.EXAM, "8", 4)));

        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.TRIMESTER, "10", "6", "4"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Periods [4] have grades");
        verify(gradeDistributionsRepository, never()).deleteAll(anyIterable());
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }
}
