import { Children, isValidElement, type ReactNode } from "react";
import { act, render, screen } from "@testing-library/react";
import { AmbientBackground } from "./AmbientBackground";

/** US-26 S-26-10: máy yếu (PerformanceMonitor onFallback) → gỡ canvas, chỉ còn gradient CSS .amb-root. */
const perf: { fallback?: () => void; bounds?: (refreshrate: number) => [number, number] } = {};

vi.mock("@react-three/drei", () => ({
  PerformanceMonitor: function PerformanceMonitor({ onFallback, bounds }: { onFallback?: () => void; bounds?: (r: number) => [number, number] }) {
    perf.fallback = onFallback;
    perf.bounds = bounds;
    return null;
  },
}));

vi.mock("@react-three/fiber", () => ({
  // Canvas giả: chỉ render PerformanceMonitor (cảnh three.js không chạy được trong jsdom).
  Canvas: ({ children, className }: { children: ReactNode; className?: string }) => (
    <div data-testid="r3f-canvas" className={className}>
      {Children.toArray(children).filter((c) => isValidElement(c) && (c.type as { name?: string }).name === "PerformanceMonitor")}
    </div>
  ),
  useFrame: () => {},
  useThree: () => ({ invalidate: () => {}, camera: { position: { x: 0, y: 0 }, lookAt: () => {} }, pointer: { x: 0, y: 0 } }),
}));

describe("S-26-10: AmbientBackground lùi về nền CSS", () => {
  it("S-26-10: PerformanceMonitor gọi onFallback → canvas bị gỡ, .amb-root (aria-hidden) còn", () => {
    const { container } = render(<AmbientBackground mode="on" />);
    const root = container.querySelector(".amb-root")!;
    expect(root).toHaveAttribute("aria-hidden", "true");
    expect(screen.getByTestId("r3f-canvas")).toHaveClass("amb-canvas");
    act(() => perf.fallback!());
    expect(screen.queryByTestId("r3f-canvas")).toBeNull();
    expect(container.querySelectorAll(".amb-root")).toHaveLength(1);
  });

  it("S-26-10: mode 'still' vẫn có canvas (khung tĩnh), không gỡ nền", () => {
    render(<AmbientBackground mode="still" />);
    expect(screen.getByTestId("r3f-canvas")).toBeInTheDocument();
  });

  it("S-26-3: nhịp 30 khung/giây đều đặn không bị PerformanceMonitor tính là giảm/tăng (cận dưới ≤ 24, cận trên > 30)", () => {
    render(<AmbientBackground mode="on" />);
    // Mặc định của drei là [40, 60] / [60, 100]: 30 khung/giây luôn "giảm" → onFallback sau ~10 s trên mọi máy.
    expect(perf.bounds).toBeTypeOf("function");
    for (const refresh of [60, 120]) {
      const [lower, upper] = perf.bounds!(refresh);
      expect(lower).toBeLessThanOrEqual(24);
      expect(upper).toBeGreaterThan(30);
    }
  });
});
