"use client";

import { useRef, useState } from "react";

// A small room made of plain boxes with CSS 3D. It shows the kind of room, not a real photo.
const W = 360;
const H = 220;
const D = 320;

type Box = { x: number; z: number; w: number; h: number; d: number; color: string; up?: number };
type Room = { wall: string; floor: string; boxes: Box[] };

const bed = (x: number, w: number, cover: string): Box[] => [
  { x, z: -45, w, h: 34, d: 190, color: "#7a5236" },
  { x, z: -45, w: w - 6, h: 16, d: 184, color: "#ffffff", up: 34 },
  { x, z: 0, w: w - 2, h: 5, d: 98, color: cover, up: 50 },
  { x, z: -148, w: w + 14, h: 92, d: 12, color: "#5f3f29" },
  { x: x - w / 4, z: -120, w: w / 2.8, h: 12, d: 32, color: "#eef3f2", up: 50 },
  { x: x + w / 4, z: -120, w: w / 2.8, h: 12, d: 32, color: "#eef3f2", up: 50 },
];
const lamp = (x: number): Box[] => [
  { x, z: -135, w: 34, h: 42, d: 34, color: "#8a6242" },
  { x, z: -135, w: 5, h: 24, d: 5, color: "#4d4d4d", up: 42 },
  { x, z: -135, w: 24, h: 20, d: 24, color: "#ffd166", up: 66 },
];

export type RoomKind = "standard" | "deluxe" | "suite";

export function roomKind(name: string): RoomKind {
  const lower = name.toLowerCase();
  return lower.includes("suite") ? "suite" : lower.includes("deluxe") ? "deluxe" : "standard";
}

const ROOMS: Record<RoomKind, Room> = {
  standard: { wall: "#dfe9ea", floor: "#c9a47c", boxes: [...bed(-60, 110, "#4d8fb0"), ...lamp(30), { x: 130, z: -80, w: 60, h: 62, d: 110, color: "#a5784f" }, { x: 88, z: -80, w: 34, h: 36, d: 34, color: "#35585c" }] },
  deluxe: { wall: "#e2ebe4", floor: "#b98d62", boxes: [...bed(-30, 170, "#3f8f7a"), ...lamp(-145), ...lamp(85), { x: 140, z: 40, w: 50, h: 34, d: 70, color: "#c96f4a" }, { x: 160, z: 40, w: 12, h: 66, d: 70, color: "#b35f3c" }] },
  suite: { wall: "#efe6da", floor: "#8f6a4a", boxes: [...bed(-65, 180, "#8a4f7d"), ...lamp(55), { x: 130, z: -20, w: 56, h: 34, d: 150, color: "#2f6f76" }, { x: 156, z: -20, w: 14, h: 68, d: 150, color: "#275d63" }, { x: 75, z: 5, w: 44, h: 24, d: 70, color: "#d9b382" }, { x: -165, z: 90, w: 20, h: 30, d: 100, color: "#5f3f29" }, { x: -170, z: 90, w: 5, h: 58, d: 90, color: "#20282a", up: 34 }] },
};

// "large" is for the booking page, where the room has the full width.
export default function Room3D({ name, large = false }: { name: string; large?: boolean }) {
  const [turn, setTurn] = useState(-28);
  const [tilt, setTilt] = useState(22);
  const drag = useRef<{ x: number; y: number; turn: number; tilt: number } | null>(null);
  const kind = roomKind(name);
  const room = ROOMS[kind];

  return (
    <div className="bg-mist">
      <div
        role="img"
        aria-label={`3D model of a ${kind} room`}
        className={`${large ? "h-64 sm:h-96" : "h-64"} cursor-grab touch-pan-y select-none overflow-hidden active:cursor-grabbing`}
        style={{ perspective: "1000px" }}
        onPointerDown={(e) => {
          e.currentTarget.setPointerCapture(e.pointerId);
          drag.current = { x: e.clientX, y: e.clientY, turn, tilt };
        }}
        onPointerMove={(e) => {
          if (!drag.current) return;
          setTurn(drag.current.turn + (e.clientX - drag.current.x) / 2);
          setTilt(Math.min(60, Math.max(5, drag.current.tilt - (e.clientY - drag.current.y) / 3)));
        }}
        onPointerUp={() => (drag.current = null)}
        onPointerCancel={() => (drag.current = null)}
      >
        <div className={`relative left-1/2 top-[46%] size-0 scale-[0.58] ${large ? "sm:scale-[0.9]" : ""}`} style={{ transformStyle: "preserve-3d", transform: `rotateX(${-tilt}deg) rotateY(${turn}deg)` }}>
          {/* The walls look inwards. The browser hides the ones between you and the room. */}
          <Face w={W} h={H} color={room.wall} move={`translateZ(${-D / 2}px)`}>
            <span className="absolute right-6 top-6 h-24 w-28 border-8 border-white bg-[#bfe3f5]" />
          </Face>
          <Face w={W} h={H} color={room.wall} move={`rotateY(180deg) translateZ(${-D / 2}px)`}>
            <span className="absolute bottom-0 left-10 h-44 w-20 border-4 border-[#5f3f29] bg-[#8a6242]" />
          </Face>
          <Face w={D} h={H} color={room.wall} dark={6} move={`rotateY(90deg) translateZ(${-W / 2}px)`}>
            <span className="absolute left-1/3 top-10 h-16 w-24 border-4 border-[#8a6242] bg-[#f5a524]" />
          </Face>
          <Face w={D} h={H} color={room.wall} dark={6} move={`rotateY(-90deg) translateZ(${-W / 2}px)`} />
          <Face w={W} h={D} color={room.floor} move={`rotateX(90deg) translateZ(${-H / 2}px)`}>
            <span className="absolute bottom-10 left-1/4 h-28 w-1/2 rounded bg-[#ffffff66]" />
          </Face>
          {room.boxes.map((box, i) => <Cuboid key={i} box={box} />)}
        </div>
      </div>
      <div className="flex items-center justify-center gap-2 p-2">
        <button type="button" className="btn btn-plain" onClick={() => setTurn(turn - 30)} aria-label="Turn the room left">↺</button>
        <span className="text-sm text-muted">Drag to look around</span>
        <button type="button" className="btn btn-plain" onClick={() => setTurn(turn + 30)} aria-label="Turn the room right">↻</button>
      </div>
    </div>
  );
}

function Cuboid({ box }: { box: Box }) {
  const { x, z, w, h, d, color, up = 0 } = box;
  const place = `translate3d(${x}px, ${H / 2 - up - h / 2}px, ${z}px)`;
  return (
    <>
      <Face w={w} h={h} color={color} dark={8} move={`${place} translateZ(${d / 2}px)`} />
      <Face w={w} h={h} color={color} dark={8} move={`${place} rotateY(180deg) translateZ(${d / 2}px)`} />
      <Face w={d} h={h} color={color} dark={18} move={`${place} rotateY(90deg) translateZ(${w / 2}px)`} />
      <Face w={d} h={h} color={color} dark={18} move={`${place} rotateY(-90deg) translateZ(${w / 2}px)`} />
      <Face w={w} h={d} color={color} move={`${place} rotateX(90deg) translateZ(${h / 2}px)`} />
    </>
  );
}

function Face({ w, h, color, dark = 0, move, children }: { w: number; h: number; color: string; dark?: number; move: string; children?: React.ReactNode }) {
  return (
    <div
      className="absolute backface-hidden"
      style={{ width: w, height: h, left: -w / 2, top: -h / 2, background: `color-mix(in srgb, ${color}, black ${dark}%)`, transform: move }}
    >
      {children}
    </div>
  );
}
