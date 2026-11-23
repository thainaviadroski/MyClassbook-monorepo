import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import { Discipline, DisciplineCreateRequest, DisciplineUpdateRequest } from '../shared/models';
import { API_BASE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class DisciplineService {
  private readonly http = inject(HttpClient);
  private readonly url = `${inject(API_BASE_URL)}/disciplines`;

  findAll(): Observable<Discipline[]> {
    return this.http.get<Discipline[]>(this.url);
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
}
