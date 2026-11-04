package dev.thaina.myclassbook_api.mappers;

import dev.thaina.myclassbook_api.dto.courses.CoursesCreateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesResponse;
import dev.thaina.myclassbook_api.dto.courses.CoursesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Courses;
import org.springframework.stereotype.Component;

@Component
public class CoursesMapper {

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

    public void updateEntity(Courses entity, CoursesUpdateRequest request) {
        if (request.course() != null) {
            entity.setCourse(request.course());
        }
        if (request.university() != null) {
            entity.setUniversity(request.university());
        }
    }
}
