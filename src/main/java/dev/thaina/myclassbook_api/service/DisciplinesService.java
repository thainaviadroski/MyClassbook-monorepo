package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.DisciplinesMapper;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DisciplinesService {

    private final DisciplinesRepository disciplinesRepository;
    private final DisciplinesMapper disciplinesMapper;

    public DisciplinesService(DisciplinesRepository disciplinesRepository, DisciplinesMapper disciplinesMapper) {
        this.disciplinesRepository = disciplinesRepository;
        this.disciplinesMapper = disciplinesMapper;
    }

    @Transactional(readOnly = true)
    public List<DisciplinesResponse> findAll() {
        return disciplinesRepository.findAll()
                .stream()
                .map(disciplinesMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DisciplinesResponse findById(Long id) {
        return disciplinesMapper.toResponse(getDiscipline(id));
    }

    @Transactional
    public DisciplinesResponse create(DisciplinesCreateRequest request) {
        Disciplines discipline = disciplinesMapper.toEntity(request);
        return disciplinesMapper.toResponse(disciplinesRepository.save(discipline));
    }

    @Transactional
    public DisciplinesResponse update(Long id, DisciplinesUpdateRequest request) {
        Disciplines discipline = getDiscipline(id);
        disciplinesMapper.updateEntity(discipline, request);
        return disciplinesMapper.toResponse(discipline);
    }

    @Transactional
    public void delete(Long id) {
        disciplinesRepository.delete(getDiscipline(id));
    }

    private Disciplines getDiscipline(Long id) {
        return disciplinesRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Discipline not found with id " + id));
    }
}
