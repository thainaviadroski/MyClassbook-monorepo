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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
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
    @DisplayName("POST /grades exam 8 with exam grade 6 returns 201 and weighted grade 4.8")
    void examEightWithExamGradeSixReturnsWeightedGrade() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("EXAM", "8", "1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.grade").value(8))
                .andExpect(jsonPath("$.period").value(1))
                .andExpect(jsonPath("$.weightedGrade").value(4.8));
    }

    @Test
    @DisplayName("POST /grades with a grade above 10 returns 400")
    void examAboveTenIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("EXAM", "10.5", "1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.grade").exists());
    }

    @Test
    @DisplayName("POST /grades with a period above 4 returns 400")
    void periodAboveFourIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("EXAM", "8", "5")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.period").exists());
    }

    @Test
    @DisplayName("POST /grades exam without period returns 422")
    void examWithoutPeriodIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("EXAM", "8", "null")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("period is required")));
    }

    @Test
    @DisplayName("POST /grades second exam in the same period returns 422")
    void secondExamInThePeriodIsRejected() throws Exception {
        withDiscipline("6", "4", "10");
        when(gradesRepository.existsByStudentIdAndDisciplineIdAndPeriodAndTypeAndIdNot(
                STUDENT_ID, DISCIPLINE_ID, 1, GradeType.EXAM, -1L)).thenReturn(true);

        postGrade("EXAM", "7", "1")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("already has an EXAM grade")));
    }

    @Test
    @DisplayName("PATCH /grades/{id} exam from 8 to 9 returns weighted grade 5.4")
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
    @DisplayName("POST /grades academic work exceeding the period limit returns 422")
    void worksAboveAcademicWorksGradeAreRejected() throws Exception {
        Disciplines discipline = withDiscipline("6", "4", "10");
        when(gradesRepository.findByStudentIdAndDisciplineId(STUDENT_ID, DISCIPLINE_ID))
                .thenReturn(List.of(grade(50L, student, discipline, GradeType.PROJECT, "3", 1)));

        postGrade("ASSIGNMENT", "1.5", "1")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("academicWorksGrade")));
    }

    @Test
    @DisplayName("POST /grades academic work with formula returns 201 with the formula and its result as weighted grade")
    void workWithFormulaIsAccepted() throws Exception {
        withDiscipline("6", "4", "10");

        mockMvc.perform(post("/api/v1/grades").contentType(MediaType.APPLICATION_JSON).content("""
                        {"studentId": %d, "disciplineId": %d, "grade": 8, "type": "ASSIGNMENT", "period": 1,
                         "formula": "grade / 10 * academicWorksGrade / 2"}
                        """.formatted(STUDENT_ID, DISCIPLINE_ID)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.grade").value(8))
                .andExpect(jsonPath("$.formula").value("grade / 10 * academicWorksGrade / 2"))
                .andExpect(jsonPath("$.weightedGrade").value(1.6));
    }

    @Test
    @DisplayName("POST /grades with an invalid formula returns 422 explaining the error")
    void invalidFormulaIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        mockMvc.perform(post("/api/v1/grades").contentType(MediaType.APPLICATION_JSON).content("""
                        {"studentId": %d, "disciplineId": %d, "grade": 8, "type": "ASSIGNMENT", "period": 1,
                         "formula": "grade * bonus"}
                        """.formatted(STUDENT_ID, DISCIPLINE_ID)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("Unknown variable 'bonus'")));
    }

    @Test
    @DisplayName("POST /grades with a formula longer than 200 characters returns 400")
    void tooLongFormulaIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        mockMvc.perform(post("/api/v1/grades").contentType(MediaType.APPLICATION_JSON).content("""
                        {"studentId": %d, "disciplineId": %d, "grade": 8, "type": "ASSIGNMENT", "period": 1,
                         "formula": "%s"}
                        """.formatted(STUDENT_ID, DISCIPLINE_ID, "grade" + " + 1".repeat(50))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.formula").exists());
    }

    @Test
    @DisplayName("POST /grades work with composition returns 201 with the calculated grade and the breakdown")
    void workWithCompositionIsAccepted() throws Exception {
        withDiscipline("6", "4", "10");

        mockMvc.perform(post("/api/v1/grades").contentType(MediaType.APPLICATION_JSON).content("""
                        {"studentId": %d, "disciplineId": %d, "type": "PROJECT", "period": 1,
                         "formula": "grade / 10 * academicWorksGrade",
                         "composition": {"writtenScore": 7, "presentationScore": null,
                                         "writtenWeight": 0.6, "presentationWeight": 0.4,
                                         "requirementMode": "WRITTEN_REQUIRED_ONLY",
                                         "missingPartPolicy": "FIXED_WEIGHT"}}
                        """.formatted(STUDENT_ID, DISCIPLINE_ID)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.grade").value(4.2))
                .andExpect(jsonPath("$.weightedGrade").value(1.7))
                .andExpect(jsonPath("$.composition.outcome").value("OPTIONAL_MISSING_FIXED_WEIGHT"))
                .andExpect(jsonPath("$.composition.presentationScore").value(nullValue()))
                .andExpect(jsonPath("$.composition.reason", containsString("Presentation not done")));
    }

    @Test
    @DisplayName("POST /grades with a composition score above 10 returns 400")
    void compositionScoreAboveTenIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        mockMvc.perform(post("/api/v1/grades").contentType(MediaType.APPLICATION_JSON).content("""
                        {"studentId": %d, "disciplineId": %d, "type": "ASSIGNMENT", "period": 1,
                         "composition": {"writtenScore": 10.5, "presentationScore": 5,
                                         "writtenWeight": 0.6, "presentationWeight": 0.4,
                                         "requirementMode": "BOTH_REQUIRED"}}
                        """.formatted(STUDENT_ID, DISCIPLINE_ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields['composition.writtenScore']").exists());
    }

    @Test
    @DisplayName("POST /grades with an invalid composition rule returns 422")
    void compositionPolicyWithBothRequiredIsRejected() throws Exception {
        withDiscipline("6", "4", "10");

        mockMvc.perform(post("/api/v1/grades").contentType(MediaType.APPLICATION_JSON).content("""
                        {"studentId": %d, "disciplineId": %d, "type": "ASSIGNMENT", "period": 1,
                         "composition": {"writtenScore": 1, "presentationScore": 1,
                                         "writtenWeight": 0.6, "presentationWeight": 0.4,
                                         "requirementMode": "BOTH_REQUIRED", "missingPartPolicy": "FIXED_WEIGHT"}}
                        """.formatted(STUDENT_ID, DISCIPLINE_ID)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("does not apply to BOTH_REQUIRED")));
    }

    @Test
    @DisplayName("POST /grades recovery without period returns 201")
    void recoveryWithoutPeriodIsAccepted() throws Exception {
        withDiscipline("6", "4", "10");

        postGrade("RECOVERY", "8", "null")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.period").value(nullValue()))
                .andExpect(jsonPath("$.weightedGrade").value(8.0));
    }
}
