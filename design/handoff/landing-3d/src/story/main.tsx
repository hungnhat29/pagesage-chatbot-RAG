// Bản xem thử độc lập (không cần Next.js): mở index.html là chạy, kể cả từ file://.
import { createRoot } from 'react-dom/client'
import fontUrl from '../../assets/BeVietnamPro_600SemiBold.ttf'
import { StoryLanding } from './StoryLanding'

// Trang web (artifact, Next.js): font là tệp cùng nguồn, vì CSP chặn fetch('data:...').
// Mở từ file://: không fetch được tệp, nên dùng bản nhúng data URL.
const font = location.protocol === 'file:' ? fontUrl : new URL('BeVietnamPro-600.ttf', location.href).href
createRoot(document.getElementById('root')!).render(<StoryLanding fontUrl={font} libraryHref="#" />)
