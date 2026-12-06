'use client'
// Trang giới thiệu kiểu kể chuyện theo cuộn (scrollytelling), học cách làm của TimBrik:
// sân khấu 3D dính toàn màn hình, thẻ chữ trượt qua, camera và độ nhấn chạy liên tục theo vị trí cuộn.
// Dùng trong Next.js: 'use client' + dynamic(() => import(...), { ssr: false }).
import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { Canvas, useThree } from '@react-three/fiber'
import Link from 'next/link'
import { StoryWorld, type Viewport } from './StoryWorld'
import { STEPS, type Step } from './data'
import styles from './StoryLanding.module.css'

const N = STEPS.length

function rich(s: string): ReactNode[] {
  // **đậm**, *nghiêng*, `code`
  const out: ReactNode[] = []
  const re = /(\*\*[^*]+\*\*|\*[^*]+\*|`[^`]+`)/g
  let last = 0, m: RegExpExecArray | null, k = 0
  while ((m = re.exec(s))) {
    if (m.index > last) out.push(s.slice(last, m.index))
    const t = m[0]
    if (t.startsWith('**')) out.push(<strong key={k++}>{t.slice(2, -2)}</strong>)
    else if (t.startsWith('`')) out.push(<code key={k++}>{t.slice(1, -1)}</code>)
    else out.push(<em key={k++}>{t.slice(1, -1)}</em>)
    last = m.index + t.length
  }
  if (last < s.length) out.push(s.slice(last))
  return out
}

function useMedia(q: string) {
  const [v, setV] = useState(() => typeof matchMedia === 'function' && matchMedia(q).matches)
  useEffect(() => {
    if (typeof matchMedia !== 'function') return
    const m = matchMedia(q), on = () => setV(m.matches)
    on(); m.addEventListener('change', on)
    return () => m.removeEventListener('change', on)
  }, [q])
  return v
}

function Bridge({ onInvalidate }: { onInvalidate: (fn: () => void) => void }) {
  const { invalidate } = useThree()
  useEffect(() => onInvalidate(invalidate), [invalidate, onInvalidate])
  return null
}

/** Giữ camera đứng yên khi thẻ đang ở giữa màn hình, chỉ chuyển ở nửa giữa quãng giữa hai thẻ. */
function hold(p: number) {
  const i = Math.floor(p), f = p - i
  return i + Math.min(1, Math.max(0, (f - 0.22) / 0.56))
}

export function StoryLanding({ fontUrl, libraryHref = '/', stepsHref = '#buoc-1' }: { fontUrl?: string; libraryHref?: string; stepsHref?: string }) {
  const narrow = useMedia('(max-width: 760px)')
  const reduced = useMedia('(prefers-reduced-motion: reduce)')
  const vp: Viewport = narrow ? 'narrow' : 'wide'
  const progress = useRef(0)
  const invalidateRef = useRef<() => void>(() => {})
  const stepEls = useRef<(HTMLElement | null)[]>([])
  const barRef = useRef<HTMLDivElement>(null)
  const [active, setActive] = useState(0)
  const [ready, setReady] = useState(false)
  // US-23 S-23-X1: fallback của <Canvas> chỉ là nội dung bên trong thẻ canvas (không hiện) và three ném lỗi
  // khi không tạo được WebGL — kiểm trước, không có WebGL thì hiện minh họa CSS thay cho canvas.
  const [webgl] = useState(() => {
    try { const c = document.createElement('canvas'); return !!(c.getContext('webgl2') || c.getContext('webgl')) } catch { return false }
  })

  const update = useCallback(() => {
    const els = stepEls.current
    if (els.some((e) => !e)) return
    const anchor = window.innerHeight * 0.5
    const mids = els.map((el) => { const r = el!.getBoundingClientRect(); return r.top + r.height / 2 })
    let p = 0
    if (anchor <= mids[0]) p = 0
    else if (anchor >= mids[N - 1]) p = N - 1
    else {
      let i = 0
      while (i < N - 1 && !(mids[i] <= anchor && anchor < mids[i + 1])) i++
      p = i + (anchor - mids[i]) / (mids[i + 1] - mids[i])
    }
    progress.current = hold(p)
    if (barRef.current) barRef.current.style.transform = `scaleX(${p / (N - 1)})`
    const a = Math.round(p)
    setActive((prev) => (prev === a ? prev : a))
    invalidateRef.current()
  }, [])

  useEffect(() => {
    let raf = 0
    const on = () => { cancelAnimationFrame(raf); raf = requestAnimationFrame(update) }
    window.addEventListener('scroll', on, { passive: true })
    window.addEventListener('resize', on)
    on()
    return () => { cancelAnimationFrame(raf); window.removeEventListener('scroll', on); window.removeEventListener('resize', on) }
  }, [update])

  const go = (i: number) => stepEls.current[i]?.scrollIntoView({ behavior: reduced ? 'auto' : 'smooth', block: 'center' })
  const setInvalidate = useCallback((fn: () => void) => { invalidateRef.current = fn; fn() }, [])
  const st: Step = STEPS[active]
  const lists = active === N - 1

  const canvas = useMemo(() => !webgl ? <div className="gt-fallback" aria-hidden="true" /> : (
    <Canvas frameloop="demand" shadows="percentage" dpr={[1, 2]} gl={{ antialias: true }}
      camera={{ fov: 30, near: 0.1, far: 160, position: [-7, 10, 12] }}
      onCreated={() => requestAnimationFrame(() => setReady(true))}
      fallback={<div className="gt-fallback" aria-hidden="true" />}>
      <Bridge onInvalidate={setInvalidate} />
      <StoryWorld progress={progress} vp={vp} reduced={reduced} font={fontUrl} />
    </Canvas>
  ), [webgl, vp, reduced, fontUrl, setInvalidate])

  return (
    <div className={'gt-root ' + styles.root}>
      <header className="gt-header">
        <Link className="gt-brand" href="/"><span className="gt-logo" aria-hidden="true"><i /><b /><b /></span>Giấy Ôn Tập</Link>
        <nav aria-label="Điều hướng chính" className="gt-nav">
          <a href={libraryHref}>Thư viện môn học</a>
          <a href="/results">Kết quả benchmark</a>
          <a className="gt-btn gt-btn-sm" href={libraryHref}>Mở môn học</a>
        </nav>
      </header>

      <section className="gt-story" aria-label="Giới thiệu theo từng bước">
        <div className={'gt-stage' + (ready || !webgl ? ' is-ready' : '')}>
          <div className="gt-canvas">{canvas}</div>
        </div>

        <div className="gt-steps">
          {STEPS.map((s, i) => (
            <section key={s.tl} id={'buoc-' + i} ref={(el) => { stepEls.current[i] = el }} className={'gt-step' + (i === 0 ? ' first' : '') + (i === active ? ' is-active' : '')} aria-label={s.eyebrow}>
              <div className="gt-card">
                <span className="gt-eyebrow">{s.eyebrow}</span>
                {i === 0 ? <h1>{s.title}</h1> : <h2>{s.title}</h2>}
                {s.body.map((b, k) => <p key={k} className={i === 0 && k === 1 ? 'muted' : ''}>{rich(b)}</p>)}
                {i === 0 && (
                  <div className="gt-actions">
                    <a className="gt-btn" href={libraryHref}>Mở thư viện môn học</a>
                    <a className="gt-btn2" href={stepsHref} onClick={(e) => { e.preventDefault(); go(1) }}>Xem từng bước</a>
                  </div>
                )}
                {i === 0 && <span className="gt-hint">↓ Cuộn để đi qua từng slide</span>}
                {i === N - 1 && (
                  <div className="gt-actions"><a className="gt-btn" href={libraryHref}>Bắt đầu với môn của bạn</a></div>
                )}
              </div>
            </section>
          ))}
        </div>
        <div className="gt-hud-wrap" aria-hidden="false"><div className="gt-hud">
          <div className="gt-pills" role="group" aria-label="Bộ slide">
            <button type="button" aria-pressed={!lists} className={!lists ? 'on' : ''} onClick={() => go(1)}>Stacks</button>
            <button type="button" aria-pressed={lists} className={lists ? 'on' : ''} onClick={() => go(N - 1)}>Lists</button>
          </div>
          <aside className="gt-stats" aria-live="polite">
            <div className="gt-stats-head" key={'h' + active}>
              <span className={'gt-big' + (st.big.length > 6 ? ' long' : '')}>{st.big}</span>
              <span className={'gt-tag tone-' + st.tone}>{st.tag}</span>
            </div>
            <dl key={'d' + active}>
              {st.rows.map((r) => <div key={r.k}><dt>{r.k}</dt><dd>{r.v}</dd></div>)}
            </dl>
            <small>Số liệu từ mô phỏng trên sách Goodrich 6th và slide FPT.</small>
          </aside>
          <nav className="gt-timeline" aria-label="Các bước">
            <div className="gt-track"><div className="gt-fill" ref={barRef} /></div>
            <ol>
              {STEPS.map((s, i) => (
                <li key={s.tl} className={i === active ? 'cur' : i < active ? 'past' : ''}>
                  <button type="button" aria-label={s.tl} aria-current={i === active ? 'step' : undefined} onClick={() => go(i)}>
                    <span className="dot" aria-hidden="true" /><span className="lbl">{s.tl}</span>
                  </button>
                </li>
              ))}
            </ol>
          </nav>
        </div></div>
      </section>

      <main className="gt-after">
        <span className="gt-eyebrow">Một môn học, ba việc</span>
        <h2>Đọc ít hơn, đúng trang hơn</h2>
        <ul className="gt-feats">
          <li><h3>Slide nào ứng với trang nào</h3><p>Mỗi slide được gắn vào tiểu mục và số trang của giáo trình, sửa tay được khi máy chọn sai.</p></li>
          <li><h3>Chỗ slide khác sách</h3><p>Câu của slide và câu nguyên văn của sách đặt cạnh nhau. Bạn quyết định ôn theo bên nào.</p></li>
          <li><h3>Hỏi bằng tiếng Việt</h3><p>Trả lời luôn kèm [mục, trang]. Không có trong giáo trình thì nói là không có.</p></li>
        </ul>
        <p className="gt-note">Giáo trình và câu hỏi được gửi tới Gemini để xử lý. Chỉ tải tài liệu bạn có quyền dùng.</p>
      </main>
    </div>
  )
}
