// Lớp kính (liquid glass nhẹ) theo DESIGN.md v2.1.
// 3 tầng bề mặt:
//  1. .glass  — kính có làm mờ (backdrop-filter): CHỈ cho khung — thanh điều hướng, đầu trang, thanh công cụ, ô nhập chat.
//              Tối đa 2–3 bề mặt .glass mỗi màn hình, không lồng .glass trong .glass.
//  2. .tint   — kính giả không làm mờ (nền kem 82% + viền sáng + bóng): thẻ, panel. Rẻ, không phải tính lại mỗi khung.
//  3. .surface / .surface.solid — lớp nội dung gần đặc (≥86% / 96%): bảng, đọc giáo trình, hội thoại, biểu mẫu.
// html[data-surface="solid"] (công tắc "Mặt nền đặc") làm mọi lớp thành đặc.
export const GLASS_CSS = `
:root{--ink:#231B16;--text:#3B2F27;--muted:#6E5F53;--accent:#B5532F;--accent-hover:#8E3B1F;--bark:#654D3E;--olive:#8D9059;
  --glass-bg:linear-gradient(135deg,rgba(255,255,255,.62),rgba(255,255,255,.34));
  --glass-border:rgba(255,255,255,.7);
  --glass-shadow:inset 0 1px 0 rgba(255,255,255,.9),inset 0 -1px 0 rgba(255,255,255,.25),0 24px 60px -30px rgba(35,27,22,.45),0 2px 6px -2px rgba(35,27,22,.08);
  --glass-blur:blur(16px) saturate(1.4);--surface:rgba(255,253,246,.86);--surface-solid:rgba(255,253,246,.96)}
*{box-sizing:border-box}
body{margin:0;font:400 16px/1.6 'Be Vietnam Pro',system-ui,sans-serif;color:var(--text);-webkit-font-smoothing:antialiased}
.app{position:relative;z-index:1;min-height:100vh;padding:16px clamp(12px,3vw,32px) 48px}
.glass{position:relative;background:var(--glass-bg);-webkit-backdrop-filter:var(--glass-blur);backdrop-filter:var(--glass-blur);
  border:1px solid var(--glass-border);border-radius:24px;box-shadow:var(--glass-shadow);isolation:isolate}
.glass::before{content:"";position:absolute;inset:0;border-radius:inherit;pointer-events:none;z-index:-1;
  background:linear-gradient(160deg,rgba(255,255,255,.55) 0%,rgba(255,255,255,0) 38%),radial-gradient(120% 60% at 50% -10%,rgba(255,255,255,.35),rgba(255,255,255,0) 60%)}
.tint{position:relative;background:linear-gradient(135deg,rgba(255,253,246,.86),rgba(255,253,246,.74));border:1px solid rgba(255,255,255,.75);
  border-radius:24px;box-shadow:inset 0 1px 0 rgba(255,255,255,.9),0 24px 60px -32px rgba(35,27,22,.4),0 2px 6px -2px rgba(35,27,22,.06)}
html[data-surface="solid"] .glass,html[data-surface="solid"] .tint{background:#FFFDF6;backdrop-filter:none;-webkit-backdrop-filter:none}
html[data-surface="solid"] .surface{background:#FFFDF6}
@supports not ((backdrop-filter:blur(1px)) or (-webkit-backdrop-filter:blur(1px))){.glass{background:rgba(255,253,246,.92)}}
@media (prefers-reduced-transparency:reduce){.glass,.tint{background:rgba(255,253,246,.96);backdrop-filter:none;-webkit-backdrop-filter:none}}
.surface{background:var(--surface);border:1px solid rgba(255,255,255,.8);border-radius:16px;padding:14px 16px}
.surface.solid{background:var(--surface-solid)}
.g-nav{position:sticky;top:16px;z-index:10;max-width:1240px;margin:0 auto;display:flex;align-items:center;gap:20px;padding:10px 12px 10px 18px;border-radius:999px}
.brand{display:flex;align-items:center;gap:10px;font-weight:800;font-size:18px;color:var(--ink);text-decoration:none}
.logo{width:30px;height:30px;border-radius:9px;background:var(--olive);box-shadow:inset 0 1px 0 rgba(255,255,255,.5)}
.links{display:flex;gap:4px;margin-left:auto}
.links button,.links a,.pills button{min-height:40px;padding:0 16px;border:0;border-radius:999px;background:transparent;color:var(--text);font-family:inherit;font-size:14px;font-weight:600;line-height:1;text-decoration:none;display:inline-flex;align-items:center;cursor:pointer}
.links .on,.pills .on{background:var(--ink);color:#fff}
.toggle input{accent-color:var(--olive);width:16px;height:16px}
.prefs{display:flex;gap:14px}
.toggle{display:flex;gap:6px;align-items:center;font-size:13px;color:var(--muted)}
.btn,.btn2{display:inline-flex;align-items:center;justify-content:center;min-height:44px;padding:0 20px;border-radius:999px;font-family:inherit;font-size:15px;font-weight:600;line-height:1;text-decoration:none;cursor:pointer;border:0;white-space:nowrap}
.btn{background:var(--accent);color:#fff;box-shadow:inset 0 1px 0 rgba(255,255,255,.35),0 10px 24px -12px rgba(181,83,47,.7)}
.btn:hover{background:var(--accent-hover)}
.btn2{background:rgba(255,255,255,.7);color:var(--ink);border:1px solid rgba(255,255,255,.9)}
.wrap{max-width:1240px;margin:28px auto 0;display:flex;flex-direction:column;gap:24px}
.hero{display:flex;flex-wrap:wrap;gap:24px;align-items:flex-end;justify-content:space-between;padding:32px 36px}
.hero.slim{padding:22px 26px;align-items:center}
.eyebrow{font-size:13px;font-weight:700;letter-spacing:.04em;text-transform:uppercase;color:var(--accent)}
h1{margin:6px 0 8px;font-size:40px;font-weight:800;line-height:1.15;letter-spacing:-.02em;color:var(--ink)}
.hero.slim h1{font-size:32px;margin:2px 0 0}
.hero p{margin:0;max-width:560px;font-size:17px}
.back{font-size:14px;font-weight:600;color:var(--accent);text-decoration:none}
.create{display:flex;flex-direction:column;gap:6px}
.create label{font-size:13px;font-weight:600;color:var(--muted)}
.row{display:flex;gap:8px}
input:not([type=checkbox]){min-height:44px;padding:0 16px;border-radius:999px;border:1px solid rgba(255,255,255,.9);background:rgba(255,255,255,.75);font-family:inherit;font-size:15px;color:var(--ink);width:240px}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(320px,1fr));gap:20px}
.card{padding:22px;display:flex;flex-direction:column;gap:14px}
.card-top{display:flex;justify-content:space-between;align-items:center;gap:8px}
.card h3{margin:0;font-size:20px;font-weight:800;color:var(--ink)}
.card .surface p{margin:0 0 8px;font-size:14px;display:flex;gap:8px;align-items:center}
.card .btn,.card .btn2{align-self:flex-start}
.tag{display:inline-flex;align-items:center;font-size:12px;font-weight:700;line-height:1;padding:6px 10px;border-radius:999px;white-space:nowrap}
.tag.ok{background:#E6E8CF;color:#4A4D27}.tag.conflict{background:#F7DED3;color:#8E3B1F}.tag.out{background:#F6E7C1;color:#6F4E0E}
.tag.notin{background:#DCE6EA;color:#34505C}.tag.main{background:var(--bark);color:#fff}.tag.sub{background:#E9EAD5;color:#4A4D27}.tag.muted-t{background:#F1EDE0;color:var(--muted)}
.warn{display:block;margin-top:4px;padding:10px 12px;border-radius:12px;background:#FBEDE6;color:#8E3B1F;font-size:14px;font-weight:600;text-decoration:none}
.bar{height:8px;border-radius:999px;background:rgba(35,27,22,.08);overflow:hidden;margin:4px 0 8px}.bar i{display:block;height:100%;border-radius:999px;background:var(--olive)}
.muted{color:var(--muted);font-size:14px}
.pills{display:flex;flex-wrap:wrap;gap:4px;padding:4px;border-radius:999px}
.glass-inner{background:rgba(255,255,255,.55);border:1px solid rgba(255,255,255,.85)}
.panel{padding:22px}
.panel-head{display:flex;justify-content:space-between;align-items:baseline;margin:0 4px 14px}
.panel h2{margin:0;font-size:22px;font-weight:800;color:var(--ink)}
.table-wrap{overflow-x:auto;padding:4px 8px}
table{width:100%;border-collapse:collapse;font-size:15px;min-width:760px}
th{text-align:left;font-size:13px;font-weight:600;color:var(--muted);padding:12px}
td{padding:12px;border-top:1px solid #ECE6D3;vertical-align:top}
td b{color:var(--ink)} td small{color:var(--muted)}
@media (max-width:760px){.links,.prefs{display:none}.g-nav{border-radius:20px}h1{font-size:30px}.hero{padding:22px}input{width:100%}}
`
