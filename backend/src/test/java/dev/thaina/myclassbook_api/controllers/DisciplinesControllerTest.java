package dev.thaina.myclassbook_api.controllers;

import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.mappers.DisciplinesMapper;
import dev.thaina.myclassbook_api.mappers.GradesMapper;
import dev.thaina.myclassbook_api.mappers.StudentsMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.GradeDistributionsRepository;
import dev.thaina.myclassbook_api.repositories.GradesRepository;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import dev.thaina.myclassbook_api.service.DisciplinesService;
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

import java.util.List;
import java.util.Optional;

import static dev.thaina.myclassbook_api.support.GradeFixtures.*;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Real services and mappers; only the repositories are mocked
@WebMvcTest(DisciplinesController.class)
@Import({DisciplinesService.class, GradesService.class, DisciplinesMapper.class, GradesMapper.class,
        StudentsMapper.class})
@TestPropertySource(properties = "app.cors.allowed-origins=http://localhost:4200")
class DisciplinesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DisciplinesRepository disciplinesRepository;
    @MockitoBean
    private CoursesRepository coursesRepository;
    @MockitoBean
    private StudentsRepository studentsRepository;
    @MockitoBean
    private GradesRepository gradesRepository;
    @MockitoBean
    private GradeDistributionsRepository gradeDistributionsRepository;

    @BeforeEach
    void setUp() {
        // SEMESTER, examGrade 6, academicWorksGrade 4, finalGrade 10; period 1: exam score 8 and a work of 3
        Disciplines discipline = discipline("6", "4", "10");
        Students student = student();
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(discipline));
        when(disciplinesRepository.saveAndFlush(any(Disciplines.class))).thenAnswer(inv -> inv.getArgument(0));
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(
                grade(10L, student, discipline, GradeType.EXAM, "8"),
                grade(11L, student, discipline, GradeType.ASSIGNMENT, "3")));
    }

    private static String semester(String finalGrade, String examGrade, String worksGrade) {
        return """
                [{"periodType": "SEMESTER", "period": 1, "finalGrade": %1$s, "examGrade": %2$s, "academicWorksGrade": %3$s},
                 {"periodType": "SEMESTER", "period": 2, "finalGrade": %1$s, "examGrade": %2$s, "academicWorksGrade": %3$s}]
                """.formatted(finalGrade, examGrade, worksGrade);
    }

    @Test
    @DisplayName("GET /disciplines/{id}/final-grades returns each period, the average and recovery info")
    void finalGradesShowEachPeriodAndTheAverage() throws Exception {
        mockMvc.perform(get("/api/v1/disciplines/{id}/final-grades", DISCIPLINE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].studentId").value(STUDENT_ID))
                .andExpect(jsonPath("$[0].periods[0].periodType").value("SEMESTER"))
                .andExpect(jsonPath("$[0].periods[0].examScore").value(8.0))
                .andExpect(jsonPath("$[0].periods[0].examGrade").value(4.8))
                .andExpect(jsonPath("$[0].periods[0].academicWorksGrade").value(3.0))
                .andExpect(jsonPath("$[0].periods[0].finalGrade").value(7.8))
                .andExpect(jsonPath("$[0].periods[0].maxExamGrade").value(6))
                .andExpect(jsonPath("$[0].periods[1].finalGrade").value(0.0))
                .andExpect(jsonPath("$[0].average").value(3.9))
                .andExpect(jsonPath("$[0].recoveryRequired").value(true))
                .andExpect(jsonPath("$[0].maxRecoveryGrade").value(10))
                .andExpect(jsonPath("$[0].finalGrade").value(3.9));
    }

    @Test
    @DisplayName("POST /disciplines with empty gradeDistributions returns 400")
    void createWithEmptyGradeDistributionsIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/disciplines").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"discipline": "Algorithms", "courseId": 5, "codClass": "A1", "academicTerm": "2026/2",
                                 "duration": "ANNUAL", "recoveryGrade": 10, "gradeDistributions": []}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.gradeDistributions").exists());
    }

    @Test
    @DisplayName("POST /disciplines without duration returns 400")
    void createWithoutDurationIsRejected() throws Exception {
        mockMvc.perform(post("/api/v1/disciplines").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"discipline": "Algorithms", "courseId": 5, "codClass": "A1",
                                 "academicTerm": "2026/2", "recoveryGrade": 10}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.duration").exists());
    }

    @Test
    @DisplayName("PATCH /disciplines/{id} with a duration the current distribution does not fit returns 422")
    void patchRejectsADurationTheCurrentDistributionDoesNotFit() throws Exception {
        // The discipline has 2 SEMESTER periods, which a SEMESTER discipline cannot use
        mockMvc.perform(patch("/api/v1/disciplines/{id}", DISCIPLINE_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"duration\": \"SEMESTER\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("cannot use SEMESTER periods")));
    }

    @Test
    @DisplayName("PATCH /disciplines/{id} reducing the works limit below a student's total returns 422")
    void reducingTheWorksLimitBelowAStudentTotalIsRejected() throws Exception {
        mockMvc.perform(patch("/api/v1/disciplines/{id}", DISCIPLINE_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gradeDistributions\": " + semester("7", "6", "1") + "}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("1 student(s)")));
    }

    @Test
    @DisplayName("PATCH /disciplines/{id} returns the updated recovery grade and distribution")
    void patchReturnsTheNewDistribution() throws Exception {
        mockMvc.perform(patch("/api/v1/disciplines/{id}", DISCIPLINE_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recoveryGrade\": 8, \"gradeDistributions\": " + semester("10", "5", "5") + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recoveryGrade").value(8))
                .andExpect(jsonPath("$.gradeDistributions.length()").value(2))
                .andExpect(jsonPath("$.gradeDistributions[1].period").value(2))
                .andExpect(jsonPath("$.gradeDistributions[1].examGrade").value(5));
    }
}
