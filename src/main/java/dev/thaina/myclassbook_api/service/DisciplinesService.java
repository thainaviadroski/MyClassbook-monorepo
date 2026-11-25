package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesCreateRequest;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesResponse;
import dev.thaina.myclassbook_api.dto.disciplines.DisciplinesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.DisciplinesMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.specifications.DisciplinesSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DisciplinesService {

    private static final Logger log = LoggerFactory.getLogger(DisciplinesService.class);

    private final DisciplinesRepository disciplinesRepository;
    private final DisciplinesMapper disciplinesMapper;
    private final CoursesRepository coursesRepository;

    public DisciplinesService(DisciplinesRepository disciplinesRepository, DisciplinesMapper disciplinesMapper,
                              CoursesRepository coursesRepository) {
        this.disciplinesRepository = disciplinesRepository;
        this.disciplinesMapper = disciplinesMapper;
        this.coursesRepository = coursesRepository;
    }

    @Transactional(readOnly = true)
    public List<DisciplinesResponse> findAll(String discipline, String academicTerm, Long courseId) {
        List<DisciplinesResponse> disciplines = disciplinesRepository
                .findAll(DisciplinesSpecifications.withFilters(discipline, academicTerm, courseId))
                .stream()
                .map(disciplinesMapper::toResponse)
                .toList();
        log.info("event=DISCIPLINES_LISTED count={} courseId={} filteredByName={} filteredByTerm={}",
                disciplines.size(), courseId, discipline != null, academicTerm != null);
        return disciplines;
    }

    @Transactional(readOnly = true)
    public DisciplinesResponse findById(Long id) {
        DisciplinesResponse discipline = disciplinesMapper.toResponse(getDiscipline(id));
        log.info("event=DISCIPLINE_VIEWED disciplineId={}", id);
        return discipline;
    }

    @Transactional
    public DisciplinesResponse create(DisciplinesCreateRequest request) {
        Disciplines discipline = disciplinesRepository.save(
                disciplinesMapper.toEntity(request, getCourse(request.courseId())));
        log.info("event=DISCIPLINE_CREATED disciplineId={} courseId={}", discipline.getId(), request.courseId());
        return disciplinesMapper.toResponse(discipline);
    }

    @Transactional
    public DisciplinesResponse update(Long id, DisciplinesUpdateRequest request) {
        Disciplines discipline = getDiscipline(id);
        disciplinesMapper.updateEntity(discipline, request);
        if (request.courseId() != null) {
            discipline.setCourse(getCourse(request.courseId()));
        }
        log.info("event=DISCIPLINE_UPDATED disciplineId={} newCourseId={}", id, request.courseId());
        return disciplinesMapper.toResponse(discipline);
    }

    @Transactional
    public void delete(Long id) {
        disciplinesRepository.delete(getDiscipline(id));
        log.info("event=DISCIPLINE_DELETED disciplineId={}", id);
    }

    private Disciplines getDiscipline(Long id) {
        return disciplinesRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("event=DISCIPLINE_NOT_FOUND disciplineId={}", id);
                    return new ResourceNotFoundException("Discipline not found with id " + id);
                });
    }

    private Courses getCourse(Long id) {
        return coursesRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("event=COURSE_NOT_FOUND courseId={}", id);
                    return new ResourceNotFoundException("Course not found with id " + id);
                });
    }
}
