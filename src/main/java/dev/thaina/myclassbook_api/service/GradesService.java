package dev.thaina.myclassbook_api.service;

import dev.thaina.myclassbook_api.dto.grades.GradesCreateRequest;
import dev.thaina.myclassbook_api.dto.grades.GradesResponse;
import dev.thaina.myclassbook_api.dto.grades.GradesUpdateRequest;
import dev.thaina.myclassbook_api.entities.Disciplines;
import dev.thaina.myclassbook_api.entities.Grades;
import dev.thaina.myclassbook_api.entities.Students;
import dev.thaina.myclassbook_api.exceptions.BusinessRuleException;
import dev.thaina.myclassbook_api.exceptions.ResourceNotFoundException;
import dev.thaina.myclassbook_api.mappers.GradesMapper;
import dev.thaina.myclassbook_api.repositories.DisciplinesRepository;
import dev.thaina.myclassbook_api.repositories.GradesRepository;
import dev.thaina.myclassbook_api.repositories.StudentsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class GradesService {

    private final GradesRepository gradesRepository;
    private final GradesMapper gradesMapper;
    private final StudentsRepository studentsRepository;
    private final DisciplinesRepository disciplinesRepository;

    public GradesService(GradesRepository gradesRepository, GradesMapper gradesMapper,
                        StudentsRepository studentsRepository, DisciplinesRepository disciplinesRepository) {
        this.gradesRepository = gradesRepository;
        this.gradesMapper = gradesMapper;
        this.studentsRepository = studentsRepository;
        this.disciplinesRepository = disciplinesRepository;
    }

    @Transactional(readOnly = true)
    public List<GradesResponse> findAll(Long studentId, Long disciplineId) {
        List<Grades> grades;
        if (studentId != null && disciplineId != null) {
            grades = gradesRepository.findByStudentIdAndDisciplineId(studentId, disciplineId);
        } else if (studentId != null) {
            grades = gradesRepository.findByStudentId(studentId);
        } else if (disciplineId != null) {
            grades = gradesRepository.findByDisciplineId(disciplineId);
        } else {
            grades = gradesRepository.findAll();
        }
        return grades.stream()
                .map(gradesMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public GradesResponse findById(Long id) {
        return gradesMapper.toResponse(getGrade(id));
    }

    @Transactional
    public GradesResponse create(GradesCreateRequest request) {
        Students student = studentsRepository.findById(request.studentId())
                .orElseThrow(() -> new ResourceNotFoundException("Student not found with id " + request.studentId()));
        Disciplines discipline = disciplinesRepository.findById(request.disciplineId())
                .orElseThrow(() -> new ResourceNotFoundException("Discipline not found with id " + request.disciplineId()));

        // A grade can only be given to a student enrolled in the discipline (disciplines_students)
        if (!disciplinesRepository.existsByIdAndStudentsId(discipline.getId(), student.getId())) {
            throw new BusinessRuleException("Student " + student.getId()
                    + " is not enrolled in discipline " + discipline.getId());
        }

        Grades grade = gradesMapper.toEntity(request, student, discipline);
        return gradesMapper.toResponse(gradesRepository.save(grade));
    }

    @Transactional
    public GradesResponse update(Long id, GradesUpdateRequest request) {
        Grades grade = getGrade(id);
        gradesMapper.updateEntity(grade, request);
        return gradesMapper.toResponse(grade);
    }

    @Transactional
    public void delete(Long id) {
        gradesRepository.delete(getGrade(id));
    }

    private Grades getGrade(Long id) {
        return gradesRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Grade not found with id " + id));
    }
}
