// Hợp đồng API theo specs/US-01/plan.md và specs/US-11/plan.md
export type Role = "MAIN" | "SECONDARY";
export type DocumentStatus = "PROCESSING" | "READY" | "PARTIAL" | "FAILED";
export type JobStatus = "PENDING" | "RUNNING" | "PAUSED" | "DONE" | "FAILED";
/** US-24: lý do chờ khi tạo chỉ mục. */
export type WaitReason = "RATE_LIMIT" | "OVERLOADED" | "DAILY_QUOTA";
/** US-24 S-24-31: trạng thái chỉ mục của một mục (gộp mục con). */
export type IndexState = "DONE" | "PARTIAL" | "PENDING" | "NONE";

export interface DocumentSummary {
  id: number;
  filename: string;
  role: Role;
  status: DocumentStatus;
  pageCount: number | null;
  warning: string | null;
  jobId: number | null;
  /** US-25: x % đoạn đủ điều kiện đã có vector (null khi chưa lưu đoạn nào); backend cũ có thể chưa trả. */
  indexPercent?: number | null;
  /** US-25 R-25-9: số đoạn đang dùng model embedding dự phòng. */
  fallbackChunks?: number;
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
  /** US-24 (S-24-27): backend cũ có thể chưa trả → coi như 0/null. */
  embeddedChunks?: number;
  totalChunks?: number;
  failedChunks?: number;
  waitReason?: WaitReason | null;
  resumeAt?: string | null;
  apiCalls?: number;
  /** US-25: đoạn phần đầu/cuối sách không tạo chỉ mục. */
  skippedChunks?: number;
}

export interface TocSection {
  id: number;
  number: string | null;
  title: string;
  level: number;
  pdfPage: number;
  printedPage: number;
  indexState?: IndexState;
  children: TocSection[];
}

export type FeatureKey = "TOC" | "QA" | "ALIGN" | "DISCREPANCY" | "STUDY_PATH";

/** US-24 S-24-30: GET /api/documents/{id}/coverage. */
export interface Coverage {
  documentId: number;
  status: DocumentStatus;
  embeddedChunks: number;
  totalChunks: number;
  failedChunks: number;
  indexedThroughPrintedPage: number | null;
  lastPrintedPage: number | null;
  chaptersComplete: number;
  chaptersTotal: number;
  /** US-25: tính năng dùng được khi PARTIAL kèm {@code note} (kết quả có thể chưa đầy đủ). */
  features: { key: FeatureKey; label: string; available: boolean; reason: string | null; note?: string | null }[];
  skippedChunks?: number;
}

/** US-25 S-25-16: mục phần đầu/cuối sách không tạo chỉ mục. */
export interface EmbedSkip {
  sectionId: number;
  title: string;
  printedPage: number;
  chunks: number;
  skipped: boolean;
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
  /** US-25: ghi chú khi chỉ mục chưa đủ (null khi đủ). */
  indexNote?: string | null;
}

/** US-25 R-25-10: một lượt hội thoại gửi kèm câu hỏi tiếp. */
export interface QaHistoryTurn {
  question: string;
  answer: string;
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

/** US-06: đối chiếu slide → mục sách. Nhãn tính phía máy chủ lúc đọc theo danh sách đọc hiện tại. */
export type ScopeLabel = "IN_LIST" | "OUT_OF_LIST" | "NOT_IN_BOOK" | "IN_BOOK";

export interface AlignmentSuggestion {
  rank: number;
  sectionId: number;
  number: string | null;
  title: string;
  printedPage: number;
  score: number;
}

export interface AlignmentSlide {
  slideId: number;
  number: number;
  title: string;
  content: boolean;
  label: ScopeLabel | null;
  suggestions: AlignmentSuggestion[];
  /** US-25 S-25-9: chưa đủ chỉ mục để kết luận — "chờ chỉ mục". */
  indexPending?: boolean;
}

export interface AlignmentView {
  documentId: number;
  filename: string;
  mode: "hybrid" | "keyword";
  status: "NONE" | "RUNNING" | "DONE" | "FAILED";
  jobId: number | null;
  progress: number;
  error: string | null;
  readingList: string;
  slides: AlignmentSlide[];
  /** US-25: độ phủ chỉ mục lúc chạy (null nếu chạy trước US-25). */
  indexCoverage?: number | null;
}

/** US-08: rà soát lệch slide ↔ sách. */
export type ClaimLabel = "CONFLICT" | "NOT_FOUND" | "CONSISTENT";

export interface DiscrepancyItem {
  id: number;
  slideNumber: number;
  slideTitle: string;
  claim: string;
  slideQuote: string | null;
  label: ClaimLabel;
  bookQuote: string | null;
  chunkId: number | null;
  section: string | null;
  sectionTitle: string | null;
  page: number | null;
  explanation: string | null;
  status: "PENDING" | "CONFIRMED" | "REJECTED";
  follow: "BOOK" | "SLIDE" | null;
  /** US-25: "không thấy" khi chỉ mục chưa đủ. */
  indexPartial?: boolean;
}

export interface DiscrepancyView {
  documentId: number;
  filename: string;
  status: "NONE" | "RUNNING" | "DONE" | "FAILED";
  jobId: number | null;
  progress: number;
  error: string | null;
  counts: { CONFLICT: number; NOT_FOUND: number; CONSISTENT: number; pending: number };
  items: DiscrepancyItem[];
  /** US-25: độ phủ chỉ mục lúc chạy. */
  indexCoverage?: number | null;
}

export interface DiscrepancyEstimate {
  contentSlides: number;
  calls: number;
  cachedCalls: number;
  callsNeeded: number;
}

/** US-19: dữ liệu trang Kết quả (eval/scripts/build_results.py → /eval/results.json). */
export type Verdict = "PASS" | "FAIL" | "NONE" | "PENDING" | "DEV" | "INFO";

export interface ResultRow {
  metric: string;
  threshold: string;
  value: string;
  verdict: Verdict;
  note: string;
}

export interface ResultSection {
  id: "align" | "discrepancy" | "qa";
  title: string;
  date: string | null;
  runCommit: string | null;
  rows: ResultRow[];
}

export interface ResultsData {
  lockedOn: string;
  lockedBy: string;
  commit: string;
  sections: ResultSection[];
}

/** US-14: lộ trình ôn của một bộ slide (plan US-14). */
export interface PathConflict {
  slide: number;
  status: "PENDING" | "CONFIRMED";
  follow: "BOOK" | "SLIDE" | null;
}

export interface PathItem {
  sectionId: number;
  number: string;
  title: string;
  pageStart: number;
  pageEnd: number;
  slides: number[];
  conflicts: PathConflict[];
  done: boolean;
}

export interface StudyPath {
  courseId: number;
  documentId: number;
  filename: string;
  status: "NONE" | "RUNNING" | "FAILED" | "DONE";
  readingList: string | null;
  items: PathItem[];
  outside: PathItem[];
  notInBook: number[];
}
