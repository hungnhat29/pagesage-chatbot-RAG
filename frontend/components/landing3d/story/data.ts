// Nội dung kể chuyện: dữ liệu thật từ mô phỏng (Goodrich DSA Java 6th + slide FPT 2A-Stacks, 1-ListDataStructures).
export type Row = { k: string; v: string }
export type Step = {
  focus: string; tl: string; big: string; tag: string; tone: 'muted' | 'ok' | 'conflict' | 'out' | 'notin'
  rows: Row[]; eyebrow: string; title: string; body: string[]
}
const r = (k: string, v: string): Row => ({ k, v })
export const STEPS: Step[] = [
  {
    focus: 'overview', tl: 'Tổng quan', big: 'CTDL&GT', tag: 'Môn mẫu', tone: 'muted',
    rows: [r('Giáo trình', '738 trang'), r('Tiểu mục có trang', '329 mục'), r('Bộ slide', '2'), r('Slide nội dung đã đối chiếu', '40'), r('Chỗ slide khác sách (đã biết)', '3')],
    eyebrow: 'Giáo trình là CHÍNH · slide là PHỤ', title: 'Ôn thi từ đúng trang sách, không lạc giữa các slide',
    body: ['Tải giáo trình tiếng Anh và slide của giảng viên. Giấy Ôn Tập gắn từng slide vào **tiểu mục và số trang**, đánh dấu chỗ slide nói khác sách, rồi trả lời câu hỏi tiếng Việt kèm trích dẫn.',
      'Mô hình là môn CTDL&GT Java thật: mỗi ô đất là một tiểu mục của giáo trình, mỗi biển nhỏ là một slide.'],
  },
  {
    focus: 'S4', tl: 'Stacks 4', big: '6.1.1', tag: 'Khớp', tone: 'ok',
    rows: [r('Slide', 'Stacks 4 · Operations on a stack'), r('Tiểu mục', 'The Stack Abstract Data Type'), r('Trang', '227'), r('Chương', '6 · Stacks, Queues, and Deques')],
    eyebrow: 'Bước 1 · Đối chiếu', title: 'Stacks 4 nằm ở 6.1.1, trang 227',
    body: ['Slide “Operations on a stack” ứng với mục *The Stack Abstract Data Type*. Bấm vào là mở đúng trang để đọc bản đầy đủ, thay vì đoán xem slide lấy từ đâu.',
      'Giảng viên ghi phần đọc ở mức chương. Giấy Ôn Tập đi xuống mức **tiểu mục và trang**.'],
  },
  {
    focus: 'S10', tl: 'Stacks 10', big: '6.1.2', tag: 'Lệch sách', tone: 'conflict',
    rows: [r('Slide', 'Stacks 10 · Array implementation'), r('Tiểu mục', 'A Simple Array-Based Stack'), r('Trang', '230'), r('Code', 'Code Fragment 6.2'), r('Sách khi đầy', 'IllegalStateException')],
    eyebrow: 'Bước 2 · Rà soát lệch', title: 'Stacks 10: code trên slide khác sách',
    body: ['Slide tự mở rộng mảng bằng `grow()`, sách dùng mảng cố định và ném `IllegalStateException` khi đầy.',
      'Hệ thống đặt câu nguyên văn của sách cạnh dòng code trên slide. Bạn chọn ôn theo sách hay theo slide.'],
  },
  {
    focus: 'S7', tl: 'Stacks 7', big: '15.1.1', tag: 'Ngoài phần đọc', tone: 'out',
    rows: [r('Slide', 'Stacks 7 · Stack in computer memory'), r('Tiểu mục', 'Stacks in the Java Virtual Machine'), r('Trang', '688'), r('Phần đọc của slide', '6.1, tr. 226')],
    eyebrow: 'Bước 3 · Ngoài phần đọc', title: 'Stacks 7 dẫn tới chương 15',
    body: ['“Reading at home” của bộ slide chỉ ghi 6.1, trang 226. Nhưng slide 7 về bộ nhớ stack được sách giải thích ở **15.1.1, trang 688**.',
      'Những mục như vậy được cắm cờ vàng để bạn biết nên đọc thêm.'],
  },
  {
    focus: 'S13', tl: 'Stacks 13', big: '—', tag: 'Không có trong sách', tone: 'notin',
    rows: [r('Slide', 'Stacks 13 · Decimal → binary'), r('Tiểu mục', 'Không tìm thấy'), r('Trích dẫn', 'Không gắn')],
    eyebrow: 'Bước 4 · Nói thật khi không có', title: 'Stacks 13 không có trong sách',
    body: ['Đổi số thập phân sang nhị phân bằng stack chỉ có trên slide. Hệ thống nói rõ là không tìm thấy và **không gắn trích dẫn giả**.'],
  },
  {
    focus: 'L7', tl: 'Lists 7', big: '3.2', tag: 'Khớp', tone: 'ok',
    rows: [r('Slide', 'Lists 7 · Singly Linked Lists'), r('Tiểu mục', 'Singly Linked Lists'), r('Trang', '122'), r('Chương', '3 · Fundamental Data Structures')],
    eyebrow: 'Bước 5 · Cả môn học', title: 'Bộ Lists cũng được gắn vào sách',
    body: ['Lists 7 ứng với 3.2 *Singly Linked Lists*, trang 122. Lists 21 về `ArrayList` dẫn tới 7.2, ngoài phần đọc.'],
  },
]
