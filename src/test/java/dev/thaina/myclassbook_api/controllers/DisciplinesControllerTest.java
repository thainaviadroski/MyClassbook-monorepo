package dev.thaina.myclassbook_api.controllers;

import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.entities.enums.GradeType;
import dev.thaina.myclassbook_api.mappers.DisciplinesMapper;
import dev.thaina.myclassbook_api.mappers.GradesMapper;
import dev.thaina.myclassbook_api.mappers.StudentsMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.GradesRepository;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import dev.thaina.myclassbook_api.service.DisciplinesService;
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

import java.util.List;
import java.util.Optional;

import static dev.thaina.myclassbook_api.support.GradeFixtures.*;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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

    @BeforeEach
    void setUp() {
        // examGrade 6, academicWorksGrade 4, finalGrade 10; exam score 8 and a work of 3
        Disciplines discipline = discipline("6", "4", "10");
        Students student = student();
        when(disciplinesRepository.findById(DISCIPLINE_ID)).thenReturn(Optional.of(discipline));
        when(disciplinesRepository.saveAndFlush(any(Disciplines.class))).thenAnswer(inv -> inv.getArgument(0));
        when(gradesRepository.findByDisciplineId(DISCIPLINE_ID)).thenReturn(List.of(
                grade(10L, student, discipline, GradeType.EXAM, "8"),
                grade(11L, student, discipline, GradeType.ASSIGNMENT, "3")));
    }

    @Test
    void finalGradesApplyTheExamWeight() throws Exception {
        mockMvc.perform(get("/api/v1/disciplines/{id}/final-grades", DISCIPLINE_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].studentId").value(STUDENT_ID))
                .andExpect(jsonPath("$[0].examScore").value(8.0))
                .andExpect(jsonPath("$[0].examGrade").value(4.8))
                .andExpect(jsonPath("$[0].academicWorksGrade").value(3.0))
                .andExpect(jsonPath("$[0].finalGrade").value(7.8))
                .andExpect(jsonPath("$[0].maxExamGrade").value(6))
                .andExpect(jsonPath("$[0].maxAcademicWorksGrade").value(4))
                .andExpect(jsonPath("$[0].maxFinalGrade").value(10));
    }

    @Test
    void reducingFinalGradeBelowAStudentTotalIsRejected() throws Exception {
        mockMvc.perform(patch("/api/v1/disciplines/{id}", DISCIPLINE_ID).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"finalGrade\": 7, \"examGrade\": 6, \"academicWorksGrade\": 1}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("1 student(s)")));
    }
}
