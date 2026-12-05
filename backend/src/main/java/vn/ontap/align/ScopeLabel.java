package vn.ontap.align;

import java.util.function.Predicate;

/** Nhãn phạm vi của một slide, tính lúc đọc (US-06 bước 6) — đổi danh sách đọc không cần chạy lại. */
public enum ScopeLabel {
    IN_LIST, OUT_OF_LIST, NOT_IN_BOOK, IN_BOOK;

    /** @return null với slide không nội dung. */
    public static ScopeLabel of(boolean content, boolean notInBook, String top1Number,
                                Predicate<String> inReadingList, boolean readingListEmpty) {
        if (!content) return null;
        if (notInBook) return NOT_IN_BOOK;
        if (readingListEmpty) return IN_BOOK;
        return top1Number != null && inReadingList.test(top1Number) ? IN_LIST : OUT_OF_LIST;
    }
}
