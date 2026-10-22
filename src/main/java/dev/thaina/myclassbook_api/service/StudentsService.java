package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.students.StudentsCreateRequest;
import dev.thaina.myclassbook_api.dto.students.StudentsResponse;
import dev.thaina.myclassbook_api.dto.students.StudentsUpdateRequest;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.StudentsMapper;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StudentsService {

    private final StudentsRepository studentsRepository;
    private final StudentsMapper studentsMapper;

    public StudentsService(StudentsRepository studentsRepository, StudentsMapper studentsMapper) {
        this.studentsRepository = studentsRepository;
        this.studentsMapper = studentsMapper;
    }

    @Transactional(readOnly = true)
    public List<StudentsResponse> findAll() {
        return studentsRepository.findAll()
                .stream()
                .map(studentsMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public StudentsResponse findById(Long id) {
        return studentsMapper.toResponse(getStudent(id));
    }

    @Transactional
    public StudentsResponse create(StudentsCreateRequest request) {
        Students student = studentsMapper.toEntity(request);
        return studentsMapper.toResponse(studentsRepository.save(student));
    }

    @Transactional
    public StudentsResponse update(Long id, StudentsUpdateRequest request) {
        Students student = getStudent(id);
        studentsMapper.updateEntity(student, request);
        return studentsMapper.toResponse(student);
    }

    @Transactional
    public void delete(Long id) {
        studentsRepository.delete(getStudent(id));
    }

    private Students getStudent(Long id) {
        return studentsRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id " + id));
    }
}
