import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { Grade, GradeCreateRequest, GradeFilter, GradeUpdateRequest } from '../shared/models';
import { API_BASE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class GradeService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_BASE_URL)}/grades`;

  findAll(filter: GradeFilter = {}): Observable<Grade[]> {
    let params = new HttpParams();
    if (filter.studentId != null) params = params.set('studentId', filter.studentId);
    if (filter.disciplineId != null) params = params.set('disciplineId', filter.disciplineId);
    return this.http.get<Grade[]>(this.url, { params });
  }

  findById(id: number): Observable<Grade> {
    return this.http.get<Grade>(`${this.url}/${id}`);
  }

  create(body: GradeCreateRequest): Observable<Grade> {
    return this.http.post<Grade>(this.url, body);
  }

  update(id: number, body: GradeUpdateRequest): Observable<Grade> {
    return this.http.patch<Grade>(`${this.url}/${id}`, body);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.url}/${id}`);
  }
}
