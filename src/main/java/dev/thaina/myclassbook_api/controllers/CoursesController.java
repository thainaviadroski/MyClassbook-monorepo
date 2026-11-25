package dev.thaina.myclassbook_api.controllers;

import dev.thaina.myclassbook_api.dto.courses.CoursesCreateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesResponse;
import dev.thaina.myclassbook_api.dto.courses.CoursesUpdateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesWithDisciplinesResponse;
import dev.thaina.myclassbook_api.service.CoursesService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("api/v1/courses")
public class CoursesController {

    private final CoursesService coursesService;

    public CoursesController(CoursesService coursesService) {
        this.coursesService = coursesService;
    }

    @GetMapping
    public ResponseEntity<List<CoursesWithDisciplinesResponse>> findAll(
            @RequestParam(required = false) String course,
            @RequestParam(required = false) String university) {
        return ResponseEntity.ok(coursesService.findAll(course, university));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CoursesResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(coursesService.findById(id));
    }

    @PostMapping
    public ResponseEntity<CoursesResponse> create(@RequestBody @Valid CoursesCreateRequest request) {
        CoursesResponse response = coursesService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<CoursesResponse> update(@PathVariable Long id,
                                                  @RequestBody @Valid CoursesUpdateRequest request) {
        return ResponseEntity.ok(coursesService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        coursesService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
