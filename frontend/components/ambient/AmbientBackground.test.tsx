import { Children, isValidElement, type ReactNode } from "react";
import { act, render, screen } from "@testing-library/react";
import { AmbientBackground } from "./AmbientBackground";

/** US-26 S-26-10: máy yếu (PerformanceMonitor onFallback) → gỡ canvas, chỉ còn gradient CSS .amb-root. */
const perf: { fallback?: () => void } = {};

vi.mock("@react-three/drei", () => ({
  PerformanceMonitor: function PerformanceMonitor({ onFallback }: { onFallback?: () => void }) {
    perf.fallback = onFallback;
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
});
