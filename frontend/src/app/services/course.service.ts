import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import {
  Course,
  CourseCreateRequest,
  CourseUpdateRequest,
  CourseWithDisciplines,
} from '../shared/models';
import { API_BASE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class CourseService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_BASE_URL)}/courses`;

  findAll(): Observable<CourseWithDisciplines[]> {
    return this.http.get<CourseWithDisciplines[]>(this.url);
  }

  findById(id: number): Observable<Course> {
    return this.http.get<Course>(`${this.url}/${id}`);
  }

  create(body: CourseCreateRequest): Observable<Course> {
    return this.http.post<Course>(this.url, body);
  }

  update(id: number, body: CourseUpdateRequest): Observable<Course> {
    return this.http.patch<Course>(`${this.url}/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
