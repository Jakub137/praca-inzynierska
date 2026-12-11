import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // Minimal self-contained server for the Docker image (frontend/Dockerfile).
  output: "standalone",
  async headers() {
    return [
      {
        // The reset link carries a one-time token in its query string, so the page must
        // never send its address in a Referer header. "@/" does not work in this file.
        source: "/reset-password",
        headers: [{ key: "Referrer-Policy", value: "no-referrer" }],
      },
    ];
  },
};

export default nextConfig;
