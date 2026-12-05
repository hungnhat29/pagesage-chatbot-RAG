import { afterEach, describe, expect, it, vi } from "vitest";
import { ApiError, GENERIC_ERROR, NETWORK_ERROR, api, loadErrorMessage } from "./api";

afterEach(() => vi.unstubAllGlobals());

describe("loadErrorMessage", () => {
  it("S-01-X: lỗi 5xx/mạng khi tải trang → câu chung; 404 → thông điệp backend", () => {
    expect(loadErrorMessage(new ApiError(500, "INTERNAL_ERROR", "Có lỗi ở máy chủ."))).toBe(GENERIC_ERROR);
    expect(loadErrorMessage(new ApiError(0, "NETWORK", "x"))).toBe(GENERIC_ERROR);
    expect(loadErrorMessage(new TypeError("boom"))).toBe(GENERIC_ERROR);
    expect(loadErrorMessage(new ApiError(404, "COURSE_NOT_FOUND", "Không tìm thấy môn học."))).toBe("Không tìm thấy môn học.");
  });
});

describe("api client", () => {
  it("S-12-7: không tới được máy chủ khi thao tác → ApiError(0) với thông điệp mất mạng, không lộ lỗi kỹ thuật", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => { throw new TypeError("Failed to fetch"); }));
    const err = await api.ask(1, "Stack là gì?").catch((e: unknown) => e);
    expect(err).toBeInstanceOf(ApiError);
    expect((err as ApiError).status).toBe(0);
    expect((err as ApiError).message).toBe(NETWORK_ERROR);
    expect(loadErrorMessage(err)).toBe(GENERIC_ERROR);
  });

  it("S-01-2: lỗi {code, message} của backend thành ApiError giữ nguyên thông điệp tiếng Việt", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => new Response(
      JSON.stringify({ code: "INVALID_FORMAT", message: "Tệp không phải PDF. Hãy chọn giáo trình định dạng .pdf." }),
      { status: 400, headers: { "content-type": "application/json" } })));
    const err = await api.uploadDocument(1, new File(["x"], "a.docx"), false).catch((e: unknown) => e);
    expect(err).toBeInstanceOf(ApiError);
    expect((err as ApiError).status).toBe(400);
    expect((err as ApiError).code).toBe("INVALID_FORMAT");
    expect((err as ApiError).message).toBe("Tệp không phải PDF. Hãy chọn giáo trình định dạng .pdf.");
  });

  it("S-01-X: lỗi không có JSON → thông điệp chung 'Không tải được dữ liệu…'", async () => {
    vi.stubGlobal("fetch", vi.fn(async () => new Response("bad gateway", { status: 502 })));
    const err = await api.listCourses().catch((e: unknown) => e);
    expect(err).toBeInstanceOf(ApiError);
    expect((err as ApiError).message).toBe("Không tải được dữ liệu. Bạn thử tải lại trang.");
  });

  it("S-01-6: uploadDocument gửi multipart role=MAIN và replace", async () => {
    const fetchMock = vi.fn(async (_input: RequestInfo | URL, _init?: RequestInit) =>
      new Response(JSON.stringify({ documentId: 2, jobId: 3 }), { status: 202 }));
    vi.stubGlobal("fetch", fetchMock);
    await api.uploadDocument(5, new File(["%PDF-"], "b.pdf"), true);
    const [url, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
    expect(url).toBe("/api/courses/5/documents");
    const form = init.body as FormData;
    expect(form.get("role")).toBe("MAIN");
    expect(form.get("replace")).toBe("true");
    expect((form.get("file") as File).name).toBe("b.pdf");
  });
});
