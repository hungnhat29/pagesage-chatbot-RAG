// Màu lấy đúng từ DESIGN.md (token). Không thêm màu ngoài token, trừ màu đèn (#FFF1D6) như DESIGN.md cho phép.
export const C = {
  paperBase: '#F5EECD',
  paperLight: '#FBF7E6',
  paperDeep: '#EBE1B8',
  paperKraft: '#D9C9A3',
  inkStrong: '#2E231C',
  inkDefault: '#3B2C23',
  bark300: '#938278',
  bark500: '#654D3E',
  bark700: '#4C3A2E',
  olive300: '#AFB18B',
  olive500: '#8D9059',
  olive700: '#5C5F33',
  sage200: '#E8E8D6',
  sage300: '#D6D6B7',
  sage500: '#C5C598',
  sage700: '#9E9E7A',
  conflictPaper: '#E07A5F',
  warningPaper: '#D9A54A',
  successPaper: '#B5B87A',
  light: '#FFF1D6',
} as const

// Nhịp stop motion: 12 khung/giây (DESIGN.md › Motion).
export const FRAME_MS = 83
export const LAYER = 0.06 // spacing.layer → độ nhấc một lớp giấy
