package dev.thaina.myclassbook_api.controllers;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.service.DisciplinesService;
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

    public DisciplinesController(DisciplinesService disciplinesService) {
        this.disciplinesService = disciplinesService;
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

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        disciplinesService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
