package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.courses.CoursesCreateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesResponse;
import dev.thaina.myclassbook_api.dto.courses.CoursesUpdateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesWithDisciplinesResponse;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.CoursesMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
import dev.thaina.myclassbook_api.specifications.CoursesSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CoursesService {

    private static final Logger log = LoggerFactory.getLogger(CoursesService.class);

    private final CoursesRepository coursesRepository;
    private final CoursesMapper coursesMapper;

    public CoursesService(CoursesRepository coursesRepository, CoursesMapper coursesMapper) {
        this.coursesRepository = coursesRepository;
        this.coursesMapper = coursesMapper;
    }

    @Transactional(readOnly = true)
    public List<CoursesWithDisciplinesResponse> findAll(String course, String university) {
        List<CoursesWithDisciplinesResponse> courses = coursesRepository
                .findAll(CoursesSpecifications.withFilters(course, university))
                .stream()
                .map(coursesMapper::toResponseWithDisciplines)
                .toList();
        log.info("event=COURSES_LISTED count={} filtered={}", courses.size(), course != null || university != null);
        return courses;
    }

    @Transactional(readOnly = true)
    public CoursesResponse findById(Long id) {
        CoursesResponse course = coursesMapper.toResponse(getCourse(id));
        log.info("event=COURSE_VIEWED courseId={}", id);
        return course;
    }

    @Transactional
    public CoursesResponse create(CoursesCreateRequest request) {
        Courses course = coursesRepository.save(coursesMapper.toEntity(request));
        log.info("event=COURSE_CREATED courseId={}", course.getId());
        return coursesMapper.toResponse(course);
    }

    @Transactional
    public CoursesResponse update(Long id, CoursesUpdateRequest request) {
        Courses course = getCourse(id);
        coursesMapper.updateEntity(course, request);
        CoursesResponse response = coursesMapper.toResponse(coursesRepository.saveAndFlush(course));
        log.info("event=COURSE_UPDATED courseId={}", id);
        return response;
    }

    @Transactional
    public void delete(Long id) {
        coursesRepository.delete(getCourse(id));
        log.info("event=COURSE_DELETED courseId={}", id);
    }

    private Courses getCourse(Long id) {
        return coursesRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("event=COURSE_NOT_FOUND courseId={}", id);
                    return new ResourceNotFoundException("Course not found with id " + id);
                });
    }
}
