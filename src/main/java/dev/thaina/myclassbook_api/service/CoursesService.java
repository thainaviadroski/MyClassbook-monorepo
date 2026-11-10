package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.courses.CoursesCreateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesResponse;
import dev.thaina.myclassbook_api.dto.courses.CoursesUpdateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesWithDisciplinesResponse;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.CoursesMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CoursesService {

    private final CoursesRepository coursesRepository;
    private final CoursesMapper coursesMapper;

    public CoursesService(CoursesRepository coursesRepository, CoursesMapper coursesMapper) {
        this.coursesRepository = coursesRepository;
        this.coursesMapper = coursesMapper;
    }

    @Transactional(readOnly = true)
    public List<CoursesWithDisciplinesResponse> findAll() {
        return coursesRepository.findAll()
                .stream()
                .map(coursesMapper::toResponseWithDisciplines)
                .toList();
    }

    @Transactional(readOnly = true)
    public CoursesResponse findById(Long id) {
        return coursesMapper.toResponse(getCourse(id));
    }

    @Transactional
    public CoursesResponse create(CoursesCreateRequest request) {
        Courses course = coursesMapper.toEntity(request);
        return coursesMapper.toResponse(coursesRepository.save(course));
    }

    @Transactional
    public CoursesResponse update(Long id, CoursesUpdateRequest request) {
        Courses course = getCourse(id);
        coursesMapper.updateEntity(course, request);
        return coursesMapper.toResponse(coursesRepository.saveAndFlush(course));
    }

    @Transactional
    public void delete(Long id) {
        coursesRepository.delete(getCourse(id));
    }

    private Courses getCourse(Long id) {
        return coursesRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found with id " + id));
    }
}
