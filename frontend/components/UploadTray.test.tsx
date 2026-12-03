import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { UploadTray } from "./UploadTray";

describe("UploadTray", () => {
  it("S-01-E: hiện lời nhắc khi môn chưa có giáo trình", () => {
    render(<UploadTray onFile={() => {}} busy={false} />);
    expect(screen.getByTestId("upload-tray")).toHaveTextContent(
      "Môn này chưa có giáo trình. Kéo thả hoặc chọn tệp PDF (tối đa 100 MB).");
  });

  it("S-01-1: chọn tệp → gọi onFile", async () => {
    const onFile = vi.fn();
    render(<UploadTray onFile={onFile} busy={false} />);
    const file = new File(["%PDF-1.7"], "goodrich.pdf", { type: "application/pdf" });
    await userEvent.upload(screen.getByLabelText("Chọn tệp PDF"), file);
    expect(onFile).toHaveBeenCalledWith(file);
  });

  it("S-01-L: đang tải → nút hiện 'Đang xử lý…'", () => {
    render(<UploadTray onFile={() => {}} busy />);
    expect(screen.getByText("Đang xử lý…")).toBeInTheDocument();
  });
});
