import type { NextConfig } from "next";

// /api/* và /health chuyển tiếp tới backend. Rewrites được chốt lúc build: đặt BACKEND_URL khi build image.
const backend = process.env.BACKEND_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  output: "standalone",
  async rewrites() {
    return [
      { source: "/api/:path*", destination: `${backend}/api/:path*` },
      { source: "/health", destination: `${backend}/health` },
    ];
  },
  experimental: {
    // R-01-1: giáo trình tới 100 MB đi qua proxy của Next.js
    proxyClientMaxBodySize: "101mb",
  },
};

export default nextConfig;
