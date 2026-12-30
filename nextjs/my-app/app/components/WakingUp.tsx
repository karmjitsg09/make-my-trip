"use client";

import { useServerIsSlow } from "../lib/waiting";

export default function WakingUp() {
  const slow = useServerIsSlow();
  return (
    <div role="status">
      {slow && (
        <p className="bg-marigold-soft px-4 py-3 text-center">
          The server is waking up. This can take about a minute, please keep this page open.
        </p>
      )}
    </div>
  );
}
