// Bản xem thử: nền 3D + giao diện kính cho trang "Thư viện môn học" và "Đối chiếu" (bảng).
import { createRoot } from 'react-dom/client'
import { useEffect, useState } from 'react'
import { AmbientBackground, AMBIENT_CSS, type AmbientMode } from './AmbientBackground'
import { GLASS_CSS } from './glass'

function useReduced() {
  return typeof matchMedia === 'function' && matchMedia('(prefers-reduced-motion: reduce)').matches
}

function App() {
  const reduced = useReduced()
  const [bg, setBg] = useState<AmbientMode>('on')
  const [solid, setSolid] = useState(false)
  useEffect(() => { document.documentElement.dataset.surface = solid ? 'solid' : '' }, [solid])
  const [page, setPage] = useState<'lib' | 'table'>(new URLSearchParams(location.search).get('p') === 'table' ? 'table' : 'lib')
  return (
    <>
      <style>{AMBIENT_CSS + GLASS_CSS}</style>
      <AmbientBackground mode={bg} reduced={reduced} />
      <div className="app">
        <header className="g-nav glass">
          <a className="brand" href="#"><span className="logo" aria-hidden="true" />Giấy Ôn Tập</a>
          <nav className="links">
            <button className={page === 'lib' ? 'on' : ''} onClick={() => setPage('lib')}>Thư viện môn học</button>
            <button className={page === 'table' ? 'on' : ''} onClick={() => setPage('table')}>Đối chiếu</button>
            <a href="#">Kết quả benchmark</a>
          </nav>
          <div className="prefs" role="group" aria-label="Hiển thị nền">
            <label className="toggle"><input type="checkbox" checked={bg === 'on'} onChange={(e) => setBg(e.target.checked ? 'on' : 'still')} /> Nền chuyển động</label>
            <label className="toggle"><input type="checkbox" checked={solid} onChange={(e) => setSolid(e.target.checked)} /> Mặt nền đặc</label>
          </div>
          <a className="btn" href="#">Mở môn học</a>
        </header>
        {page === 'lib' ? <Library /> : <Table />}
      </div>
    </>
  )
}

function Library() {
  return (
    <main className="wrap">
      <section className="hero tint">
        <div>
          <span className="eyebrow">Thư viện</span>
          <h1>Môn học của bạn</h1>
          <p>Mỗi môn có một giáo trình <b>CHÍNH</b> và các slide của giảng viên làm nguồn <b>PHỤ</b>.</p>
        </div>
        <form className="create" onSubmit={(e) => e.preventDefault()}>
          <label htmlFor="n">Tên môn học</label>
          <div className="row"><input id="n" placeholder="Ví dụ: Hệ điều hành" /><button className="btn">Tạo môn học</button></div>
        </form>
      </section>
      <section className="grid">
        <article className="card tint">
          <div className="card-top"><h3>CTDL&amp;GT Java</h3><span className="tag ok">Sẵn sàng</span></div>
          <div className="surface">
            <p><span className="tag main">CHÍNH</span> DSA in Java, 6th Ed. · 738 trang</p>
            <p><span className="tag sub">PHỤ</span> 2A-Stacks, 1-ListDataStructures</p>
            <a className="warn" href="#">3 chỗ slide khác sách cần xác nhận</a>
          </div>
          <a className="btn" href="#">Mở môn học</a>
        </article>
        <article className="card tint">
          <div className="card-top"><h3>Mạng máy tính</h3><span className="tag out">Đang hoàn tất 62%</span></div>
          <div className="surface">
            <p><span className="tag main">CHÍNH</span> [Tên giáo trình].pdf</p>
            <div className="bar"><i style={{ width: '62%' }} /></div>
            <p className="muted">Đã dùng được: mục lục và tìm từ khóa.</p>
          </div>
          <a className="btn2" href="#">Mở môn học</a>
        </article>
        <article className="card tint">
          <div className="card-top"><h3>Trí tuệ nhân tạo</h3><span className="tag muted-t">Trống</span></div>
          <div className="surface"><p className="muted">Tải giáo trình PDF để bắt đầu.</p></div>
          <a className="btn2" href="#">Tải giáo trình</a>
        </article>
      </section>
    </main>
  )
}

const ROWS: [string, string, string, string, string, string][] = [
  ['Stacks 3', 'What is a stack?', '6.1.1', 'The Stack Abstract Data Type', 'tr. 227', 'ok'],
  ['Stacks 5', 'Stack Exceptions', '6.1.1', 'The Stack Abstract Data Type', 'tr. 227', 'conflict'],
  ['Stacks 7', 'Stack in computer memory', '15.1.1', 'Stacks in the Java Virtual Machine', 'tr. 688', 'out'],
  ['Stacks 10', 'Array implementation of a stack', '6.1.2', 'A Simple Array-Based Stack Implementation', 'tr. 230', 'conflict'],
  ['Stacks 13', 'Convert decimal integer number to binary', '—', '', '—', 'notin'],
  ['Lists 7', 'Singly Linked Lists', '3.2', 'Singly Linked Lists', 'tr. 122', 'ok'],
]
const LBL: Record<string, string> = { ok: 'Khớp', conflict: 'Lệch sách', out: 'Ngoài phần đọc', notin: 'Không có trong sách' }

function Table() {
  return (
    <main className="wrap">
      <section className="hero glass slim">
        <div><a className="back" href="#">← Thư viện môn học</a><h1>CTDL&amp;GT Java</h1></div>
        <nav className="pills glass-inner">
          {['Giáo trình', 'Tài liệu phụ', 'Đối chiếu', 'Kiểm tra lệch', 'Hỏi đáp', 'Lộ trình ôn'].map((t) => <button key={t} className={t === 'Đối chiếu' ? 'on' : ''}>{t}</button>)}
        </nav>
      </section>
      <section className="panel tint">
        <div className="panel-head"><h2>Đối chiếu slide ↔ sách</h2><span className="muted">16 slide nội dung · mẫu</span></div>
        <div className="surface solid table-wrap">
          <table>
            <thead><tr><th>Slide</th><th>Tiêu đề slide</th><th>Tiểu mục sách</th><th>Trang</th><th>Ghi chú</th></tr></thead>
            <tbody>
              {ROWS.map((r) => (
                <tr key={r[0]}><td><b>{r[0]}</b></td><td>{r[1]}</td><td><b>{r[2]}</b><br /><small>{r[3]}</small></td><td>{r[4]}</td><td><span className={'tag ' + r[5]}>{LBL[r[5]]}</span></td></tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </main>
  )
}

createRoot(document.getElementById('root')!).render(<App />)
