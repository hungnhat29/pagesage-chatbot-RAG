import nextVitals from "eslint-config-next/core-web-vitals";
import nextTs from "eslint-config-next/typescript";

const config = [
  ...nextVitals,
  ...nextTs,
  { rules: { "@typescript-eslint/no-unused-vars": ["warn", { argsIgnorePattern: "^_" }] } },
  // US-23: mã bàn giao design/handoff/landing-3d giữ nguyên (CLAUDE.md, lệnh bàn giao bước 6). Cảnh three.js
  // đổi đối tượng trong useFrame/registry theo thiết kế; React Compiler không bật (next.config) nên các luật này chỉ là lint.
  {
    files: ["components/landing3d/**"],
    rules: {
      "react-hooks/use-memo": "off",
      "react-hooks/immutability": "off",
      "react-hooks/globals": "off",
      "react-hooks/set-state-in-effect": "off",
    },
  },
  { ignores: [".next/**", "node_modules/**", "playwright-report/**", "test-results/**", "next-env.d.ts"] },
];

export default config;
