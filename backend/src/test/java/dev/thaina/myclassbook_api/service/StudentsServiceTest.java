package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.students.StudentsCreateRequest;
import dev.thaina.myclassbook_api.dto.students.StudentsResponse;
import dev.thaina.myclassbook_api.dto.students.StudentsUpdateRequest;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.exceptions.InvalidFileException;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.StudentsMapper;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class StudentsServiceTest {

    @Mock
    private StudentsRepository repository;
    @Mock
    private DisciplinesRepository disciplinesRepository;

    private final Students student = Students.builder().id(1L).name("Ana").ra("RA1").build();

    private StudentsService service() {
        return new StudentsService(repository, new StudentsMapper(), disciplinesRepository);
    }

    @Test
    void listsStudents() {
        when(repository.findAll()).thenReturn(List.of(student));

        assertThat(service().findAll()).extracting(StudentsResponse::ra).containsExactly("RA1");
    }

    @Test
    void findsStudentById() {
        when(repository.findById(1L)).thenReturn(Optional.of(student));

        assertThat(service().findById(1L).name()).isEqualTo("Ana");
    }

    @Test
    void reportsMissingStudent() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Student not found with id 99");
    }

    @Test
    void createsStudentAndReturnsThePersistedId() {
        when(repository.save(any(Students.class))).thenAnswer(invocation -> {
            Students created = invocation.getArgument(0);
            created.setId(1L);
            return created;
        });

        var response = service().create(new StudentsCreateRequest("Ana", "RA1"));

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("Ana");
        assertThat(response.ra()).isEqualTo("RA1");
    }

    @Test
    void updatesOnlyTheProvidedField() {
        when(repository.findById(1L)).thenReturn(Optional.of(student));

        var response = service().update(1L, new StudentsUpdateRequest("Ana Silva", null));

        assertThat(response.name()).isEqualTo("Ana Silva");
        assertThat(response.ra()).isEqualTo("RA1");
        assertThat(student.getName()).isEqualTo("Ana Silva");
    }

    @Test
    void deletesTheRequestedStudent() {
        when(repository.findById(1L)).thenReturn(Optional.of(student));

        service().delete(1L);

        verify(repository).delete(student);
    }

    @Test
    void importsNewStudentsAndReusesExistingStudentsInCsvOrder() {
        Disciplines discipline = Disciplines.builder().id(10L).build();
        when(disciplinesRepository.findById(10L)).thenReturn(Optional.of(discipline));
        when(repository.findByRaIn(Set.of("RA1", "RA2"))).thenReturn(List.of(student));
        Students saved = Students.builder().id(2L).name("João").ra("RA2").build();
        when(repository.saveAll(any())).thenAnswer(invocation -> {
            Iterable<Students> pending = invocation.getArgument(0);
            assertThat(pending).singleElement().satisfies(created -> {
                assertThat(created.getRa()).isEqualTo("RA2");
                assertThat(created.getName()).isEqualTo("João");
            });
            return List.of(saved);
        });

        var result = service().importCsv(10L,
                csv("students.csv", "\uFEFFra;name\n RA2 ; \"João\"\nRA1,Ana from CSV\nRA2,Duplicate\n"));

        assertThat(result).extracting(StudentsResponse::id).containsExactly(2L, 1L);
        assertThat(result).extracting(StudentsResponse::name).containsExactly("João", "Ana");
        assertThat(discipline.getStudents()).containsExactlyInAnyOrder(saved, student);
    }

    @Test
    void rejectsImportForMissingDiscipline() {
        when(disciplinesRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().importCsv(99L, csv("students.csv", "RA1,Ana")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Discipline not found with id 99");
        verifyNoInteractions(repository);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            students.csv | '' | CSV file is empty
            students.txt | RA1,Ana | File must have .csv extension
            students.csv | ra,name | CSV file has no students
            students.csv | RA1,Ana,extra | Line 1: expected 2 columns (ra, name)
            students.csv | RA1, | Line 1: ra and name are required
            students.csv | 123456789012345678901,Ana | Line 1: ra must have at most 20 characters
            """)
    void rejectsInvalidCsvBeforeAccessingStudents(String filename, String content, String message) {
        when(disciplinesRepository.findById(10L)).thenReturn(Optional.of(Disciplines.builder().id(10L).build()));

        assertThatThrownBy(() -> service().importCsv(10L, csv(filename, content)))
                .isInstanceOf(InvalidFileException.class)
                .hasMessage(message);
        verifyNoInteractions(repository);
    }

    private MockMultipartFile csv(String filename, String content) {
        return new MockMultipartFile("file", filename, "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }
}
