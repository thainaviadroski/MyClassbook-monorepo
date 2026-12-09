package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.GradeDistributionRequest;
import dev.thaina.myclassbook_api.dto.disciplines.GradeDistributionResponse;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.GradeDistributions;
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
    void semesterDisciplineAcceptsTwoBimonthlyPeriods() {
        DisciplinesResponse response = service.create(create(DisciplineDuration.SEMESTER,
                distribution(DisciplineDuration.SEMESTER, PeriodType.BIMONTHLY, "10", "7", "3")));

        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::examGrade)
                .allSatisfy(exam -> assertThat(exam).isEqualByComparingTo("7"))
                .hasSize(2);
    }

    @Test
    void semesterDisciplineRejectsAnnualPeriodTypes() {
        assertThatThrownBy(() -> service.create(create(DisciplineDuration.SEMESTER,
                distribution(PeriodType.TRIMESTER, "10", "6", "4"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("A SEMESTER discipline cannot use TRIMESTER periods (allowed: [BIMONTHLY])");
        verify(disciplinesRepository, never()).save(any());
    }

    @Test
    void semesterDisciplineRejectsFourBimonthlyPeriods() {
        assertThatThrownBy(() -> service.create(create(DisciplineDuration.SEMESTER,
                distribution(PeriodType.BIMONTHLY, "10", "6", "4"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("periods 1 to 2")
                .hasMessageContaining("out of range: [3, 4]");
    }

    @Test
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
    void changingTheDurationWithoutAFittingDistributionIsRejected() {
        Disciplines bimonthly = discipline(PeriodType.BIMONTHLY, "6", "4", "10");
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(bimonthly));

        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update(DisciplineDuration.SEMESTER, null, null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("has 4 BIMONTHLY periods, but a SEMESTER discipline has 2");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
    void changingTheDurationWithANewDistributionReplacesIt() {
        DisciplinesResponse response = service.update(DISCIPLINE_ID, update(DisciplineDuration.SEMESTER, null,
                distribution(DisciplineDuration.SEMESTER, PeriodType.BIMONTHLY, "10", "6", "4")));

        assertThat(response.duration()).isEqualTo(DisciplineDuration.SEMESTER);
        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::periodType)
                .containsExactly(PeriodType.BIMONTHLY, PeriodType.BIMONTHLY);
    }

    @Test
    void createSavesOneDistributionPerPeriod() {
        DisciplinesResponse response = service.create(create(distribution(PeriodType.BIMONTHLY, "10", "6", "4")));

        assertThat(response.recoveryGrade()).isEqualByComparingTo("10");
        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::period)
                .containsExactly(1, 2, 3, 4);
        verify(disciplinesRepository).save(argThat(d -> d.getGradeDistributions().stream()
                .allMatch(g -> g.getDiscipline() == d && g.getPeriodType() == PeriodType.BIMONTHLY)));
    }

    @Test
    void mixedPeriodTypesAreRejected() {
        List<GradeDistributionRequest> distributions = distribution(PeriodType.SEMESTER, "10", "6", "4");
        distributions.set(1, new GradeDistributionRequest(PeriodType.TRIMESTER, 2, bd("10"), bd("6"), bd("4")));

        assertThatThrownBy(() -> service.create(create(distributions)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("same periodType");
    }

    @Test
    void incompletePeriodsAreRejected() {
        List<GradeDistributionRequest> distributions = distribution(PeriodType.TRIMESTER, "10", "6", "4");
        distributions.remove(2);

        assertThatThrownBy(() -> service.create(create(distributions)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("periods 1 to 3")
                .hasMessageContaining("missing: [3]");
    }

    @Test
    void periodBeyondTheTypeIsRejected() {
        List<GradeDistributionRequest> distributions = distribution(PeriodType.SEMESTER, "10", "6", "4");
        distributions.add(new GradeDistributionRequest(PeriodType.SEMESTER, 3, bd("10"), bd("6"), bd("4")));

        assertThatThrownBy(() -> service.create(create(distributions)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("out of range: [3]");
    }

    @Test
    void repeatedPeriodsAreRejected() {
        List<GradeDistributionRequest> distributions = distribution(PeriodType.SEMESTER, "10", "6", "4");
        distributions.set(1, new GradeDistributionRequest(PeriodType.SEMESTER, 1, bd("10"), bd("6"), bd("4")));

        assertThatThrownBy(() -> service.create(create(distributions)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("repeated: [1]");
    }

    @Test
    void limitsAboveTheFinalGradeAreRejected() {
        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.SEMESTER, "7", "6", "4"))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("cannot exceed finalGrade (7)");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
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
    void reducingTheRecoveryGradeBelowAStudentRecoveryIsRejected() {
        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, update("7", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("1 above recoveryGrade 7");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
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
    void switchingToTrimesterAddsTheThirdPeriod() {
        DisciplinesResponse response = service.update(DISCIPLINE_ID, update(null,
                distribution(PeriodType.TRIMESTER, "10", "6", "4")));

        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::period)
                .containsExactly(1, 2, 3);
        assertThat(response.gradeDistributions()).extracting(GradeDistributionResponse::periodType)
                .containsOnly(PeriodType.TRIMESTER);
    }

    @Test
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
