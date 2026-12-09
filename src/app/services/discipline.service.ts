import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import {
  Discipline,
  DisciplineCreateRequest,
  DisciplineFilters,
  DisciplineUpdateRequest,
  Student,
  StudentFinalGrade,
} from '../shared/models';
import { API_BASE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class DisciplineService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_BASE_URL)}/disciplines`;

  findAll(filters: DisciplineFilters = {}): Observable<Discipline[]> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(filters)) {
      if (value !== undefined && value !== null && value !== '') params = params.set(key, value);
    }
    return this.http.get<Discipline[]>(this.url, { params });
  }

  findById(id: number): Observable<Discipline> {
    return this.http.get<Discipline>(`${this.url}/${id}`);
  }

  create(body: DisciplineCreateRequest): Observable<Discipline> {
    return this.http.post<Discipline>(this.url, body);
  }

  update(id: number, body: DisciplineUpdateRequest): Observable<Discipline> {
    return this.http.patch<Discipline>(`${this.url}/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  /** Students enrolled in the discipline: the only ones the API accepts grades for. */
  findStudents(id: number): Observable<Student[]> {
    return this.http.get<Student[]>(`${this.url}/${id}/students`);
  }

  findFinalGrades(id: number): Observable<StudentFinalGrade[]> {
    return this.http.get<StudentFinalGrade[]>(`${this.url}/${id}/final-grades`);
  }

  /** Enrolls an existing student in the discipline. */
  enrollStudent(id: number, studentId: number): Observable<Student> {
    return this.http.post<Student>(`${this.url}/${id}/students/${studentId}`, null);
  }

  unenrollStudent(id: number, studentId: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}/students/${studentId}`);
  }
}
