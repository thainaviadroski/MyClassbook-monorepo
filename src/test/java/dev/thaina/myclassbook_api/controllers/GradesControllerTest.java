package dev.thaina.myclassbook_api.controllers;

import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.mappers.GradesMapper;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.GradesRepository;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import dev.thaina.myclassbook_api.service.GradesService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.Optional;

import static dev.thaina.myclassbook_api.support.GradeFixtures.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Real GradesService and GradesMapper; only the repositories are mocked
@WebMvcTest(GradesController.class)
@Import({GradesService.class, GradesMapper.class})
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:4200")
class GradesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GradesRepository gradesRepository;
    @MockitoBean
    private StudentsRepository studentsRepository;
    @MockitoBean
    private DisciplinesRepository disciplinesRepository;

    private Students student;

    @BeforeEach
    void setUp() {
        student = student();
        when(studentsRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student));
        when(disciplinesRepository.existsByIdAndStudentsId(DISCIPLINE_ID, STUDENT_ID)).thenReturn(true);
        when(gradesRepository.sumGrades(anyLong(), anyLong(), anyInt(), any(), anyLong())).thenReturn(BigDecimal.ZERO);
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

    private ResultActions postGrade(String type, String grade, String period) throws Exception {
        String body = """
                {"studentId": %d, "disciplineId": %d, "grade": %s, "type": "%s", "period": %s}
                """.formatted(STUDENT_ID, DISCIPLINE_ID, grade, type, period);
        return mockMvc.perform(post("/api/v1/grades").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void examEightWithExamGradeSixReturnsWeightedGrade() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("EXAM", "8", "1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.grade").value(8))
                .andExpect(jsonPath("$.period").value(1))
                .andExpect(jsonPath("$.weightedGrade").value(4.8));
    }

    @Test
    void examAboveTenIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("EXAM", "10.5", "1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.grade").exists());
    }

    @Test
    void periodAboveFourIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("EXAM", "8", "5")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.period").exists());
    }

    @Test
    void examWithoutPeriodIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("EXAM", "8", "null")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("period is required")));
    }

    @Test
    void secondExamInThePeriodIsRejected() throws Exception {
        withDiscipline("6", "4", "10");
        when(gradesRepository.existsByStudentIdAndDisciplineIdAndPeriodAndTypeAndIdNot(
                STUDENT_ID, DISCIPLINE_ID, 1, GradeType.EXAM, -1L)).thenReturn(true);

        postGrade("EXAM", "7", "1")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("already has an EXAM grade")));
    }

    @Test
    void patchExamFromEightToNine() throws Exception {
        Disciplines discipline = withDiscipline("6", "4", "10");
        when(gradesRepository.findById(10L))
                .thenReturn(Optional.of(grade(10L, student, discipline, GradeType.EXAM, "8")));

        mockMvc.perform(patch("/api/v1/grades/10").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grade\": 9}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grade").value(9))
                .andExpect(jsonPath("$.weightedGrade").value(5.4));
    }

    @Test
    void worksAboveAcademicWorksGradeAreRejected() throws Exception {
        withDiscipline("6", "4", "10");
        when(gradesRepository.sumGrades(anyLong(), anyLong(), anyInt(), eq(GradeType.ACADEMIC_WORK_TYPES), anyLong()))
                .thenReturn(bd("3"));

        postGrade("ASSIGNMENT", "1.5", "1")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("academicWorksGrade")));
    }

    @Test
    void recoveryWithoutPeriodIsAccepted() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("RECOVERY", "8", "null")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.period").value(nullValue()))
                .andExpect(jsonPath("$.weightedGrade").value(8.0));
    }
}
