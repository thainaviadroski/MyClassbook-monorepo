package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.grades.GradesCreateRequest;
import dev.thaina.myclassbook_api.dto.grades.GradesResponse;
import dev.thaina.myclassbook_api.dto.grades.GradesUpdateRequest;
import dev.thaina.myclassbook_api.dto.grades.PeriodFinalGradeResponse;
import dev.thaina.myclassbook_api.dto.grades.StudentFinalGradeResponse;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.exceptions.BusinessRuleException;
import dev.thaina.myclassbook_api.mappers.GradesMapper;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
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

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static dev.thaina.myclassbook_api.support.GradeFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GradesServiceTest {

    @Mock
    private GradesRepository gradesRepository;
    @Mock
    private StudentsRepository studentsRepository;
    @Mock
    private DisciplinesRepository disciplinesRepository;

    private GradesService service;
    private Students student;

    @BeforeEach
    void setUp() {
        service = new GradesService(gradesRepository, new GradesMapper(), studentsRepository, disciplinesRepository);
        student = student();
        when(studentsRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student));
        when(disciplinesRepository.existsByIdAndStudentsId(DISCIPLINE_ID, STUDENT_ID)).thenReturn(true);
        when(gradesRepository.save(any(Grades.class))).thenAnswer(inv -> {
            Grades g = inv.getArgument(0);
            g.setId(10L);
            return g;
        });
        when(gradesRepository.saveAndFlush(any(Grades.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Disciplines withDiscipline(String examGrade, String worksGrade, String finalGrade) {
        Disciplines discipline = discipline(examGrade, worksGrade, finalGrade);
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(discipline));
        return discipline;
    }

    // Grades the student already has in the discipline
    private void existingGrades(Grades... grades) {
        when(gradesRepository.findByStudentIdAndDisciplineId(STUDENT_ID, DISCIPLINE_ID)).thenReturn(List.of(grades));
    }

    private GradesCreateRequest request(GradeType type, String grade, Integer period) {
        return request(type, grade, period, null);
    }

    private GradesCreateRequest request(GradeType type, String grade, Integer period, String formula) {
        return new GradesCreateRequest(STUDENT_ID, DISCIPLINE_ID, bd(grade), type, period, formula, null);
    }

    @Test
    @DisplayName("Exam stores the raw score and returns the weighted grade")
    void examStoresTheScoreAndReturnsTheWeightedGrade() {
        withDiscipline("6", "4", "10");

        GradesResponse response = service.create(request(GradeType.EXAM, "8", 1));

        assertThat(response.grade()).isEqualByComparingTo("8");
        assertThat(response.period()).isEqualTo(1);
        assertThat(response.weightedGrade()).hasToString("4.8");
        verify(gradesRepository).save(argThat(g -> g.getGrade().compareTo(bd("8")) == 0 && g.getPeriod() == 1));
    }

    @Test
    @DisplayName("Exam is weighted with the exam grade of its own period")
    void examUsesTheExamGradeOfItsPeriod() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        discipline.distributionFor(2).orElseThrow().setExamGrade(bd("5"));

        GradesResponse response = service.create(request(GradeType.EXAM, "10", 2));

        assertThat(response.weightedGrade()).hasToString("5.0");
    }

    @Test
    @DisplayName("Period is required for period grades (exam, works)")
    void periodIsRequiredForPeriodGrades() {
        withDiscipline("6", "4", "10");

        assertThatThrownBy(() -> service.create(request(GradeType.EXAM, "8", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("period is required")
                .hasMessageContaining("SEMESTER periods: 1, 2");
    }

    @Test
    @DisplayName("Grade in a period outside the discipline distribution is rejected")
    void periodOutsideTheDistributionIsRejected() {
        withDiscipline("6", "4", "10");

        assertThatThrownBy(() -> service.create(request(GradeType.ASSIGNMENT, "1", 3)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("has no period 3");
        verify(gradesRepository, never()).save(any());
    }

    @Test
    @DisplayName("A second exam in the same period is rejected (use PATCH instead)")
    void secondExamInTheSamePeriodIsRejected() {
        withDiscipline("6", "4", "10");
        when(gradesRepository.existsByStudentIdAndDisciplineIdAndPeriodAndTypeAndIdNot(
                STUDENT_ID, DISCIPLINE_ID, 1, GradeType.EXAM, -1L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(GradeType.EXAM, "7", 1)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already has an EXAM grade in period 1")
                .hasMessageContaining("PATCH");
    }

    @Test
    @DisplayName("PATCH exam from 8 to 9 updates the weighted grade and is not counted as a duplicate")
    void patchExamFromEightToNineUpdatesTheWeightedGrade() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        Grades exam = grade(10L, student, discipline, GradeType.EXAM, "8");
        when(gradesRepository.findById(10L)).thenReturn(Optional.of(exam));

        GradesResponse response = service.update(10L,
                new GradesUpdateRequest(null, null, bd("9"), null, null, null, null));

        assertThat(response.grade()).isEqualByComparingTo("9");
        assertThat(response.weightedGrade()).hasToString("5.4");
        // The grade being edited is not counted as a duplicate
        verify(gradesRepository).existsByStudentIdAndDisciplineIdAndPeriodAndTypeAndIdNot(
                STUDENT_ID, DISCIPLINE_ID, 1, GradeType.EXAM, 10L);
    }

    @Test
    @DisplayName("Academic works whose total exceeds the period limit are rejected")
    void academicWorksAboveThePeriodLimitAreRejected() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        existingGrades(grade(50L, student, discipline, GradeType.PROJECT, "3", 2));

        assertThatThrownBy(() -> service.create(request(GradeType.ASSIGNMENT, "1.5", 2)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("academic works of period 2 would total 4.5")
                .hasMessageContaining("academicWorksGrade is 4")
                .hasMessageContaining("at most 1.00 points still fit");
    }

    @Test
    @DisplayName("Academic work without formula counts as is")
    void workWithoutFormulaCountsAsIs() {
        withDiscipline("6", "4", "10");

        GradesResponse response = service.create(request(GradeType.ASSIGNMENT, "2.5", 1));

        assertThat(response.formula()).isNull();
        assertThat(response.weightedGrade()).hasToString("2.5");
    }

    @Test
    @DisplayName("Academic work with formula stores the entered grade and returns the formula result as weighted grade")
    void workWithFormulaReturnsTheFormulaResult() {
        withDiscipline("6", "4", "10");

        GradesResponse response = service.create(request(GradeType.ASSIGNMENT, "8", 1, "  grade / 10 * 2 "));

        assertThat(response.grade()).isEqualByComparingTo("8");
        assertThat(response.formula()).isEqualTo("grade / 10 * 2");
        assertThat(response.weightedGrade()).hasToString("1.6");
        verify(gradesRepository).save(argThat(g -> "grade / 10 * 2".equals(g.getFormula())));
    }

    @Test
    @DisplayName("Formula result (not the entered grade) counts towards the period academic works limit")
    void formulaResultCountsTowardsThePeriodLimit() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        existingGrades(grade(50L, student, discipline, GradeType.PROJECT, "3", 1));

        // 10 entered is worth 1 point: 3 + 1 = 4 fits
        GradesResponse accepted = service.create(request(GradeType.ASSIGNMENT, "10", 1, "grade / 10"));
        assertThat(accepted.weightedGrade()).hasToString("1.0");

        // 10 entered is worth 2 points: 3 + 2 = 5 does not fit
        assertThatThrownBy(() -> service.create(request(GradeType.ASSIGNMENT, "10", 1, "grade / 10 * 2")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("would total 5.0")
                .hasMessageContaining("at most 1.00 points still fit");
    }

    @Test
    @DisplayName("Formulas of the other works in the period are applied when checking the limit")
    void otherWorksFormulasAreAppliedInTheLimit() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        Grades halfOfTheLimit = grade(50L, student, discipline, GradeType.PROJECT, "10", 1);
        halfOfTheLimit.setFormula("grade / 10 * academicWorksGrade / 2");
        existingGrades(halfOfTheLimit);

        // Existing work is worth 2 (not 10), so 2 more points fit
        GradesResponse response = service.create(request(GradeType.PARTICIPATION, "2", 1));

        assertThat(response.weightedGrade()).hasToString("2.0");
    }

    @Test
    @DisplayName("Formula on an EXAM grade is rejected")
    void formulaOnExamIsRejected() {
        withDiscipline("6", "4", "10");

        assertThatThrownBy(() -> service.create(request(GradeType.EXAM, "8", 1, "grade / 2")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only academic works");
        verify(gradesRepository, never()).save(any());
    }

    @Test
    @DisplayName("Formula on a RECOVERY grade is rejected")
    void formulaOnRecoveryIsRejected() {
        withDiscipline("6", "4", "10");

        assertThatThrownBy(() -> service.create(request(GradeType.RECOVERY, "8", null, "grade / 2")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Only academic works");
    }

    @Test
    @DisplayName("Invalid formula is rejected before saving")
    void invalidFormulaIsRejected() {
        withDiscipline("6", "4", "10");

        assertThatThrownBy(() -> service.create(request(GradeType.ASSIGNMENT, "8", 1, "grade * bonus")))
                .isInstanceOf(GradeFormula.InvalidFormulaException.class)
                .hasMessageContaining("Unknown variable 'bonus'");
        verify(gradesRepository, never()).save(any());
    }

    @Test
    @DisplayName("Formula giving a negative value is rejected")
    void negativeFormulaResultIsRejected() {
        withDiscipline("6", "4", "10");

        assertThatThrownBy(() -> service.create(request(GradeType.ASSIGNMENT, "3", 1, "grade - 5")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("cannot be worth less than 0");
    }

    @Test
    @DisplayName("Formula dividing by zero with the period limits is rejected")
    void formulaDividingByZeroIsRejected() {
        withDiscipline("6", "4", "10");

        assertThatThrownBy(() -> service.create(request(GradeType.ASSIGNMENT, "3", 1, "grade / (examGrade - 6)")))
                .isInstanceOf(GradeFormula.InvalidFormulaException.class)
                .hasMessageContaining("divides by zero");
    }

    @Test
    @DisplayName("PATCH with a formula applies it to the existing grade")
    void patchAddsAFormula() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        Grades work = grade(10L, student, discipline, GradeType.ASSIGNMENT, "8");
        when(gradesRepository.findById(10L)).thenReturn(Optional.of(work));

        GradesResponse response = service.update(10L,
                new GradesUpdateRequest(null, null, null, null, null, "grade / 4", null));

        assertThat(response.formula()).isEqualTo("grade / 4");
        assertThat(response.weightedGrade()).hasToString("2.0");
    }

    @Test
    @DisplayName("PATCH with an empty formula removes it, so the grade counts as is")
    void patchWithEmptyFormulaRemovesIt() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        Grades work = grade(10L, student, discipline, GradeType.ASSIGNMENT, "3");
        work.setFormula("grade / 10");
        when(gradesRepository.findById(10L)).thenReturn(Optional.of(work));

        GradesResponse response = service.update(10L,
                new GradesUpdateRequest(null, null, null, null, null, "", null));

        assertThat(response.formula()).isNull();
        assertThat(response.weightedGrade()).hasToString("3.0");
    }

    @Test
    @DisplayName("Changing an academic work to EXAM clears its formula")
    void patchingAWorkToExamClearsItsFormula() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        Grades work = grade(10L, student, discipline, GradeType.ASSIGNMENT, "8");
        work.setFormula("grade / 10");
        when(gradesRepository.findById(10L)).thenReturn(Optional.of(work));

        GradesResponse response = service.update(10L,
                new GradesUpdateRequest(null, null, null, GradeType.EXAM, null, null, null));

        assertThat(response.type()).isEqualTo(GradeType.EXAM);
        assertThat(response.formula()).isNull();
        assertThat(response.weightedGrade()).hasToString("4.8");
    }

    @Test
    @DisplayName("Recovery grade with a period is rejected")
    void recoveryWithAPeriodIsRejected() {
        withDiscipline("6", "4", "10");

        assertThatThrownBy(() -> service.create(request(GradeType.RECOVERY, "8", 1)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("take no period");
    }

    @Test
    @DisplayName("Recovery above the discipline recovery grade is rejected")
    void recoveryAboveTheRecoveryGradeIsRejected() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        discipline.setRecoveryGrade(bd("6"));

        assertThatThrownBy(() -> service.create(request(GradeType.RECOVERY, "6.5", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("recoveryGrade is 6");
    }

    @Test
    @DisplayName("Recovery is accepted when the student's average is below 7")
    void recoveryIsAcceptedWhenTheAverageIsBelowSeven() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        when(gradesRepository.findByStudentIdAndDisciplineId(STUDENT_ID, DISCIPLINE_ID)).thenReturn(List.of(
                grade(1L, student, discipline, GradeType.EXAM, "8", 1),
                grade(2L, student, discipline, GradeType.EXAM, "8", 2)));

        GradesResponse response = service.create(request(GradeType.RECOVERY, "9", null));

        assertThat(response.period()).isNull();
        assertThat(response.weightedGrade()).hasToString("9.0");
    }

    @Test
    @DisplayName("Recovery is rejected when the student's average is 7 or more")
    void recoveryIsRejectedWhenTheAverageIsSevenOrMore() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        // Both periods: 10 × 6 / 10 + 1 = 7.0
        when(gradesRepository.findByStudentIdAndDisciplineId(STUDENT_ID, DISCIPLINE_ID)).thenReturn(List.of(
                grade(1L, student, discipline, GradeType.EXAM, "10", 1),
                grade(2L, student, discipline, GradeType.ASSIGNMENT, "1", 1),
                grade(3L, student, discipline, GradeType.EXAM, "10", 2),
                grade(4L, student, discipline, GradeType.ASSIGNMENT, "1", 2)));

        assertThatThrownBy(() -> service.create(request(GradeType.RECOVERY, "9", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("does not need recovery")
                .hasMessageContaining("the average is 7.0");
    }

    @Test
    @DisplayName("A second recovery grade for the same student is rejected")
    void secondRecoveryIsRejected() {
        withDiscipline("6", "4", "10");
        when(gradesRepository.existsByStudentIdAndDisciplineIdAndTypeAndIdNot(
                STUDENT_ID, DISCIPLINE_ID, GradeType.RECOVERY, -1L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(GradeType.RECOVERY, "9", null)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already has a RECOVERY grade");
    }

    @Test
    @DisplayName("Changing a grade type to RECOVERY clears its period")
    void patchingAGradeToRecoveryClearsItsPeriod() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        Grades work = grade(10L, student, discipline, GradeType.ASSIGNMENT, "3");
        when(gradesRepository.findById(10L)).thenReturn(Optional.of(work));

        GradesResponse response = service.update(10L,
                new GradesUpdateRequest(null, null, null, GradeType.RECOVERY, null, null, null));

        assertThat(response.type()).isEqualTo(GradeType.RECOVERY);
        assertThat(response.period()).isNull();
    }

    @Test
    @DisplayName("Final grades show each period, the average and apply the recovery")
    void finalGradesAverageThePeriodsAndApplyTheRecovery() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        // Period 1: 4.8 + 3 = 7.8; period 2: nothing = 0; average 3.9; recovery 8 -> (3.9 + 8) / 2 = 5.95
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(
                grade(10L, student, discipline, GradeType.EXAM, "8", 1),
                grade(11L, student, discipline, GradeType.ASSIGNMENT, "3", 1),
                grade(12L, student, discipline, GradeType.RECOVERY, "8")));

        List<StudentFinalGradeResponse> result = service.finalGrades(DISCIPLINE_ID, null);

        assertThat(result).hasSize(1);
        StudentFinalGradeResponse row = result.getFirst();
        assertThat(row.periods()).hasSize(2);
        PeriodFinalGradeResponse first = row.periods().getFirst();
        assertThat(first.period()).isEqualTo(1);
        assertThat(first.examScore()).hasToString("8.0");
        assertThat(first.examGrade()).hasToString("4.8");
        assertThat(first.academicWorksGrade()).hasToString("3.0");
        assertThat(first.finalGrade()).hasToString("7.8");
        assertThat(first.maxExamGrade()).isEqualByComparingTo("6");
        assertThat(first.maxAcademicWorksGrade()).isEqualByComparingTo("4");
        assertThat(first.maxFinalGrade()).isEqualByComparingTo("10");
        PeriodFinalGradeResponse second = row.periods().get(1);
        assertThat(second.examScore()).isNull();
        assertThat(second.finalGrade()).hasToString("0.0");

        assertThat(row.average()).hasToString("3.9");
        assertThat(row.recoveryRequired()).isTrue();
        assertThat(row.recoveryGrade()).hasToString("8.0");
        assertThat(row.maxRecoveryGrade()).isEqualByComparingTo(RECOVERY_GRADE);
        assertThat(row.finalGrade()).hasToString("6.0"); // 5.95 rounded up
    }
}
