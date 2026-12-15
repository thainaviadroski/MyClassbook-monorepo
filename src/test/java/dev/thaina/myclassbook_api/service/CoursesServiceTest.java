package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.courses.CoursesCreateRequest;
import dev.thaina.myclassbook_api.dto.courses.CoursesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Courses;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.CoursesMapper;
import dev.thaina.myclassbook_api.mappers.DisciplinesMapper;
import dev.thaina.myclassbook_api.repositories.CoursesRepository;
import org.springframework.data.jpa.domain.Specification;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CoursesServiceTest {

    @Mock
    private CoursesRepository repository;

    private final Courses course = Courses.builder().id(1L).course("Computer Science")
            .university("Example University").createBy("Teacher").build();

    private CoursesService service() {
        return new CoursesService(repository, new CoursesMapper(new DisciplinesMapper()));
    }

    @Test
    void includesDisciplinesInTheCourseList() {
        course.getDisciplines().add(Disciplines.builder()
                .id(10L).course(course).discipline("Algorithms").build());
        when(repository.findAll(ArgumentMatchers.<Specification<Courses>>any()))
                .thenReturn(List.of(course));

        assertThat(service().findAll("Computer", "Example")).singleElement().satisfies(response -> {
            assertThat(response.id()).isEqualTo(1L);
            assertThat(response.course()).isEqualTo("Computer Science");
            assertThat(response.disciplines()).singleElement()
                    .satisfies(discipline -> assertThat(discipline.discipline()).isEqualTo("Algorithms"));
        });
    }

    @Test
    void findsCourseById() {
        when(repository.findById(1L)).thenReturn(Optional.of(course));

        assertThat(service().findById(1L).course()).isEqualTo("Computer Science");
    }

    @Test
    void reportsMissingCourse() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Course not found with id 99");
    }

    @Test
    void createsCourseAndReturnsThePersistedId() {
        when(repository.save(any(Courses.class))).thenAnswer(invocation -> {
            Courses created = invocation.getArgument(0);
            assertThat(created.getCreateBy()).isEqualTo("Teacher");
            created.setId(1L);
            return created;
        });

        var response = service().create(new CoursesCreateRequest("Computer Science", "Example University", "Teacher"));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.course()).isEqualTo("Computer Science");
        assertThat(response.university()).isEqualTo("Example University");
    }

    @Test
    void updatesOnlyTheProvidedFieldAndFlushesTheChange() {
        when(repository.findById(1L)).thenReturn(Optional.of(course));
        when(repository.saveAndFlush(course)).thenReturn(course);

        var response = service().update(1L, new CoursesUpdateRequest("Software Engineering", null));

        assertThat(response.course()).isEqualTo("Software Engineering");
        assertThat(response.university()).isEqualTo("Example University");
        verify(repository).saveAndFlush(course);
    }

    @Test
    void deletesTheRequestedCourse() {
        when(repository.findById(1L)).thenReturn(Optional.of(course));

        service().delete(1L);

        verify(repository).delete(course);
    }
}
