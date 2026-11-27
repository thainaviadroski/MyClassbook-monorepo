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
import dev.thaina.myclassbook_api.mappers.GradesMapper;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.GradesRepository;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import org.junit.jupiter.api.BeforeEach;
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
        when(gradesRepository.sumGrades(anyLong(), anyLong(), any(), anyLong())).thenReturn(BigDecimal.ZERO);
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

    private void existingWorks(String sum) {
        when(gradesRepository.sumGrades(anyLong(), anyLong(), eq(GradeType.ACADEMIC_WORK_TYPES), anyLong()))
                .thenReturn(bd(sum));
    }

    private GradesCreateRequest request(GradeType type, String grade) {
        return new GradesCreateRequest(STUDENT_ID, DISCIPLINE_ID, bd(grade), type, null);
    }

    @Test
    void examStoresTheScoreAndReturnsTheWeightedGrade() {
        withDiscipline("6", "4", "10");

        GradesResponse response = service.create(request(GradeType.EXAM, "8"));

        assertThat(response.grade()).isEqualByComparingTo("8");
        assertThat(response.weightedGrade()).hasToString("4.80");
        verify(gradesRepository).save(argThat(g -> g.getGrade().compareTo(bd("8")) == 0));
    }

    @Test
    void examOfTenIsAccepted() {
        withDiscipline("6", "4", "10");

        GradesResponse response = service.create(request(GradeType.EXAM, "10"));

        assertThat(response.weightedGrade()).hasToString("6.00");
    }

    @Test
    void secondExamOfTheSameStudentIsRejected() {
        withDiscipline("6", "4", "10");
        when(gradesRepository.existsByStudentIdAndDisciplineIdAndTypeAndIdNot(
                STUDENT_ID, DISCIPLINE_ID, GradeType.EXAM, -1L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(GradeType.EXAM, "7")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("already has an EXAM grade")
                .hasMessageContaining("PATCH");
    }

    @Test
    void patchExamFromEightToNineUpdatesTheWeightedGrade() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        Grades exam = grade(10L, student, discipline, GradeType.EXAM, "8");
        when(gradesRepository.findById(10L)).thenReturn(Optional.of(exam));

        GradesResponse response = service.update(10L,
                new GradesUpdateRequest(null, null, bd("9"), null, null));

        assertThat(response.grade()).isEqualByComparingTo("9");
        assertThat(response.weightedGrade()).hasToString("5.40");
        // The grade being edited is not counted as a duplicate
        verify(gradesRepository).existsByStudentIdAndDisciplineIdAndTypeAndIdNot(
                STUDENT_ID, DISCIPLINE_ID, GradeType.EXAM, 10L);
    }

    @Test
    void academicWorksAboveAcademicWorksGradeAreRejected() {
        withDiscipline("6", "4", "10");
        existingWorks("3");

        assertThatThrownBy(() -> service.create(request(GradeType.ASSIGNMENT, "1.5")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("academic works would total 4.50")
                .hasMessageContaining("academicWorksGrade is 4")
                .hasMessageContaining("at most 1.00 points still fit");
    }

    @Test
    void examPlusWorksAboveFinalGradeIsRejectedWithTheHighestScoreThatFits() {
        // academicWorksGrade not configured, so only finalGrade limits the works
        withDiscipline("6", null, "10");
        existingWorks("5");

        // 9 × 6 / 10 = 5.4; 5.4 + 5 = 10.4 > 10; highest score: (10 − 5) × 10 / 6 = 8.33
        assertThatThrownBy(() -> service.create(request(GradeType.EXAM, "9")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("final grade would be 10.40")
                .hasMessageContaining("the highest exam score that still fits is 8.33");
    }

    @Test
    void highestScoreInTheMessageIsAccepted() {
        withDiscipline("6", null, "10");
        existingWorks("5");

        GradesResponse response = service.create(request(GradeType.EXAM, "8.33"));

        assertThat(response.weightedGrade()).hasToString("5.00"); // 4.998
    }

    @Test
    void finalGradesUseTheExamWeight() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(
                grade(10L, student, discipline, GradeType.EXAM, "8"),
                grade(11L, student, discipline, GradeType.ASSIGNMENT, "3")));

        List<StudentFinalGradeResponse> result = service.finalGrades(DISCIPLINE_ID, null);

        assertThat(result).hasSize(1);
        StudentFinalGradeResponse row = result.getFirst();
        assertThat(row.examScore()).hasToString("8.00");
        assertThat(row.examGrade()).hasToString("4.80");
        assertThat(row.academicWorksGrade()).hasToString("3.00");
        assertThat(row.finalGrade()).hasToString("7.80");
        assertThat(row.maxExamGrade()).isEqualByComparingTo("6");
        assertThat(row.maxAcademicWorksGrade()).isEqualByComparingTo("4");
        assertThat(row.maxFinalGrade()).isEqualByComparingTo("10");
    }

    @Test
    void finalGradesWithoutExamHaveNullExamScore() {
        Disciplines discipline = withDiscipline("6", "4", "10");
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(
                grade(11L, student, discipline, GradeType.ASSIGNMENT, "3")));

        StudentFinalGradeResponse row = service.finalGrades(DISCIPLINE_ID, null).getFirst();

        assertThat(row.examScore()).isNull();
        assertThat(row.examGrade()).hasToString("0.00");
        assertThat(row.finalGrade()).hasToString("3.00");
    }
}
