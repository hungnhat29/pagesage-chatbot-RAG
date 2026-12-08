import { act, fireEvent, render, screen } from "@testing-library/react";
import { AmbientShell } from "./AmbientShell";
import { AmbientToggles } from "./AmbientToggles";
import { PREFS_SCRIPT, readPrefs } from "@/lib/ambientPrefs";

/**
 * US-26 R-26-6/7/8, S-26-X — công tắc "Nền chuyển động" (3 trạng thái: null = theo hệ thống), "Mặt nền đặc",
 * localStorage hỏng, WebGL lỗi. AmbientBackground thật (WebGL) thay bằng phần tử ghi lại props.
 */
const bg: { throws: boolean; mounts: number } = { throws: false, mounts: 0 };
let webgl = true;
vi.mock("next/dynamic", async () => {
  const { useState } = await import("react");
  return {
    default: () =>
      function FakeAmbient({ mode, reduced }: { mode: string; reduced?: boolean }) {
        const [instance] = useState(() => ++bg.mounts); // mỗi lần gắn mới (mount) một số mới
        if (bg.throws) throw new Error("Error creating WebGL context.");
        return (
          <div className="amb-root" aria-hidden="true" data-testid="amb-bg" data-mode={mode}
               data-reduced={String(!!reduced)} data-instance={instance} />
        );
      },
  };
});

let reduce = false;
const listeners = new Set<() => void>();
function setReduce(v: boolean) {
  reduce = v;
  act(() => listeners.forEach((l) => l()));
}

beforeEach(() => {
  localStorage.clear();
  document.documentElement.removeAttribute("data-surface");
  bg.throws = false;
  bg.mounts = 0;
  webgl = true;
  reduce = false;
  vi.spyOn(HTMLCanvasElement.prototype, "getContext").mockImplementation(
    ((id: string) => (webgl && id.startsWith("webgl") ? ({} as RenderingContext) : null)) as never,
  );
  listeners.clear();
  window.matchMedia = ((q: string) => ({
    get matches() { return q.includes("reduce") && reduce; },
    media: q,
    addEventListener: (_: string, l: () => void) => listeners.add(l),
    removeEventListener: (_: string, l: () => void) => listeners.delete(l),
  })) as unknown as typeof window.matchMedia;
});

const shell = () => render(<AmbientShell><AmbientToggles /><h1>Nội dung</h1></AmbientShell>);
const motionBox = () => screen.getByRole("checkbox", { name: "Nền chuyển động" });
const solidBox = () => screen.getByRole("checkbox", { name: "Mặt nền đặc" });
const stored = () => JSON.parse(localStorage.getItem("ambient") ?? "null");

describe("AmbientShell + AmbientToggles (US-26)", () => {
  it("S-26-6: mặc định (chưa chọn, không reduce) → nền chạy, 2 công tắc trong nhóm 'Hiển thị nền', nội dung nằm trên nền", () => {
    shell();
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "on");
    expect(screen.getByRole("group", { name: "Hiển thị nền" })).toBeInTheDocument();
    expect(motionBox()).toBeChecked();
    expect(motionBox()).toBeEnabled();
    expect(solidBox()).not.toBeChecked();
    expect(screen.getByRole("heading", { name: "Nội dung" }).closest(".app-content")).not.toBeNull();
  });

  it("S-26-6: bỏ tick 'Nền chuyển động' → khung tĩnh, lưu motion:false; render lại đọc đúng", () => {
    const { unmount } = shell();
    fireEvent.click(motionBox());
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "still");
    expect(stored()).toEqual({ motion: false, solid: false });
    unmount();
    shell();
    expect(motionBox()).not.toBeChecked();
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "still");
  });

  it("S-26-6: tắt rồi bật lại → nền được tạo lại (PerformanceMonitor đo lại từ đầu); đổi 'Mặt nền đặc' không tạo lại", () => {
    shell();
    const instance = () => screen.getByTestId("amb-bg").getAttribute("data-instance");
    const first = instance();
    fireEvent.click(motionBox());
    fireEvent.click(motionBox());
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "on");
    const again = instance();
    expect(again).not.toBe(first);
    fireEvent.click(solidBox());
    expect(instance()).toBe(again);
  });

  it("S-26-7: tick 'Mặt nền đặc' → html[data-surface=solid], lưu solid:true; bỏ tick → thuộc tính rỗng", () => {
    shell();
    fireEvent.click(solidBox());
    expect(document.documentElement.dataset.surface).toBe("solid");
    expect(stored()).toEqual({ motion: null, solid: true });
    fireEvent.click(solidBox());
    expect(document.documentElement.dataset.surface ?? "").toBe("");
  });

  it("S-26-7: script nội tuyến đặt data-surface từ localStorage trước khi React chạy; dữ liệu hỏng thì bỏ qua", () => {
    localStorage.setItem("ambient", JSON.stringify({ motion: null, solid: true }));
    new Function(PREFS_SCRIPT)();
    expect(document.documentElement.dataset.surface).toBe("solid");
    document.documentElement.removeAttribute("data-surface");
    localStorage.setItem("ambient", "{x");
    expect(() => new Function(PREFS_SCRIPT)()).not.toThrow();
    expect(document.documentElement.dataset.surface ?? "").toBe("");
  });

  it("S-26-8: reduce + chưa chọn → khung tĩnh, công tắc tắt nhưng bấm được; tick → chạy, lưu motion:true", () => {
    reduce = true;
    shell();
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "still");
    expect(motionBox()).not.toBeChecked();
    expect(motionBox()).toBeEnabled();
    fireEvent.click(motionBox());
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "on");
    expect(stored()).toEqual({ motion: true, solid: false });
  });

  it("S-26-8: lựa chọn rõ thắng hệ thống — motion:true + reduce vẫn chạy; nền thật không bị ép tĩnh (reduced=false)", () => {
    localStorage.setItem("ambient", JSON.stringify({ motion: true, solid: false }));
    reduce = true;
    shell();
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "on");
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-reduced", "false");
  });

  it("S-26-8: chưa chọn, hệ thống chuyển sang reduce khi đang mở → khung tĩnh, công tắc bỏ tick", () => {
    shell();
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "on");
    setReduce(true);
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "still");
    expect(motionBox()).not.toBeChecked();
  });

  it("S-26-X: localStorage hỏng hoặc ném lỗi → mặc định, không lỗi", () => {
    localStorage.setItem("ambient", "{x");
    expect(readPrefs()).toEqual({ motion: null, solid: false });
    localStorage.setItem("ambient", JSON.stringify({ motion: "có", solid: 1 }));
    expect(readPrefs()).toEqual({ motion: null, solid: false });
    const get = vi.spyOn(Storage.prototype, "getItem").mockImplementation(() => { throw new Error("SecurityError"); });
    const set = vi.spyOn(Storage.prototype, "setItem").mockImplementation(() => { throw new Error("SecurityError"); });
    shell();
    expect(screen.getByTestId("amb-bg")).toHaveAttribute("data-mode", "on");
    fireEvent.click(solidBox());
    expect(document.documentElement.dataset.surface).toBe("solid");
    get.mockRestore();
    set.mockRestore();
  });

  it("S-26-10: nền ném lỗi (không tạo được WebGL) → còn .amb-root gradient, nội dung vẫn hiện", () => {
    bg.throws = true;
    const err = vi.spyOn(console, "error").mockImplementation(() => {});
    const { container } = shell();
    expect(container.querySelectorAll(".amb-root")).toHaveLength(1);
    expect(container.querySelector(".amb-root")).toHaveAttribute("aria-hidden", "true");
    expect(screen.getByRole("heading", { name: "Nội dung" })).toBeInTheDocument();
    err.mockRestore();
  });

  it("S-26-10: trình duyệt không tạo được ngữ cảnh WebGL → không gắn nền WebGL (không có <canvas>), chỉ .amb-root gradient", () => {
    webgl = false;
    const { container } = shell();
    expect(screen.queryByTestId("amb-bg")).toBeNull();
    expect(container.querySelectorAll(".amb-root")).toHaveLength(1);
    expect(screen.getByRole("heading", { name: "Nội dung" })).toBeInTheDocument();
    // công tắc vẫn dùng được (Mặt nền đặc vẫn có tác dụng)
    fireEvent.click(solidBox());
    expect(document.documentElement.dataset.surface).toBe("solid");
  });
});
