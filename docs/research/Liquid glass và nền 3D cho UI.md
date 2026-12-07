# Kính lỏng cho khung, nền đặc cho chữ

**Kết luận chính:** hiệu ứng trong ảnh mẫu nên được dựng bằng **CSS glass trên DOM** (`backdrop-filter`), đặt trên **một canvas R3F cố định** vẽ 3–6 quả cầu. Mỗi quả cầu là một billboard dùng shader unlit tự viết, tô gradient vàng–xanh và có mép mờ. Không dùng `MeshTransmissionMaterial`, cũng không dùng khúc xạ SVG; khúc xạ chỉ nên thử, nếu muốn, ở trang giới thiệu. Lý do: kính WebGL không khúc xạ được chữ HTML, còn khúc xạ SVG chỉ chạy trên Chromium. Thứ tốn GPU nhất trong thiết kế này là `backdrop-filter` phải làm mờ lại mỗi khung hình khi canvas phía sau chuyển động, chứ không phải các quả cầu. Muốn vừa đẹp vừa đọc được trên trang bảng, trang hỏi đáp và trang đọc giáo trình thì cần mô hình **3 tầng bề mặt**. Kính thật chỉ dùng cho phần khung (nav, toolbar, ô nhập chat), tối đa 2–3 mặt mờ mỗi màn hình và không lồng nhau. Thẻ lớn "trông như kính" chỉ là lớp tô màu gần đục, không blur. Mọi vùng chứa dữ liệu dùng bề mặt đặc với độ đục ≥ 0,94. Nền 3D chạy ở chế độ `flat`, dpr 0,75–1, `powerPreference: "low-power"`, giới hạn khoảng 30 fps, dừng khi tab bị ẩn, và tự lùi về nền CSS tĩnh khi máy yếu. Phần tiếp cận dành cho người khuyết tật gồm: nút dừng nền (WCAG 2.2.2), khung hình tĩnh khi bật `prefers-reduced-motion`, nút "mặt nền đặc" ngay trong ứng dụng, và unit test tương phản trên các màu nền xấu nhất. Trước khi code phải sửa luật trong CLAUDE.md ("Trang dữ liệu không dùng canvas 3D", "Cảnh 3D… chưa dùng trong 3 sprint này") và bổ sung DESIGN.md qua `/sdd-spec`, đúng quy trình SDD + TDD của nhóm.

Quy ước trong báo cáo: **[CHƯA KIỂM CHỨNG]** đánh dấu những con số hoặc hành vi chưa có nguồn chính thức xác nhận hoặc chưa được đo. Những giá trị đó là điểm xuất phát, phải đo hoặc test lại. Các tỉ lệ tương phản trong báo cáo do người viết tự tính theo công thức WCAG trên bảng màu của dự án và có thể tái lập bằng unit test ở mục 5.

## DOM glass phủ trên canvas quả cầu, vì kính WebGL không khúc xạ được chữ

Có ba cách dựng hiệu ứng này. Cách "xịn" nhất về mặt vật lý là dùng `MeshTransmissionMaterial` của drei. Cách này loại ngay. Kính của three.js chỉ khúc xạ được những gì nằm trong scene WebGL, **không khúc xạ được chữ HTML đang hiển thị**. Các cách lách đều phải đưa chữ vào WebGL hoặc dùng CSS3DRenderer ([three.js forum](https://discourse.threejs.org/t/how-to-create-glass-material-that-refracts-elements-in-dom/53625)), tức là mất khả năng chọn chữ, mất trợ năng và mất khả năng test bằng Playwright. Vật liệu này còn phải render scene thêm một lần mỗi khung hình. Trên forum có nhiều luồng than về hiệu năng của nó và về số draw call tăng khi bật transmission ([forum 1](https://discourse.threejs.org/t/meshtransmissionmaterial-poor-performances-urgent/68566), [forum 2](https://discourse.threejs.org/t/draw-call-and-triangles-amount-increases-when-having-a-physical-material-with-transmission/46663)).

Cách thứ hai là khúc xạ "liquid glass" thật bằng SVG: dùng `feDisplacementMap` và gọi nó qua `backdrop-filter: url(#id)`. Kube.io dựng được bản rất đẹp theo định luật Snell, với bản đồ dịch chuyển tính sẵn, nhưng **chỉ chạy trên Chromium**. Map phải khớp đúng kích thước phần tử, đổi kích thước thì phải dựng lại map rất tốn, và chính tác giả gọi code đó là proof of concept ([kube.io qua bản mirror](https://hn.jakechampion.name/reader/https://kube.io/blog/liquid-glass-css-svg)). Tệ hơn, Safari và Firefox bỏ qua hiệu ứng mà không báo lỗi, trong khi `@supports` vẫn trả về "có hỗ trợ", nên phải dò engine bằng tay ([DEV/devyatov](https://dev.to/devyatov/liquid-glass-on-the-web-6-ways-to-build-it-with-css-and-svg-3m07)). Thư viện `liquid-glass-react` tự ghi trong README rằng Safari và Firefox "only partially support the effect (displacement will not be visible)" ([GitHub rdev/liquid-glass-react](https://github.com/rdev/liquid-glass-react)). Thư viện `@specy/liquid-glass` thì dựng bằng Three.js từ một ảnh chụp nền, khởi tạo "expensive", và không tự theo kịp khi phần tử đổi vị trí ([README](https://cdn.jsdelivr.net/npm/@specy/liquid-glass-react@1.0.2/README.md)). Với một ứng dụng nhiều chữ, khúc xạ còn làm méo chữ phía sau và khiến Chromium với Safari hiển thị khác nhau, nên ảnh chụp so sánh trong Playwright sẽ không ổn định. Kết luận: nếu muốn, chỉ dùng khúc xạ cho **viền thẻ hero ở trang giới thiệu**, bật riêng cho Chromium và có bản blur thường làm dự phòng.

Cách được chọn là cách thứ ba: **quả cầu vẽ bằng R3F nằm cố định phía sau, kính là CSS trên DOM phía trước**. Chữ vẫn sắc nét, chọn được, đọc được bằng trình đọc màn hình và test được. Bài học quan trọng nhất đến từ một trường hợp thực tế. Một nền R3F gồm 20 quả cầu instanced bị giật trên điện thoại yếu, nhưng chỉ khi có nội dung đè lên. Nguyên nhân là `backdrop-filter: blur(1rem)` của lớp phủ. drcmda, maintainer của pmndrs, đã gỡ nó khỏi dự án thật vì "it can absolutely wreck some systems", và nói thêm rằng "20 instanced spheres wont do a thing to performance" ([three.js forum](https://discourse.threejs.org/t/performance-drop-only-when-the-animation-is-behind-the-page-react-three-fiber/30101)). Blur là phép tích chập, kết quả chỉ được cache khi dữ liệu đầu vào không đổi ([Chrome Developers](https://developer.chrome.com/blog/animated-blur?hl=en)). Khi canvas phía sau đổi mỗi khung hình, mọi tấm kính đè lên nó phải làm mờ lại mỗi khung hình. Đây là suy luận từ cơ chế, chưa có tài liệu chính thức nào nói thẳng **[CHƯA KIỂM CHỨNG]**. web.dev cũng cảnh báo: "`backdrop-filter` may harm performance. Test it before deploying" ([web.dev](https://web.dev/articles/backdrop-filter?hl=en)). Mọi quyết định ở các mục sau đều xoay quanh việc giảm **diện tích kính × bán kính blur × tần số khung hình**.

Bản thân các quả cầu thì không cần vật liệu vật lý, đèn hay post-processing. Hiệu ứng depth of field kiểu `BokehPass` hay `<DepthOfField>` là nhiều pass chạy trên toàn màn hình ([three.js BokehPass](https://threejs.org/docs/pages/BokehPass.html)). Codrops coi đó là hiệu ứng "resource-intensive" và khuyên tránh đèn động ([Codrops 2025](https://tympanus.net/codrops/2025/02/11/building-efficient-three-js-scenes-optimize-performance-while-maintaining-quality/)). Cách rẻ nhất mà vẫn giống ảnh mẫu là các quad hướng về camera. Shader tô gradient hai màu, giả pháp tuyến cầu để tạo viền fresnel sáng nhẹ, và cho mép mờ bằng `smoothstep`; quả ở xa có mép mềm hơn để giả độ sâu trường ảnh. Lưu ý thêm: `Canvas` của R3F mặc định dùng ACES tone mapping, làm lệch các màu vàng–xanh bão hòa. Prop `flat` chuyển sang NoToneMapping để màu bám đúng token ([R3F Canvas API](https://r3f.docs.pmnd.rs/api/canvas)).

## Ba tầng bề mặt quyết định chữ có đọc được hay không

Apple, tác giả của Liquid Glass, viết rõ: kính là "a distinct functional layer for controls and navigation… that floats above the content layer", và "**Don't use Liquid Glass in the content layer**… use standard materials for elements in the content layer". Apple cũng dặn "Use Liquid Glass effects sparingly" ([Apple HIG Materials](https://developer.apple.com/design/human-interface-guidelines/materials.md)). Microsoft đi tới cùng kết luận. Acrylic chỉ dành cho bề mặt tạm thời như flyout và menu ngữ cảnh. Với các pane chia vùng nội dung thì "use an opaque background instead of acrylic", và cũng dặn "Avoid layering multiple acrylic surfaces" ([Microsoft Learn, Acrylic](https://learn.microsoft.com/en-us/windows/apps/design/style/acrylic)). Mẫu W3C COGA nói thẳng hơn: "use solid backgrounds for blocks of text", vì nền phía sau làm giảm số chữ mắt bám được ([W3C WAI](https://www.w3.org/WAI/WCAG2/supplemental/patterns/o3p11-unobscured-foreground)). Chính Apple cũng phải lùi bước. iOS 26.1 thêm chế độ "Tinted" để tăng độ đục ([MacRumors](https://www.macrumors.com/2025/10/20/ios-26-1-transparency-option-liquid-glass/)). Bản beta iOS 27 thêm thanh trượt độ trong suốt, kéo hết về một đầu thì kính "essentially completely opaque" ([9to5Mac](https://9to5mac.com/2026/06/12/ios-27-fixes-liquid-glass-and-not-just-with-a-slider/)). NN/g mô tả Liquid Glass trên iOS 26 là "constantly pulling focus" ([tóm tắt NN/g](https://anderegg.ca/2025/10/12/nielsen-norman-group-on-ios-26-usability)). Từ đó rút ra hai điều: không có một độ đục mặc định nào đúng cho mọi người, và người dùng cần một nút điều khiển.

Không nguồn chính thức nào đưa ra con số "độ đục tối thiểu cho chữ thân bài". Cụm "70–85%" truyền tai nhau cũng không xuất hiện trong nguồn uy tín nào. Vì vậy các giá trị dưới đây được chọn để **qua bài test tương phản trên các màu nền xấu nhất** (mục 5). Bán kính blur giữ ở mức vừa phải. Hai nguồn đang mâu thuẫn: NN/g nói blur càng lớn càng dễ đọc trên nền phức tạp ([NN/g](https://www.nngroup.com/articles/glassmorphism/)), còn Axess Lab khuyên tránh "backdrop-filter: blur(20px) and higher" và không nên chỉ dựa vào blur ([Axess Lab](https://axesslab.com/?p=5111)). Ở đây nền vốn đã mờ sẵn, nên blur lớn gần như không thêm gì về hình ảnh mà vẫn tốn GPU. Do đó tương phản sẽ do lớp tô màu đảm nhận, không do blur.

| Tầng | Dùng cho | Giá trị CSS đề xuất | Blur? |
|---|---|---|---|
| **1. Kính (chrome)** | Thanh nav/menu, toolbar dính trên bảng, ô nhập chat, popover/command palette, toast | nền cream **65%** (khoảng 60–70%), `backdrop-filter: blur(12px) saturate(150%)` (khoảng 8–16px), viền 1px trắng 45%, highlight inset trên 1px trắng 55%, bóng `0 12px 40px -12px` ink 25% | Có, **tối đa 2–3 mặt mỗi màn hình**, không lồng nhau |
| **2. Thẻ tô màu** | Thẻ "kính lớn" bo tròn như ảnh mẫu, khung bao trang, thẻ tóm tắt, chip | nền cream **82%** (khoảng 75–85%), cùng viền sáng, highlight và bóng như tầng 1, noise overlay khoảng 5% | **Không** |
| **3. Nội dung đặc** | Thân bảng, khung đọc giáo trình, bản ghi hỏi đáp/bong bóng chat, ô form, khối trích dẫn, so sánh slide ↔ sách | nền cream **96%**, sàn **≥ 94%**, viền ink khoảng 8%, không highlight | **Không** |

Mô hình này giữ được dáng vẻ của ảnh mẫu với chi phí thấp. Thẻ lớn bo góc vẫn có viền sáng mảnh, highlight trên và bóng mềm. Vì nền phía sau đã là các quả cầu mờ, một lớp tô 82% không blur nhìn gần như y hệt kính thật. Đây là suy luận, cần nhóm duyệt bằng mắt **[CHƯA KIỂM CHỨNG]**. Menu "nằm trong kính" là một thanh tầng 1 đặt trong thẻ tầng 2. Cách đặt này không phạm luật cấm lồng blur, vì thẻ tầng 2 không có `backdrop-filter`. Thẻ cha cũng không được có `filter`, `opacity < 1` hay `mask`. Theo hiểu biết về khái niệm "Backdrop Root" trong Filter Effects Level 2, những thuộc tính này có thể khiến kính con chỉ "nhìn thấy" tới thẻ cha thay vì thấy cả canvas **[CHƯA KIỂM CHỨNG]**. Các nút pill bên trong thanh kính chỉ dùng `bg-white/20` cùng highlight inset, không blur.

```css
/* app/globals.css — Tailwind v4. Thêm token vào DESIGN.md TRƯỚC khi dùng. */
@theme {
  --color-cream: #F5EECD; --color-ink: #231B16; --color-sage: #C5C598;
  --color-olive: #8D9059; --color-bark: #654D3E; --color-terracotta: #B5532F;
  --blur-glass: 12px;
  --alpha-glass: 65%; --alpha-tint: 82%; --alpha-solid: 96%;
}

@utility surface-glass {            /* tầng 1 */
  position: relative;
  background: color-mix(in oklab, var(--color-cream) var(--alpha-glass), transparent);
  -webkit-backdrop-filter: blur(var(--blur-glass)) saturate(150%);
  backdrop-filter: blur(var(--blur-glass)) saturate(150%);
  border: 1px solid rgb(255 255 255 / .45);
  box-shadow: inset 0 1px 0 rgb(255 255 255 / .55), inset 0 -1px 0 rgb(255 255 255 / .12),
              0 12px 40px -12px rgb(35 27 22 / .25);
}
@utility surface-tint {             /* tầng 2 */
  position: relative; isolation: isolate;
  background: color-mix(in oklab, var(--color-cream) var(--alpha-tint), transparent);
  border: 1px solid rgb(255 255 255 / .45);
  box-shadow: inset 0 1px 0 rgb(255 255 255 / .55), 0 12px 40px -12px rgb(35 27 22 / .25);
}
@utility surface-solid {            /* tầng 3 */
  background: color-mix(in oklab, var(--color-cream) var(--alpha-solid), transparent);
  border: 1px solid rgb(35 27 22 / .08);
}

/* Không có backdrop-filter → kính tăng độ đục (Josh Comeau khuyến nghị @supports fallback) */
@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  :root { --alpha-glass: 92%; }
}
/* Nút "mặt nền đặc" trong app + prefers-reduced-transparency (chỉ Chromium) */
:root[data-surface="solid"] { --alpha-glass: 100%; --alpha-tint: 100%; --alpha-solid: 100%; --blur-glass: 0px; }
@media (prefers-reduced-transparency: reduce) {
  :root:not([data-surface="glass"]) { --alpha-glass: 100%; --alpha-tint: 100%; --alpha-solid: 100%; --blur-glass: 0px; }
}
@media (prefers-contrast: more) {
  :root { --alpha-glass: 100%; --alpha-tint: 100%; --alpha-solid: 100%; }
}
```

Selector `:not([data-surface="glass"])` cho phép người dùng chủ động chọn lại kính dù hệ điều hành đang bật giảm trong suốt. Phép nhân `saturate()` bù lại phần màu bị blur làm nhạt; công thức gốc của devyatov là `blur(16px) saturate(180%)` trên nền trắng khoảng 8% ([DEV/devyatov](https://dev.to/devyatov/liquid-glass-on-the-web-6-ways-to-build-it-with-css-and-svg-3m07)). Ở đây phần tô được tăng mạnh hơn nhiều vì giao diện chủ yếu là chữ. Muốn viền sáng chạy chéo, đậm ở góc trên trái rồi nhạt dần, dùng `::before` có `padding: 1px` kết hợp `mask-composite: exclude`. Muốn khử dải màu (banding) thì thêm `::after` chứa noise SVG `feTurbulence`, đặt opacity 0,04–0,08 với blend `overlay` **[CHƯA KIỂM CHỨNG: chỉ là kinh nghiệm truyền miệng]**. Microsoft khuyên không đặt chữ màu nhấn hay link trực tiếp trên acrylic ([Microsoft Learn](https://learn.microsoft.com/en-us/windows/apps/design/style/acrylic)), nên link và chữ terracotta chỉ xuất hiện trên tầng 3. Chế độ tối không thể chỉ đảo màu: lớp ink 45% mà ghi chú gợi ý chỉ đạt **2,76:1** với chữ cream khi phía sau là vùng cream. Tầng 1 ở chế độ tối cần ink **≥ 75%** (đạt 6,8:1), và các quả cầu cũng phải tối đi.

## Một root layout, một route group, một canvas sống suốt phiên

Next.js cho phép dùng route group `(folder)` để "opting specific route segments into sharing a layout, while keeping others out" ([Next.js Route Groups](https://nextjs.org/docs/app/api-reference/file-conventions/route-groups)). Cái bẫy cần tránh là tách thành **hai root layout**: "If you navigate between routes that use different root layouts, it'll trigger a full page reload". Cấu trúc đúng là giữ **một** `app/layout.tsx` chứa `<html><body>`, đặt trang giới thiệu ở `app/(marketing)/page.tsx`, và đặt mọi trang còn lại dưới `app/(app)/`, nơi có một layout lồng riêng gắn nền. Layout lồng được giữ nguyên khi điều hướng trong cùng nhánh, nên canvas không bị mount lại giữa các trang ứng dụng. Khi người dùng quay về `/`, canvas unmount và R3F tự dispose. Hai group không được cùng sinh ra một URL. Trang Next.js đã fetch là bản "latest" cập nhật ngày 2025-06-16; hành vi cụ thể trên Next 16 chưa được đối chiếu **[CHƯA KIỂM CHỨNG]**.

```
app/layout.tsx                  // root duy nhất: <html data-surface data-motion> + script đọc localStorage trước paint
app/(marketing)/page.tsx        // "/" — không nền 3D (có thể có thẻ hero khúc xạ, chỉ Chromium)
app/(app)/layout.tsx            // server: <AmbientBackground/> <AppShell>{children}</AppShell>
app/(app)/mon-hoc/...           // mọi trang dữ liệu
components/ambient/AmbientBackground.tsx  // 'use client'; CSS tĩnh + dynamic(Scene, { ssr:false })
components/ambient/Scene.tsx              // R3F
```

`AmbientBackground` render ngay lớp nền CSS tĩnh: 4–5 `div` dùng `radial-gradient` lệch tâm theo màu cream → sage → olive, độ mờ nằm sẵn trong các điểm dừng gradient. Lớp này vừa là nội dung SSR, vừa là bản dự phòng vĩnh viễn. Sau đó canvas được nạp bằng `next/dynamic` với `ssr: false`, nên three.js không lọt vào bundle của trang giới thiệu. Ghi chú gốc gợi ý cross-fade giữa hai lớp, nhưng DESIGN.md quy định chuyển động dạng "steps", nên lúc chuyển có thể đổi tức thì. Wrapper là `<div aria-hidden className="fixed inset-0 -z-10 pointer-events-none">`. Wrapper này **không** được nằm trong phần tử nào có `backdrop-filter`, vì `backdrop-filter` tạo containing block làm hỏng `position: fixed` ([DEV/devyatov](https://dev.to/devyatov/liquid-glass-on-the-web-6-ways-to-build-it-with-css-and-svg-3m07)). Lý do tương tự áp dụng cho modal và toast: luôn portal chúng ra `<body>`.

```tsx
// components/ambient/Scene.tsx — 'use client'. Phác thảo, chưa chạy thử trong dự án.
import { Canvas, useFrame, useThree } from '@react-three/fiber';
import { PerformanceMonitor } from '@react-three/drei';
import { useEffect, useMemo, useRef } from 'react';
import * as THREE from 'three';

const vert = /* glsl */`varying vec2 vUv;
void main(){ vUv = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position,1.0); }`;
const frag = /* glsl */`uniform vec3 uA; uniform vec3 uB; uniform float uSoft; uniform float uOpacity;
varying vec2 vUv;
void main(){
  vec2 p = vUv*2.0-1.0; float d = length(p); if (d > 1.0) discard;
  float t = clamp(dot(p, normalize(vec2(-0.6,0.8)))*0.5+0.5, 0.0, 1.0);
  vec3 col = mix(uB, uA, smoothstep(0.0,1.0,t));           // vàng → xanh
  float z = sqrt(max(1.0-d*d, 0.0));                        // giả pháp tuyến cầu
  col += 0.12 * pow(1.0 - z, 2.5);                          // viền fresnel sáng nhẹ
  col += 0.10 * pow(max(dot(normalize(vec3(p,z)), normalize(vec3(-0.4,0.5,0.8))), 0.0), 12.0);
  gl_FragColor = vec4(col, (1.0 - smoothstep(1.0-uSoft, 1.0, d)) * uOpacity);
  #include <colorspace_fragment>
}`;

const SPHERES = [ // [x, y, z, scale, soft] — z xa hơn thì soft lớn hơn để giả DOF
  [-2.2, 1.2, -1, 2.6, 0.35], [2.4, -0.8, -2, 3.2, 0.5], [0.4, -2.0, 0, 1.6, 0.2], [3.0, 2.2, -3, 2.0, 0.6],
] as const;

function Spheres({ running }: { running: boolean }) {
  const group = useRef<THREE.Group>(null!); const time = useRef(0);
  const mats = useMemo(() => SPHERES.map(([, , , , soft]) => new THREE.ShaderMaterial({
    vertexShader: vert, fragmentShader: frag, transparent: true, depthWrite: false,
    uniforms: { uA: { value: new THREE.Color('#F5EECD') }, uB: { value: new THREE.Color('#8D9059') },
                uSoft: { value: soft }, uOpacity: { value: 0.9 } },
  })), []);
  useFrame((_, delta) => {
    if (running) time.current += Math.min(delta, 0.1);      // không "nhảy" sau khi tạm dừng
    group.current.children.forEach((m, i) => {
      m.position.y = SPHERES[i][1] + Math.sin(time.current * 0.15 + i) * 0.3;
      m.position.x = SPHERES[i][0] + Math.cos(time.current * 0.11 + i * 2) * 0.25;
    });
  });
  return <group ref={group}>{SPHERES.map(([x, y, z, s], i) =>
    <mesh key={i} position={[x, y, z]} scale={s} material={mats[i]}><planeGeometry /></mesh>)}</group>;
}

function Ticker({ running }: { running: boolean }) {        // giới hạn khoảng 30 fps
  const invalidate = useThree((s) => s.invalidate);
  useEffect(() => { invalidate(); if (!running) return;
    const id = setInterval(() => invalidate(), 33); return () => clearInterval(id); }, [running, invalidate]);
  return null;
}

export default function Scene({ running, onFallback }: { running: boolean; onFallback: () => void }) {
  return (
    <Canvas flat frameloop="demand" dpr={[0.75, 1]} camera={{ position: [0, 0, 6], fov: 50 }}
            gl={{ antialias: false, alpha: true, powerPreference: 'low-power' }}>
      <PerformanceMonitor bounds={() => [20, 28]} flipflops={3} onFallback={onFallback} />
      <Ticker running={running} />
      <Spheres running={running} />
    </Canvas>
  );
}
```

Hai màu đang dùng tạm là cream và olive. Nếu nhóm muốn một màu "vàng" tươi hơn cream thì phải thêm token vào DESIGN.md trước, vì luật hiện tại cấm màu nằm ngoài token. Dòng `#include <colorspace_fragment>` chuyển màu từ không gian tuyến tính sang sRGB, để `THREE.Color('#…')` hiển thị đúng mã hex. Đây là quy ước của three từ khoảng r152, chưa thử trên r185 **[CHƯA KIỂM CHỨNG]**.

## Ngân sách khung hình: 30 fps, dpr ≤ 1, và luôn có đường lùi về CSS

Mặc định của R3F không hợp với một nền trang trí: `frameloop="always"`, `dpr=[1,2]`, `antialias: true` và `powerPreference: "high-performance"` ([R3F Canvas API](https://r3f.docs.pmnd.rs/api/canvas)). Riêng `high-performance` có thể đánh thức GPU rời trên laptop hai GPU và làm hao pin. Đây là suy luận từ ngữ nghĩa của WebGL, chưa đo **[CHƯA KIỂM CHỨNG]**. Đoạn code trên đổi cả bốn: `dpr` 0,75–1 vì nội dung vốn đã mờ (lên dpr 2 trên màn Retina là gấp khoảng 4 lần lượng pixel), tắt antialias, dùng `low-power`, và `flat`. Codrops giới hạn dpr ở 1 trên desktop và đặt `frameloop` thành `'never'` khi `document.hidden`. Cách này cũng giúp PerformanceMonitor không báo động nhầm khi tab bị ẩn ([Codrops 2025](https://tympanus.net/codrops/2025/02/11/building-efficient-three-js-scenes-optimize-performance-while-maintaining-quality/)).

Ở chế độ `demand`, gọi `invalidate()` nhiều lần cũng chỉ render một khung ([R3F Scaling performance](https://r3f.docs.pmnd.rs/advanced/scaling-performance)). Vì vậy một `setInterval` 33 ms là đủ để giới hạn khoảng 30 fps. Với tốc độ trôi rất chậm, 30 fps và 60 fps trông gần như không khác nhau, nhưng số lần đánh thức GPU giảm một nửa, và quan trọng hơn là số lần mỗi tấm kính phải blur lại cũng giảm một nửa **[CHƯA KIỂM CHỨNG: cảm nhận "không khác" chưa được thử với người dùng]**. Biến `running` bằng false khi tab bị ẩn (`visibilitychange`), khi người dùng bấm dừng, hoặc khi bật `prefers-reduced-motion`. Lúc đó chỉ còn một khung hình tĩnh.

drei `PerformanceMonitor` có các mặc định `ms=250`, `iterations=10`, `threshold=0.75`, và chỉ gọi `onFallback` khi vượt giới hạn flipflop ([drei PerformanceMonitor](https://drei.docs.pmnd.rs/performances/performance-monitor)). Có một cái bẫy: bounds mặc định trong ví dụ là `[50, 60]` fps. Khi đã tự khóa ở 30 fps, monitor sẽ luôn tưởng máy yếu. Vì vậy bounds phải đặt quanh mức trần, ví dụ `[20, 28]`, và hành vi này cần đo lại **[CHƯA KIỂM CHỨNG]**. Khi `onFallback` được gọi, gỡ canvas và giữ lại nền CSS tĩnh. Có thể chặn sớm hơn bằng heuristic `navigator.hardwareConcurrency <= 4`, `deviceMemory <= 4` hoặc `saveData` **[CHƯA KIỂM CHỨNG: ngưỡng không có nguồn]**. Microsoft cũng làm đúng như vậy trên nền tảng của họ: acrylic tự chuyển thành màu đặc khi bật Battery Saver hoặc khi chạy trên phần cứng yếu ([Microsoft Learn](https://learn.microsoft.com/en-us/windows/apps/design/style/acrylic)).

Các con số GPU trong ghi chú, như "khoảng 0,3–1 ms cho quả cầu trên iGPU" hay "mục tiêu dưới 2–3 ms/khung", đều là **ước lượng chưa đo**. Bài blog ghi `backdrop-filter` tốn "15–45% CPU" không nêu phương pháp đo, nên không dùng. Lúc nghiệm thu sprint phải đo trên máy demo bằng r3f-perf/stats-gl và tab Performance của DevTools, so sánh ba cấu hình: chỉ canvas, canvas cộng 2 tấm kính, và canvas cộng thẻ lớn nếu thử bật blur. Chỉ cấu hình nào pass mới được ghi vào DESIGN.md.

## Tiếp cận: nút dừng, khung tĩnh, nút "mặt nền đặc" và test tương phản tự động

**WCAG 2.2.2 (mức A)** áp dụng cho nội dung chuyển động "starts automatically, lasts more than five seconds, and is presented in parallel with other content". Nội dung đó phải có cơ chế để pause, stop hoặc hide, trừ khi chuyển động là thiết yếu ([W3C Understanding 2.2.2](https://www.w3.org/WAI/WCAG22/Understanding/pause-stop-hide)). Trang hướng dẫn không có ngoại lệ riêng cho "nền trang trí". Nền này hiển nhiên không thiết yếu, nên cần một nút "Tạm dừng nền động" trên thanh nav. Nút phải dùng được bằng bàn phím, có `aria-pressed`, và lưu trạng thái vào localStorage. Khi bật `prefers-reduced-motion: reduce`, nền khởi động ở trạng thái đứng yên với một khung tĩnh. Nhóm cũng nên cân nhắc mặc định dừng nền ở các route đọc giáo trình và hỏi đáp. Bằng chứng gián tiếp: nghiên cứu của CMU cho thấy trang bỏ bớt hình minh họa thừa giúp trẻ ít rời mắt khỏi chữ và hiểu bài tốt hơn ([CMU](https://www.cmu.edu/news/stories/archives/2020/september/busy-pictures-hinder-reading.html)). Nghiên cứu này làm trên học sinh lớp 1–2, không phải sinh viên.

`prefers-reduced-transparency` **chỉ có trên Chromium**. Không phiên bản Safari hay Firefox nào hỗ trợ, và độ phủ toàn cầu khoảng 76% ([caniuse](https://caniuse.com/wf-prefers-reduced-transparency)). WebKit viện dẫn lý do quyền riêng tư ([web-features](https://web-platform-dx.github.io/web-features-explorer/features/prefers-reduced-transparency)). Người dùng Mac/iPhone đã bật "Reduce transparency" trong hệ điều hành vẫn sẽ thấy kính. Vì vậy cần thêm nút **"Mặt nền đặc"** ngay trong ứng dụng. Nút này gắn `data-surface="solid"` lên `<html>`, đưa cả ba tầng về độ đục 100% và blur 0, đúng như NN/g khuyên là cho phép người dùng chỉnh độ trong suốt ([NN/g](https://www.nngroup.com/articles/glassmorphism/)). Hai thuộc tính `data-surface` và `data-motion` nên được một inline script nhỏ trong root layout đặt trước lần paint đầu tiên, kèm `suppressHydrationWarning` trên `<html>`, để tránh nhấp nháy kính rồi mới đặc.

Tương phản phải đo trên màu nền xấu nhất, không thể dựa vào cảm giác. Blur chỉ lấy trung bình màu nền nên không bao giờ vượt ra ngoài các màu cực trị. Màu nền hiệu dụng là `α·tint + (1−α)·C`, với C là màu quả cầu tối nhất hoặc sáng nhất có thể nằm dưới tấm kính. Người viết đã tính theo công thức WCAG ([1.4.3](https://w3.org/WAI/WCAG22/Understanding/contrast-minimum.html)) và có vài phát hiện đáng chú ý. **Chữ ink gần như không bao giờ trượt**: trên cream 40% đè olive vẫn đạt 8,1:1. Điểm nghẽn thật nằm ở chữ phụ và chữ màu nhấn. Chữ **bark** trên tầng 1 đè olive cần α ≥ 0,60 (đạt 4,60:1); nếu bark xuất hiện trong nền thì cần α ≥ 0,80 (4,98:1). Chữ **terracotta trên cream đặc 100% chỉ đạt 4,24:1**, tức là trượt ngưỡng 4,5:1 cho chữ thân bài ở **mọi** tầng. DESIGN.md phải giới hạn terracotta cho chữ lớn hoặc đậm và phần tử UI (ngưỡng 3:1), hoặc làm đậm màu này lên. Text-shadow chỉ là phương án phụ, không được tính vào tỉ lệ.

```ts
// frontend/src/design/contrast.test.ts — Vitest. Viết TRƯỚC (đỏ) theo /tdd-cycle.
import { describe, it, expect } from 'vitest';
import { tokens } from './tokens';          // sinh từ DESIGN.md
const lin = (c: number) => (c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4);
const rgb = (h: string) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16) / 255);
const lum = (c: number[]) => { const [r, g, b] = c.map(lin); return 0.2126 * r + 0.7152 * g + 0.0722 * b; };
const ratio = (a: number[], b: number[]) => { const [x, y] = [lum(a), lum(b)].sort((p, q) => q - p); return (x + 0.05) / (y + 0.05); };
const over = (tint: string, a: number, bg: string) => rgb(tint).map((t, i) => a * t + (1 - a) * rgb(bg)[i]);

describe.each(tokens.surfaces)('bề mặt $name (α=$alpha)', ({ alpha, allowedText }) => {
  it.each(tokens.sphereExtremes)('đủ tương phản trên nền %s', (bg) => {
    for (const { color, min } of allowedText)
      expect(ratio(rgb(color), over(tokens.cream, alpha, bg))).toBeGreaterThanOrEqual(min);
  });
});
```

`sphereExtremes` gồm mọi màu quả cầu cộng với màu nền trang, ở cả chế độ sáng lẫn tối. `allowedText` khai báo màu chữ nào được phép xuất hiện trên tầng nào, cùng ngưỡng 4,5 hoặc 3. Như vậy độ đục không còn là con số tùy hứng mà trở thành hợp đồng có test bảo vệ. Playwright giả lập được `reducedMotion` và `colorScheme`, nên viết e2e cho "reduce → canvas đứng yên/nền tĩnh" và "nút dừng có `aria-pressed`". Còn việc giả lập `prefers-reduced-transparency` qua CDP thì chưa kiểm tra **[CHƯA KIỂM CHỨNG]**, nên test nhánh đó bằng nút `data-surface` là chắc ăn hơn. Ảnh chụp so sánh trong project `mock` phải khóa nền ở trạng thái tĩnh, nếu không sẽ chập chờn.

## Lỗi trình duyệt cần né trước khi chúng thành bug sprint

| Vấn đề | Hậu quả | Cách né | Nguồn |
|---|---|---|---|
| `backdrop-filter` lồng nhau | WebKit 290817 (con bị bỏ qua blur, còn mở), WebKit 280531, Firefox 1797051 (cha có `filter: blur` → con biến mất) | Không bao giờ để kính trong kính; cha của kính không có `filter` | [WebKit list](https://lists.webkit.org/pipermail/webkit-unassigned/2025-April/1218330.html), [WebKit 280531](https://bugs.webkit.org/show_bug.cgi?id=280531), [Bugzilla 1797051](https://bugzilla.mozilla.org/show_bug.cgi?id=1797051) |
| `backdrop-filter` tạo containing block | Con `position: fixed` bị neo sai | Portal modal/toast ra `<body>`; nền cố định không nằm trong kính | [DEV/devyatov](https://dev.to/devyatov/liquid-glass-on-the-web-6-ways-to-build-it-with-css-and-svg-3m07) |
| Firefox: kính trên phần tử `sticky` khi tổ tiên có cả `overflow` và `border-radius` | Mất blur (toolbar dính trên bảng) | Không bo góc + overflow ở tổ tiên của toolbar dính; theo Josh thì đã sửa trên Nightly 9/2026 | [Josh Comeau](https://joshwcomeau.com/css/backdrop-filter) |
| Firefox nhấp nháy khi cuộn | Kính chớp | `overscroll-behavior: none` (một người đọc báo là hiệu quả) | [Josh Comeau](https://joshwcomeau.com/css/backdrop-filter) |
| Firefox không có tăng tốc GPU | Cuộn "very slow" | Lùi về tầng đặc; Chromium 140 không bị | [Red Hat Bugzilla](https://bugzilla.redhat.com/show_bug.cgi?id=2395768) |
| Safari | Vẫn cần `-webkit-backdrop-filter`; phiên bản Safari bỏ được tiền tố **[CHƯA KIỂM CHỨNG]** | Luôn khai báo cả hai | [DEV/devyatov](https://dev.to/devyatov/liquid-glass-on-the-web-6-ways-to-build-it-with-css-and-svg-3m07) |
| Kính chỉ lấy mẫu pixel ngay sau nó | Quả cầu sát mép không "tỏa" vào kính | Con tuyệt đối `height: 200%` + `mask-image` (chỉ áp cho hero) | [Josh Comeau](https://joshwcomeau.com/css/backdrop-filter) |
| `backdrop-filter: url(#svg)` | Chỉ chạy trên Chromium, `@supports` báo sai | Chỉ dùng ở landing, dò engine bằng tay | [DEV/devyatov](https://dev.to/devyatov/liquid-glass-on-the-web-6-ways-to-build-it-with-css-and-svg-3m07) |
| Firefox tốn khoảng 2× GPU so với Chrome cho animation có kính | Chênh lệch giữa engine | Đo trên Firefox khi nghiệm thu (mới đọc tiêu đề bug) | [Bugzilla 1769944](https://bugzilla.mozilla.org/show_bug.cgi?id=1769944) |

Theo Josh Comeau, `backdrop-filter` đạt trên 97% hỗ trợ trên caniuse vào tháng 10/2026. Ông vẫn khuyên dùng `@supports` để trình duyệt cũ nhận phiên bản đục hơn ([Josh Comeau](https://joshwcomeau.com/css/backdrop-filter)). Con số này trích lại từ bài của ông, chưa đối chiếu trực tiếp với caniuse.

## Sửa luật trước, rồi mới viết spec và test

CLAUDE.md hiện có hai câu mâu thuẫn trực tiếp với yêu cầu: "**Trang dữ liệu không dùng canvas 3D**" và "Cảnh 3D (sau 3 sprint)… **chưa dùng trong 3 sprint này**". DESIGN.md thì cấm thêm màu, bóng hay easing ngoài token, và quy định chuyển động dạng "steps". Hướng đi đề xuất cần hai thay đổi. Thứ nhất, thêm token cho ba tầng bề mặt, blur, viền, bóng, màu quả cầu, cùng một ngoại lệ có ghi rõ: chuyển động trôi trong shader là dạng sin liên tục, không phải CSS easing. Thứ hai, sửa luật CLAUDE.md thành một câu có điều kiện, ví dụ: "Trang dữ liệu chỉ được có **một** canvas nền trang trí: `aria-hidden`, `pointer-events: none`, dừng được (WCAG 2.2.2), đứng yên khi bật reduced-motion, có fallback CSS; mọi vùng dữ liệu dùng bề mặt tầng 3." Lý do: nền không chứa thông tin, không nhận tương tác, và có thể tắt hẳn. Đây là sửa luật dự án nên nhóm phải tự quyết và duyệt. Claude Code không được tự ý sửa CLAUDE.md.

Theo quy trình SDD + TDD, thứ tự làm như sau. Mở nhánh `feat/US-xx-nen-kinh` và chạy `/sdd-spec US-xx` để viết spec gồm các scenario. Spec chỉ được đổi sang `status: approved` **sau khi** CLAUDE.md và DESIGN.md đã được sửa. Các scenario cần có: landing không có canvas, trang ứng dụng có đúng một canvas `aria-hidden`, nút dừng chạy được, reduced-motion cho khung tĩnh, nút "mặt nền đặc" đưa mọi tầng về 100%, ≤ 3 phần tử có `backdrop-filter` mỗi route, không có kính lồng kính, và tương phản trên nền xấu nhất. Tiếp theo viết test đỏ: unit test tương phản ở trên, Vitest cho store tùy chọn, và Playwright e2e qua `/e2e-from-spec`. Có thể thêm một test DOM đếm số phần tử có `backdrop-filter` và kiểm tra không phần tử nào là tổ tiên của phần tử khác. Sau đó mới code cho xanh, rồi chạy `/design-guard`. Nếu chọn giao các trang UI cho Gemini qua handoff, brief phải nêu rõ luật tầng bề mặt. Phương án mạnh nhất để phản biện cũng nên ghi vào spec: nền **chỉ dùng CSS blob** (0 KB JS, chỉ animate `transform`) đã tuân thủ luật hiện hành mà không phải sửa gì, và trông gần như giống bản 3D. R3F chỉ đáng giá nếu nhóm thật sự muốn độ bóng và độ sâu của quả cầu. Ngay cả khi chọn R3F, CSS blob vẫn là đường lùi bắt buộc.

## Conclusion

Bài toán này trông như chuyện đồ họa, nhưng thực chất là chuyện **ngân sách**: ngân sách GPU cho việc blur lại mỗi khung hình, và ngân sách chú ý của người đang đọc giáo trình. Cả hai được quản lý bằng cùng một quy tắc: kính ít, nhỏ, không lồng nhau; nền chậm, nhẹ và tắt được. Phát hiện bất ngờ nhất từ phép tính tương phản là chữ ink chính không bao giờ là vấn đề, ngay cả trên kính khá trong. Thứ thực sự trượt là chữ phụ bark và đặc biệt là màu nhấn terracotta, vốn chưa đạt 4,5:1 ngay cả trên cream đặc. Vì vậy việc chỉnh DESIGN.md có giá trị độc lập với chuyện kính hay không kính.

Kinh nghiệm của Apple, từ các bản beta lắc lư qua lại tới chế độ Tinted rồi thanh trượt, cho thấy cách ổn định là biến độ trong suốt thành **token có test bảo vệ, cộng một nút để người dùng tự chọn**, thay vì đi tìm một con số "đúng". Khi các token và bài test đó đã nằm trong spec, Claude Code có thể dựng giao diện kính lỏng một cách máy móc mà không lỡ tay làm hỏng trang bảng hay trang đọc. Mọi con số đánh dấu chưa kiểm chứng phải được chốt bằng phép đo trên máy demo lúc nghiệm thu sprint.
