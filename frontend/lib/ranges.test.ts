import { describe, expect, it } from "vitest";
import { pageRange, slideRanges } from "./ranges";

describe("slideRanges", () => {
  it("S-14-2: gộp slide liên tiếp thành khoảng, giữ slide lẻ", () => {
    expect(slideRanges([4, 5, 12, 17])).toBe("4–5, 12, 17");
    expect(slideRanges([14, 15, 16])).toBe("14–16");
    expect(slideRanges([16, 14, 15, 2])).toBe("2, 14–16");
    expect(slideRanges([7])).toBe("7");
    expect(slideRanges([])).toBe("");
  });
});

describe("pageRange", () => {
  it("S-14-2: khoảng 1 trang hiện 'tr. 226', nhiều trang 'tr. 227–229'", () => {
    expect(pageRange(226, 226)).toBe("tr. 226");
    expect(pageRange(227, 229)).toBe("tr. 227–229");
  });
});
