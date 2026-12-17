package dev.thaina.myclassbook_api.controllers;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.dto.grades.StudentFinalGradeResponse;
import dev.thaina.myclassbook_api.dto.students.StudentsResponse;
import dev.thaina.myclassbook_api.service.DisciplinesService;
import dev.thaina.myclassbook_api.service.GradesService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("api/v1/disciplines")
public class DisciplinesController {

    private final DisciplinesService disciplinesService;
    private final GradesService gradesService;

    public DisciplinesController(DisciplinesService disciplinesService, GradesService gradesService) {
        this.disciplinesService = disciplinesService;
        this.gradesService = gradesService;
    }

    @GetMapping
    public ResponseEntity<List<DisciplinesResponse>> findAll(
            @RequestParam(required = false) String discipline,
            @RequestParam(required = false) String academicTerm,
            @RequestParam(required = false) Long courseId) {
        return ResponseEntity.ok(disciplinesService.findAll(discipline, academicTerm, courseId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DisciplinesResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(disciplinesService.findById(id));
    }


    @PostMapping
    public ResponseEntity<DisciplinesResponse> create(@RequestBody @Valid DisciplinesCreateRequest request) {
        DisciplinesResponse response = disciplinesService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<DisciplinesResponse> update(@PathVariable Long id,
                                                      @RequestBody @Valid DisciplinesUpdateRequest request) {
        return ResponseEntity.ok(disciplinesService.update(id, request));
    }

    // Final grade of each enrolled student (or only of studentId), calculated with the discipline's grade limits
    @GetMapping("/{id}/final-grades")
    public ResponseEntity<List<StudentFinalGradeResponse>> finalGrades(@PathVariable Long id,
                                                                       @RequestParam(required = false) Long studentId) {
        return ResponseEntity.ok(gradesService.finalGrades(id, studentId));
    }

    // Students enrolled in the discipline (giving a grade enrolls the student automatically)
    @GetMapping("/{id}/students")
    public ResponseEntity<List<StudentsResponse>> findStudents(@PathVariable Long id) {
        return ResponseEntity.ok(disciplinesService.findStudents(id));
    }

    @PostMapping("/{id}/students/{studentId}")
    public ResponseEntity<StudentsResponse> enrollStudent(@PathVariable Long id, @PathVariable Long studentId) {
        return ResponseEntity.ok(disciplinesService.enrollStudent(id, studentId));
    }

    @DeleteMapping("/{id}/students/{studentId}")
    public ResponseEntity<Void> unenrollStudent(@PathVariable Long id, @PathVariable Long studentId) {
        disciplinesService.unenrollStudent(id, studentId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        disciplinesService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
