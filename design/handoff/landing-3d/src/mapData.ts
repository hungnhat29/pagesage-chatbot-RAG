// Dữ liệu mẫu từ mô phỏng 01/12 (sách Goodrich 6th + slide FPT 2A-Stacks, 1-ListDataStructures).
// Trang in đã đối chiếu trong mô phỏng. Bản thật lấy từ API /api/documents/{id}/alignments.
export type Section = { id: string; chapter: string; title: string; page: number; inList: boolean }
export type Slide = { id: string; deck: 'Stacks' | 'Lists'; n: number; title: string; target: string | null; flag: 'none' | 'out' | 'notin' | 'conflict' }

export const CHAPTERS = [
  { id: '3', title: 'Chương 3 · Fundamental Data Structures' },
  { id: '6', title: 'Chương 6 · Stacks, Queues, and Deques' },
  { id: '7', title: 'Chương 7 · List and Iterator ADTs' },
  { id: '15', title: 'Chương 15 · Memory Management and B-Trees' },
]

export const SECTIONS: Section[] = [
  { id: '3.1', chapter: '3', title: 'Using Arrays', page: 104, inList: true },
  { id: '3.2', chapter: '3', title: 'Singly Linked Lists', page: 122, inList: true },
  { id: '3.3', chapter: '3', title: 'Circularly Linked Lists', page: 128, inList: true },
  { id: '3.4', chapter: '3', title: 'Doubly Linked Lists', page: 132, inList: true },
  { id: '6.1', chapter: '6', title: 'Stacks', page: 226, inList: true },
  { id: '6.1.1', chapter: '6', title: 'The Stack Abstract Data Type', page: 227, inList: true },
  { id: '6.1.2', chapter: '6', title: 'A Simple Array-Based Stack Implementation', page: 230, inList: true },
  { id: '6.1.3', chapter: '6', title: 'Implementing a Stack with a Singly Linked List', page: 233, inList: true },
  { id: '6.1.5', chapter: '6', title: 'Matching Parentheses and HTML Tags', page: 235, inList: true },
  { id: '7.2', chapter: '7', title: 'Array Lists', page: 260, inList: false },
  { id: '15.1.1', chapter: '15', title: 'Stacks in the Java Virtual Machine', page: 688, inList: false },
]

const s = (deck: Slide['deck'], n: number, title: string, target: string | null, flag: Slide['flag'] = 'none'): Slide =>
  ({ id: `${deck === 'Stacks' ? 'S' : 'L'}${n}`, deck, n, title, target, flag })

// Tiêu đề slide lấy nguyên văn từ hai bộ slide; mục đích = đối chiếu hybrid hạng 1 của môn 5 (soát DB 2026-12-06, US-23 v2).
export const SLIDES: Slide[] = [
  s('Stacks', 3, 'What is a stack?', '6.1'),
  s('Stacks', 4, 'Operations on a stack', '6.1.1'),
  s('Stacks', 5, 'Stack Exceptions', '6.1.1', 'conflict'),
  s('Stacks', 7, 'Stack in computer memory', '15.1.1', 'out'),
  s('Stacks', 8, 'Array-based Stack - 1', '6.1.2'),
  s('Stacks', 10, 'Array implementation of a stack', '6.1.2', 'conflict'),
  s('Stacks', 11, 'Linked implementation of a stack', '6.1.3'),
  s('Stacks', 13, 'Convert decimal integer number to binary', null, 'notin'),
  s('Stacks', 15, 'Validate expression using stack - 2', '6.1.5'),
  s('Stacks', 17, 'Stack class in Java', '6.1.1', 'conflict'),
  s('Lists', 5, 'Self-Referential Structures', '3.2'),
  s('Lists', 7, 'Singly Linked Lists', '3.2'),
  s('Lists', 13, 'Circular Lists - 1', '3.3'),
  s('Lists', 16, 'Doubly Linked Lists - 1', '3.4'),
  s('Lists', 19, 'Lists in java.util - LinkedList class', '3.4'),
  s('Lists', 21, 'Lists in java.util - ArrayList class', '7.2', 'out'),
]
