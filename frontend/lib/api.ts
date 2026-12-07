import type { AlignmentView, DiscrepancyEstimate, DiscrepancyItem, DiscrepancyView, ChunkView, Course, Coverage, EmbedSkip, Job, QaHistoryTurn, QaResult, ReadingList, SlidesView, StudyPath, Toc, UploadResult } from "./types";

export const GENERIC_ERROR = "Không tải được dữ liệu. Bạn thử tải lại trang.";
/** S-12-7: thao tác (hỏi, tải tệp…) không tới được máy chủ. Tải trang lỗi vẫn hiện GENERIC_ERROR qua loadErrorMessage. */
export const NETWORK_ERROR = "Không kết nối được máy chủ. Bạn kiểm tra mạng rồi thử lại.";

/** Lỗi từ backend dạng {code, message}; message là tiếng Việt theo spec, hiển thị thẳng cho người dùng. */
export class ApiError extends Error {
  constructor(public status: number, public code: string, message: string) {
    super(message);
    this.name = "ApiError";
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let res: Response;
  try {
    res = await fetch(path, init);
  } catch {
    throw new ApiError(0, "NETWORK", NETWORK_ERROR);
  }
  if (!res.ok) {
    let code = `HTTP_${res.status}`;
    let message = GENERIC_ERROR;
    try {
      const body = (await res.json()) as { code?: string; message?: string };
      if (body?.code) code = body.code;
      if (body?.message) message = body.message;
    } catch {
      // thân lỗi không phải JSON → giữ thông điệp chung
    }
    throw new ApiError(res.status, code, message);
  }
  return (await res.json()) as T;
}

/** Thông điệp khi TẢI dữ liệu trang thất bại (S-01-X): lỗi máy chủ/mạng → câu chung; 4xx → thông điệp của backend. */
export function loadErrorMessage(e: unknown): string {
  if (e instanceof ApiError && e.status >= 400 && e.status < 500) return e.message;
  return GENERIC_ERROR;
}

const jsonInit =(method: string, body: unknown): RequestInit => ({
  method,
  headers: { "content-type": "application/json" },
  body: JSON.stringify(body),
});

export const api = {
  listCourses: () => request<Course[]>("/api/courses"),
  createCourse: (name: string) => request<Course>("/api/courses", jsonInit("POST", { name })),
  getCourse: (id: number) => request<Course>(`/api/courses/${id}`),
  uploadDocument: (courseId: number, file: File, replace: boolean) => {
    const form = new FormData();
    form.append("file", file);
    form.append("role", "MAIN");
    form.append("replace", String(replace));
    return request<UploadResult>(`/api/courses/${courseId}/documents`, { method: "POST", body: form });
  },
  uploadSlides: (courseId: number, file: File) => {
    const form = new FormData();
    form.append("file", file);
    form.append("role", "SECONDARY");
    return request<UploadResult>(`/api/courses/${courseId}/documents`, { method: "POST", body: form });
  },
  getSlides: (documentId: number) => request<SlidesView>(`/api/documents/${documentId}/slides`),
  getReadingList: (courseId: number) => request<ReadingList>(`/api/courses/${courseId}/reading-list`),
  saveReadingList: (courseId: number, text: string) =>
    request<ReadingList>(`/api/courses/${courseId}/reading-list`, jsonInit("PUT", { text })),
  getAlignments: (documentId: number) => request<AlignmentView>(`/api/documents/${documentId}/alignments`),
  runAlignment: (documentId: number) =>
    request<{ jobId: number }>(`/api/documents/${documentId}/alignments`, { method: "POST" }),
  getDiscrepancies: (documentId: number) => request<DiscrepancyView>(`/api/documents/${documentId}/discrepancies`),
  getDiscrepancyEstimate: (documentId: number) =>
    request<DiscrepancyEstimate>(`/api/documents/${documentId}/discrepancies/estimate`),
  runDiscrepancies: (documentId: number) =>
    request<{ jobId: number }>(`/api/documents/${documentId}/discrepancies`, { method: "POST" }),
  decideDiscrepancy: (id: number, status: DiscrepancyItem["status"], follow?: "BOOK" | "SLIDE") =>
    request<DiscrepancyItem>(`/api/discrepancies/${id}`, jsonInit("PATCH", follow ? { status, follow } : { status })),
  getStudyPath: (courseId: number, deckId: number) =>
    request<StudyPath>(`/api/courses/${courseId}/study-path?deck=${deckId}`),
  setStudyDone: (courseId: number, sectionId: number, done: boolean) =>
    request<{ sectionId: number; done: boolean }>(`/api/courses/${courseId}/study-path/${sectionId}`, jsonInit("PATCH", { done })),
  getJob: (id: number) => request<Job>(`/api/jobs/${id}`),
  retryJob: (id: number) => request<Job>(`/api/jobs/${id}/retry`, { method: "POST" }),
  resumeJob: (id: number) => request<Job>(`/api/jobs/${id}/resume`, { method: "POST" }),
  getCoverage: (documentId: number) => request<Coverage>(`/api/documents/${documentId}/coverage`),
  getToc: (documentId: number) => request<Toc>(`/api/documents/${documentId}/toc`),
  /** US-25: {@code history}/{@code sectionId} chỉ gửi khi có (câu hỏi đơn lẻ giữ đúng body của US-11). */
  ask: (courseId: number, question: string, opts: { history?: QaHistoryTurn[]; sectionId?: number | null } = {}) =>
    request<QaResult>(`/api/courses/${courseId}/qa`, jsonInit("POST", {
      question,
      ...(opts.sectionId != null ? { sectionId: opts.sectionId } : {}),
      ...(opts.history && opts.history.length > 0 ? { history: opts.history } : {}),
    })),
  getEmbedSkips: (documentId: number) => request<EmbedSkip[]>(`/api/documents/${documentId}/embed-skips`),
  setEmbedSkip: (documentId: number, sectionId: number, skipped: boolean) =>
    request<EmbedSkip>(`/api/documents/${documentId}/embed-skips/${sectionId}`, jsonInit("PATCH", { skipped })),
  getChunk: (id: number) => request<ChunkView>(`/api/chunks/${id}`),
};

export const MAX_UPLOAD_BYTES = 104_857_600;
export const FILE_TOO_LARGE = "Tệp lớn hơn 100 MB. Hãy tách giáo trình hoặc nén lại.";
