import type { NextConfig } from "next";

// Without this address the live site would look for the backend on the visitor's own computer.
const online = process.env.VERCEL || process.env.NETLIFY;
if (online && !process.env.NEXT_PUBLIC_API_URL?.startsWith("https://")) {
  throw new Error("Set NEXT_PUBLIC_API_URL to the https:// address of the backend, then deploy again.");
}

const nextConfig: NextConfig = {
  poweredByHeader: false,
  async headers() {
    return [
      {
        source: "/:path*",
        headers: [
          { key: "X-Content-Type-Options", value: "nosniff" }, // files are used only as what they say they are
          { key: "X-Frame-Options", value: "SAMEORIGIN" }, // other websites cannot show this site inside theirs
          { key: "Referrer-Policy", value: "strict-origin-when-cross-origin" }, // other sites do not see which page was open
        ],
      },
    ];
  },
};

export default nextConfig;
