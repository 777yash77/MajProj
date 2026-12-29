import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  reactStrictMode: true,
  // The shared stylesheet is under 8 KB compressed. Avoid a blocking CSS round trip.
  experimental: { inlineCss: true },
  distDir: process.env.PLAYGRID_BUILD_DIR || ".next",
};

export default nextConfig;
