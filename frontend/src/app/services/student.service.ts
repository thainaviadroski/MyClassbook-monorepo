import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { Student, StudentCreateRequest, StudentUpdateRequest } from '../shared/models';
import { API_BASE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class StudentService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_BASE_URL)}/students`;

  findAll(): Observable<Student[]> {
    return this.http.get<Student[]>(this.url);
  }

  findById(id: number): Observable<Student> {
    return this.http.get<Student>(`${this.url}/${id}`);
  }

  create(body: StudentCreateRequest): Observable<Student> {
    return this.http.post<Student>(this.url, body);
  }

  update(id: number, body: StudentUpdateRequest): Observable<Student> {
    return this.http.patch<Student>(`${this.url}/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }

  /** Imports students from a CSV file and enrolls them in the given discipline. */
  importCsv(disciplineId: number, file: File): Observable<Student[]> {
    const form = new FormData();
    form.append('file', file);
    const params = new HttpParams().set('disciplineId', disciplineId);
    return this.http.post<Student[]>(`${this.url}/import`, form, { params });
  }
}
