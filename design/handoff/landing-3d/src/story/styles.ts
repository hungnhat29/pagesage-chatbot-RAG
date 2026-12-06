// CSS của trang kể chuyện, dùng token DESIGN.md v2. Khi chuyển sang Next.js: tách thành StoryLanding.module.css
// hoặc lớp Tailwind tương ứng (giá trị giữ nguyên).
export const CSS = `
.gt-root{--bg:#F7F4EA;--sky:#EEF0E4;--surface:#FFFFFF;--line:#ECE6D3;--line2:#DDD5BF;--ink:#231B16;--text:#3B2F27;--muted:#6E5F53;
  --accent:#B5532F;--accent-hover:#8E3B1F;--accent-tint:#FBEDE6;--olive:#8D9059;--bark:#654D3E;--header:64px;
  --float:0 22px 48px -28px rgba(35,27,22,.45),0 1px 2px rgba(35,27,22,.06);--raise:0 10px 24px -16px rgba(35,27,22,.35),0 1px 2px rgba(35,27,22,.05);
  --ease:cubic-bezier(.2,.8,.2,1);
  background:var(--bg);color:var(--text);font:400 16px/1.6 'Be Vietnam Pro',system-ui,sans-serif;-webkit-font-smoothing:antialiased}
.gt-root *{box-sizing:border-box}
.gt-root a{color:var(--accent)}
.gt-header{position:sticky;top:0;z-index:30;height:var(--header);display:flex;align-items:center;justify-content:space-between;gap:16px;
  padding:0 clamp(16px,3vw,40px);background:rgba(255,255,255,.92);backdrop-filter:saturate(1.2) blur(8px);border-bottom:1px solid var(--line)}
.gt-brand{display:flex;align-items:center;gap:10px;font-weight:800;font-size:18px;letter-spacing:-.01em;color:var(--ink)!important;text-decoration:none}
.gt-logo{position:relative;width:30px;height:30px;border-radius:9px;background:var(--olive);display:inline-block}
.gt-logo i{position:absolute;left:8px;top:7px;width:14px;height:16px;border-radius:3px;background:#fff}
.gt-logo b{position:absolute;left:11px;top:12px;width:8px;height:2px;border-radius:2px;background:var(--olive)}
.gt-logo b+b{top:16px;width:6px}
.gt-nav{display:flex;align-items:center;gap:28px;font-size:15px;font-weight:500}
.gt-nav a{color:var(--text);text-decoration:none}
.gt-btn,.gt-btn2{display:inline-flex;align-items:center;justify-content:center;gap:8px;min-height:44px;padding:0 20px;border-radius:10px;
  font:600 15px/1.2 'Be Vietnam Pro',system-ui,sans-serif;text-decoration:none;cursor:pointer;transition:background-color .2s var(--ease),transform .2s var(--ease)}
.gt-btn{background:var(--accent);color:#fff!important;border:0;box-shadow:var(--raise)}
.gt-btn:hover{background:var(--accent-hover)}
.gt-btn2{background:#fff;color:var(--ink)!important;border:1px solid var(--line2)}
.gt-btn2:hover{background:var(--accent-tint)}
.gt-btn-sm{min-height:40px;padding:0 16px;font-size:14px}
.gt-root :focus-visible{outline:2px solid var(--accent);outline-offset:2px;border-radius:10px}

/* sân khấu dính toàn màn hình */
.gt-story{position:relative}
.gt-stage{position:sticky;top:var(--header);height:calc(100svh - var(--header));overflow:hidden;background:var(--sky)}
.gt-canvas{position:absolute;inset:0;opacity:0;transition:opacity .6s var(--ease)}
.gt-stage.is-ready .gt-canvas{opacity:1}
.gt-canvas canvas{display:block}
.gt-fallback{position:absolute;inset:0;background:radial-gradient(60% 50% at 65% 55%,#F5EECD 0,#F5EECD 40%,transparent 41%),linear-gradient(180deg,#EEF0E4,#D9DBBC)}
.gt-hud-wrap{position:absolute;inset:0;z-index:3;pointer-events:none}
.gt-hud{position:sticky;top:var(--header);height:calc(100svh - var(--header))}
.gt-hud>*{pointer-events:auto}
.gt-stage{z-index:1}
.gt-steps{position:relative;z-index:2;margin-top:calc(-1 * (100svh - var(--header)))}
.gt-step{min-height:calc(100svh - var(--header));display:flex;align-items:center;padding:96px clamp(16px,4vw,64px);pointer-events:none}
.gt-step.first{min-height:calc(100svh - var(--header))}
.gt-step:last-child{min-height:calc(100svh - var(--header) + 120px)}
.gt-card{pointer-events:auto;width:min(440px,100%);background:rgba(255,255,255,.96);border:1px solid var(--line);border-radius:16px;box-shadow:var(--float);
  padding:28px 30px;display:flex;flex-direction:column;gap:14px;opacity:.55;transform:translateY(8px);transition:opacity .35s var(--ease),transform .35s var(--ease)}
.gt-step.is-active .gt-card{opacity:1;transform:none}
.gt-eyebrow{font-size:13px;font-weight:700;letter-spacing:.04em;text-transform:uppercase;color:var(--accent)}
.gt-card h1{margin:0;font-size:clamp(30px,3.2vw,40px);font-weight:800;line-height:1.15;letter-spacing:-.02em;color:var(--ink)}
.gt-card h2,.gt-after h2{margin:0;font-size:24px;font-weight:800;line-height:1.25;letter-spacing:-.01em;color:var(--ink)}
.gt-card p{margin:0;line-height:1.7}
.gt-card p.muted{font-size:15px;color:var(--muted)}
.gt-card strong{color:var(--ink)}
.gt-card code{font-family:'JetBrains Mono',ui-monospace,monospace;font-size:.88em;background:#F1EDE0;padding:1px 6px;border-radius:6px;color:var(--ink)}
.gt-actions{display:flex;gap:10px;flex-wrap:wrap}
.gt-hint{font-size:14px;color:var(--muted)}

/* lớp phủ trên sân khấu */
.gt-pills{position:absolute;left:clamp(16px,3vw,40px);top:20px;z-index:3;display:inline-flex;gap:4px;padding:4px;background:#fff;border:1px solid var(--line);border-radius:999px;box-shadow:var(--raise)}
.gt-pills button{min-height:36px;padding:0 16px;border:0;border-radius:999px;background:transparent;color:var(--text);font:600 13px/1 'Be Vietnam Pro',sans-serif;cursor:pointer;transition:background-color .2s var(--ease),color .2s var(--ease)}
.gt-pills button.on{background:var(--ink);color:#fff;font-weight:700}
.gt-stats{position:absolute;right:clamp(16px,3vw,40px);top:20px;z-index:3;width:300px;background:rgba(255,255,255,.96);border:1px solid var(--line);border-radius:16px;box-shadow:var(--float);padding:20px 22px;display:flex;flex-direction:column;gap:10px}
.gt-big.long{font-size:44px}
.gt-stats-head{display:flex;flex-wrap:wrap;justify-content:space-between;align-items:flex-start;gap:8px;animation:gt-in .32s var(--ease)}
.gt-big{font-size:56px;font-weight:800;line-height:1;letter-spacing:-.03em;color:var(--ink)}
.gt-tag{display:inline-flex;align-items:center;font-size:12px;font-weight:700;line-height:1;padding:6px 10px;border-radius:999px;white-space:nowrap}
.tone-muted{background:#F1EDE0;color:var(--muted)}.tone-ok{background:#E6E8CF;color:#4A4D27}.tone-conflict{background:#F7DED3;color:#8E3B1F}
.tone-out{background:#F6E7C1;color:#6F4E0E}.tone-notin{background:#DCE6EA;color:#34505C}
.gt-stats dl{margin:0;animation:gt-in .32s var(--ease)}
.gt-stats dl div{display:flex;justify-content:space-between;gap:12px;padding:7px 0;border-top:1px solid var(--line);font-size:13px}
.gt-stats dt{color:var(--muted)}.gt-stats dd{margin:0;font-weight:700;color:var(--ink);text-align:right}
.gt-stats small{font-size:12px;color:var(--muted);border-top:1px solid var(--line);padding-top:8px}
@keyframes gt-in{from{opacity:0;transform:translateY(6px)}to{opacity:1;transform:none}}

.gt-timeline{position:absolute;left:clamp(16px,3vw,40px);right:clamp(16px,3vw,40px);bottom:18px;z-index:3}
.gt-track{position:absolute;left:12px;right:12px;top:7px;height:2px;border-radius:2px;background:rgba(35,27,22,.18)}
.gt-fill{height:2px;border-radius:2px;background:var(--accent);transform-origin:left;transform:scaleX(0)}
.gt-timeline ol{list-style:none;margin:0;padding:0;display:flex;justify-content:space-between}
.gt-timeline button{display:flex;flex-direction:column;align-items:center;gap:6px;min-height:44px;padding:0 4px;border:0;background:transparent;cursor:pointer;font:700 12px/1 'Be Vietnam Pro',sans-serif;color:var(--ink)}
.gt-timeline .dot{width:10px;height:10px;margin-top:2px;border-radius:50%;background:#fff;border:2px solid rgba(35,27,22,.45);transition:all .25s var(--ease)}
.gt-timeline .past .dot{background:var(--accent);border-color:#fff}
.gt-timeline .cur .dot{width:14px;height:14px;margin-top:0;background:var(--accent);border-color:var(--accent);box-shadow:0 0 0 4px rgba(181,83,47,.2)}
.gt-timeline .lbl{padding:4px 8px;border-radius:6px;background:#fff;box-shadow:0 1px 2px rgba(35,27,22,.12);transition:background-color .25s var(--ease),color .25s var(--ease)}
.gt-timeline .cur .lbl{background:var(--accent);color:#fff}

/* sau phần kể chuyện */
.gt-after{position:relative;z-index:2;background:var(--bg);max-width:1240px;margin:0 auto;padding:72px clamp(16px,3vw,24px) 80px;display:flex;flex-direction:column;gap:20px}
.gt-feats{list-style:none;margin:0;padding:0;display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:20px}
.gt-feats li{background:#fff;border:1px solid var(--line);border-radius:16px;box-shadow:var(--float);padding:24px}
.gt-feats h3{margin:0 0 8px;font-size:18px;font-weight:700;color:var(--ink)}
.gt-feats p{margin:0;font-size:15px}
.gt-note{margin:0;font-size:13px;color:var(--muted)}

/* màn hẹp: thẻ chữ thành tấm đáy, bảng số gọn lại, nhãn timeline chỉ hiện bước hiện tại */
@media (max-width:760px){
  .gt-nav a:not(.gt-btn){display:none}
  .gt-pills{display:none}
  .gt-stats{left:12px;right:12px;top:12px;width:auto;padding:12px 14px;gap:6px}
  .gt-big,.gt-big.long{font-size:30px}
  .gt-stats dl div:nth-child(n+3),.gt-stats small{display:none}
  .gt-step{align-items:flex-end;padding:0 12px 92px}
  .gt-card{width:100%;padding:20px 20px;gap:10px}
  .gt-card h1{font-size:28px}
  .gt-card h2{font-size:20px}
  .gt-card p{font-size:15px;line-height:1.6}
  .gt-timeline{left:12px;right:12px;bottom:12px}
  .gt-timeline .lbl{display:none}
  .gt-timeline .cur .lbl{display:inline-block;white-space:nowrap}
  .gt-timeline button{min-height:40px}
}
@media (prefers-reduced-motion:reduce){.gt-card,.gt-canvas,.gt-stats-head,.gt-stats dl{transition:none;animation:none}}
`
