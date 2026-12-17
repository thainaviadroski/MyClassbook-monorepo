package dev.thaina.myclassbook_api.mappers;

import dev.thaina.myclassbook_api.dto.courses.CoursesCreateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesResponse;
import dev.thaina.myclassbook_api.dto.courses.CoursesUpdateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesWithDisciplinesResponse;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import org.springframework.stereotype.Component;

import java.util.Comparator;

@Component
public class CoursesMapper {

    private final DisciplinesMapper disciplinesMapper;

    public CoursesMapper(DisciplinesMapper disciplinesMapper) {
        this.disciplinesMapper = disciplinesMapper;
    }

    public Courses toEntity(CoursesCreateRequest request) {
        return Courses.builder()
                .course(request.course())
                .university(request.university())
                .createBy(request.createBy())
                .build();
    }

    public CoursesResponse toResponse(Courses entity) {
        return new CoursesResponse(
                entity.getId(),
                entity.getCourse(),
                entity.getUniversity(),
                entity.getCreated(),
                entity.getCreateBy(),
                entity.getUpdated()
        );
    }

    public CoursesWithDisciplinesResponse toResponseWithDisciplines(Courses entity) {
        return new CoursesWithDisciplinesResponse(
                entity.getId(),
                entity.getCourse(),
                entity.getUniversity(),
                entity.getCreated(),
                entity.getCreateBy(),
                entity.getUpdated(),
                entity.getDisciplines()
                        .stream()
                        .sorted(Comparator.comparing(Disciplines::getId))
                        .map(disciplinesMapper::toResponse)
                        .toList()
        );
    }

    public void updateEntity(Courses entity, CoursesUpdateRequest request) {
        if (request.course() != null) {
            entity.setCourse(request.course());
        }
        if (request.university() != null) {
            entity.setUniversity(request.university());
        }
    }
}
