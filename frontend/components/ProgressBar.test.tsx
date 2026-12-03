import { render, screen } from "@testing-library/react";
import { ProgressBar } from "./ProgressBar";

describe("ProgressBar", () => {
  it("S-01-4: hiện % qua aria-valuenow và độ rộng phần đã xong", () => {
    render(<ProgressBar value={40} label="Tiến độ xử lý giáo trình" />);
    const bar = screen.getByRole("progressbar", { name: "Tiến độ xử lý giáo trình" });
    expect(bar).toHaveAttribute("aria-valuenow", "40");
    expect(bar).toHaveAttribute("aria-valuemin", "0");
    expect(bar).toHaveAttribute("aria-valuemax", "100");
    expect(screen.getByTestId("progress-fill")).toHaveStyle({ width: "40%" });
  });

  it("S-01-B: giá trị ngoài 0..100 bị kẹp", () => {
    render(<ProgressBar value={140} label="x" />);
    expect(screen.getByRole("progressbar")).toHaveAttribute("aria-valuenow", "100");
  });
});
