// Hợp đồng API theo specs/US-01/plan.md và specs/US-11/plan.md
export type Role = "MAIN" | "SECONDARY";
export type DocumentStatus = "PROCESSING" | "READY" | "FAILED";
export type JobStatus = "PENDING" | "RUNNING" | "DONE" | "FAILED";

export interface DocumentSummary {
  id: number;
  filename: string;
  role: Role;
  status: DocumentStatus;
  pageCount: number | null;
  warning: string | null;
  jobId: number | null;
}

export interface Course {
  id: number;
  name: string;
  createdAt: string;
  mainDocument: DocumentSummary | null;
  /** US-02: slide nguồn PHỤ theo thứ tự tải (backend cũ có thể chưa trả → coi như []). */
  secondaryDocuments?: DocumentSummary[];
}

export interface SlideView {
  number: number;
  title: string;
  text: string;
  hasImage: boolean;
}

export interface SlidesView {
  documentId: number;
  filename: string;
  role: Role;
  status: DocumentStatus;
  slides: SlideView[];
}

export interface ReadingList {
  text: string;
  items: { from: string; to: string }[];
}

export interface Job {
  id: number;
  documentId: number;
  status: JobStatus;
  progress: number;
  stage: string | null;
  error: string | null;
}

export interface TocSection {
  id: number;
  number: string | null;
  title: string;
  level: number;
  pdfPage: number;
  printedPage: number;
  children: TocSection[];
}

export interface Toc {
  documentId: number;
  role: Role;
  warning: string | null;
  sections: TocSection[];
}

export interface Citation {
  chunkId: number;
  section: string;
  page: number;
  role: Role;
  label: string;
}

export interface QaResult {
  answer: string;
  citations: Citation[];
}

export interface ChunkView {
  id: number;
  text: string;
  section: string;
  sectionTitle: string;
  page: number;
  role: Role;
}

export interface UploadResult {
  documentId: number;
  jobId: number;
}
