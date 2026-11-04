/** NotesResponse */
export interface Note {
  id: number;
  studentId: number;
  studentName: string;
  disciplineId: number;
  discipline: string;
  grade: number;
  description?: string;
  /** ISO 8601 date-time */
  created: string;
}

/** NotesCreateRequest */
export interface NoteCreateRequest {
  studentId: number;
  disciplineId: number;
  /** 0 to 10 */
  grade: number;
  /** max 100 */
  description?: string;
}

/** NotesUpdateRequest (PATCH, all fields optional) */
export type NoteUpdateRequest = Partial<Pick<NoteCreateRequest, 'grade' | 'description'>>;

/** Query params for GET /api/v1/notes */
export interface NoteFilter {
  studentId?: number;
  disciplineId?: number;
}
