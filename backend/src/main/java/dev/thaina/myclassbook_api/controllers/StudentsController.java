package dev.thaina.myclassbook_api.controllers;

import dev.thaina.myclassbook_api.dto.students.StudentsCreateRequest;
import dev.thaina.myclassbook_api.dto.students.StudentsResponse;
import dev.thaina.myclassbook_api.dto.students.StudentsUpdateRequest;
import dev.thaina.myclassbook_api.service.StudentsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("api/v1/students")
public class StudentsController {

    private final StudentsService studentsService;

    public StudentsController(StudentsService studentsService) {
        this.studentsService = studentsService;
    }

    @GetMapping
    public ResponseEntity<List<StudentsResponse>> findAll() {
        return ResponseEntity.ok(studentsService.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<StudentsResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(studentsService.findById(id));
    }

    @PostMapping
    public ResponseEntity<StudentsResponse> create(@RequestBody @Valid StudentsCreateRequest request) {
        StudentsResponse response = studentsService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<StudentsResponse>> importCsv(@RequestParam("disciplineId") Long disciplineId,
                                                            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(studentsService.importCsv(disciplineId, file));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<StudentsResponse> update(@PathVariable Long id,
                                                   @RequestBody @Valid StudentsUpdateRequest request) {
        return ResponseEntity.ok(studentsService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        studentsService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
