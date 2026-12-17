package dev.thaina.myclassbook_api.controllers;

import dev.thaina.myclassbook_api.dto.grades.GradesCreateRequest;
import dev.thaina.myclassbook_api.dto.grades.GradesResponse;
import dev.thaina.myclassbook_api.dto.grades.GradesUpdateRequest;
import dev.thaina.myclassbook_api.service.GradesService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("api/v1/grades")
public class GradesController {

    private final GradesService gradesService;

    public GradesController(GradesService gradesService) {
        this.gradesService = gradesService;
    }

    @GetMapping
    public ResponseEntity<List<GradesResponse>> findAll(@RequestParam(required = false) Long studentId,
                                                       @RequestParam(required = false) Long disciplineId) {
        return ResponseEntity.ok(gradesService.findAll(studentId, disciplineId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<GradesResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(gradesService.findById(id));
    }

    @PostMapping
    public ResponseEntity<GradesResponse> create(@RequestBody @Valid GradesCreateRequest request) {
        GradesResponse response = gradesService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PatchMapping("/{id}")
    public ResponseEntity<GradesResponse> update(@PathVariable Long id,
                                                @RequestBody @Valid GradesUpdateRequest request) {
        return ResponseEntity.ok(gradesService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        gradesService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
