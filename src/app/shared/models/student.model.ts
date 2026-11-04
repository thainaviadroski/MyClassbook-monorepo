/** StudentsResponse */
export interface Student {
  id: number;
  name: string;
  ra: string;
  /** ISO 8601 date-time */
  created: string;
}

/** StudentsCreateRequest */
export interface StudentCreateRequest {
  /** max 255 */
  name: string;
  /** max 20 */
  ra: string;
}

/** StudentsUpdateRequest (PATCH, all fields optional) */
export type StudentUpdateRequest = Partial<StudentCreateRequest>;
