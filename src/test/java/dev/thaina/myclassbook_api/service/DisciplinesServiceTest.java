package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.exceptions.BusinessRuleException;
import dev.thaina.myclassbook_api.mappers.DisciplinesMapper;
import dev.thaina.myclassbook_api.mappers.StudentsMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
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

import java.util.List;
import java.util.Optional;

import static dev.thaina.myclassbook_api.support.GradeFixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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

    private DisciplinesService service;

    @BeforeEach
    void setUp() {
        service = new DisciplinesService(disciplinesRepository, new DisciplinesMapper(), coursesRepository,
                studentsRepository, new StudentsMapper(), gradesRepository);
        // Student with exam score 8 and a work of 3: 4.80 + 3.00 = 7.80 with examGrade 6
        Disciplines discipline = discipline("6", "4", "10");
        Students student = student();
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(discipline));
        when(disciplinesRepository.saveAndFlush(any(Disciplines.class))).thenAnswer(inv -> inv.getArgument(0));
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(
                grade(10L, student, discipline, GradeType.EXAM, "8"),
                grade(11L, student, discipline, GradeType.ASSIGNMENT, "3")));
    }

    private DisciplinesUpdateRequest limits(String finalGrade, String examGrade, String worksGrade) {
        return new DisciplinesUpdateRequest(null, null, null, null, bd(finalGrade), bd(examGrade), bd(worksGrade));
    }

    @Test
    void reducingFinalGradeBelowAStudentTotalIsRejected() {
        // works limit 1 < 3 and total 7.80 > finalGrade 7
        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, limits("7", "6", "1")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("would leave 1 student(s) out of the limits")
                .hasMessageContaining("1 above academicWorksGrade")
                .hasMessageContaining("1 above finalGrade");
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
    void reducingFinalGradeBelowTheDistributionIsRejected() {
        // examGrade 6 + academicWorksGrade 4 no longer fit in finalGrade 7
        assertThatThrownBy(() -> service.update(DISCIPLINE_ID, limits("7", null, null)))
                .isInstanceOf(BusinessRuleException.class);
        verify(disciplinesRepository, never()).saveAndFlush(any());
    }

    @Test
    void changingExamGradeWhenGradesStillFitIsAccepted() {
        DisciplinesResponse response = service.update(DISCIPLINE_ID, limits(null, "5", null));

        assertThat(response.examGrade()).isEqualByComparingTo("5");
    }
}
