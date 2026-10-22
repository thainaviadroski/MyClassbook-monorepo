package dev.thaina.myclassbook_api.mappers;

import dev.thaina.myclassbook_api.dto.students.StudentsCreateRequest;
import dev.thaina.myclassbook_api.dto.students.StudentsResponse;
import dev.thaina.myclassbook_api.dto.students.StudentsUpdateRequest;
import dev.thaina.myclassbook_api.entities.Students;
import org.springframework.stereotype.Component;

@Component
public class StudentsMapper {

    public Students toEntity(StudentsCreateRequest request) {
        return Students.builder()
                .name(request.name())
                .ra(request.ra())
                .build();
    }

    public StudentsResponse toResponse(Students entity) {
        return new StudentsResponse(
                entity.getId(),
                entity.getName(),
                entity.getRa(),
                entity.getCreated()
        );
    }

    public void updateEntity(Students entity, StudentsUpdateRequest request) {
        if (request.name() != null) {
            entity.setName(request.name());
        }
        if (request.ra() != null) {
            entity.setRa(request.ra());
        }
    }
}
