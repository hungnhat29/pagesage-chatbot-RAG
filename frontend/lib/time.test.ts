import { formatVnTime } from "./time";

describe("formatVnTime", () => {
  it("S-24-19: đổi sang giờ Việt Nam, dạng HH:mm dd/MM", () => {
    expect(formatVnTime("2026-12-07T08:01:00Z")).toBe("15:01 07/12");
    expect(formatVnTime("2026-12-07T03:15:00Z")).toBe("10:15 07/12");
  });

  it("làm tròn lên phút (08:00:58Z → 15:01), qua nửa đêm đổi ngày", () => {
    expect(formatVnTime("2026-12-07T08:00:58Z")).toBe("15:01 07/12");
    expect(formatVnTime("2026-12-07T08:00:00.000Z")).toBe("15:00 07/12");
    expect(formatVnTime("2026-12-31T17:30:00Z")).toBe("00:30 01/01");
  });
});
