"use client";

import { useCallback, useState } from "react";
import Room360 from "./Room360";
import Room3D, { roomKind } from "./Room3D";

// A real 360° photo first, with the 3D model as a second choice and as the spare if the photo can't be shown.
export default function RoomView({ name, large = false }: { name: string; large?: boolean }) {
  const [model, setModel] = useState(false);
  const [failed, setFailed] = useState(false);
  const fail = useCallback(() => setFailed(true), []);
  const showModel = model || failed;

  return (
    <div>
      {showModel ? <Room3D name={name} large={large} /> : <Room360 kind={roomKind(name)} large={large} onFail={fail} />}
      <div className="grid gap-2 border-t border-line p-3 text-center text-sm text-muted">
        <p>
          {showModel
            ? "A simple 3D model of this kind of room."
            : "Drag to look around. This is a photo of a similar room, so yours can look different."}
        </p>
        {failed ? <p>The room photo can’t be shown on this device.</p> : (
          <button type="button" className="link cursor-pointer py-1" onClick={() => setModel(!model)}>
            {model ? "See the real room photo" : "See the 3D model"}
          </button>
        )}
      </div>
    </div>
  );
}
