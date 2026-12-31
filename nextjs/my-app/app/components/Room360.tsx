"use client";

import { useEffect, useRef, useState } from "react";
import type { RoomKind } from "./Room3D";

// Shows a 360° photo as if you are standing in the room. turn, tilt and zoom are in degrees.
type View = { turn: number; tilt: number; zoom: number };

// Where you look first, so the bed is in view.
const START: Record<RoomKind, number> = { standard: 128, deluxe: 95, suite: -120 };
const PHOTO_WIDTH = 4096;
const limit = (value: number, min: number, max: number) => Math.min(max, Math.max(min, value));

const VERTEX = `
attribute vec2 corner;
varying vec2 at;
void main() { at = corner; gl_Position = vec4(corner, 0.0, 1.0); }`;

// For every dot on the screen: which way are you looking, and which part of the photo is there?
const FRAGMENT = `
precision highp float;
varying vec2 at;
uniform sampler2D photo;
uniform vec4 look; // turn, tilt, and how much you see sideways and up
void main() {
  vec3 ray = normalize(vec3(at * look.zw, 1.0));
  float c = cos(look.y);
  float s = sin(look.y);
  ray = vec3(ray.x, ray.y * c + ray.z * s, ray.z * c - ray.y * s);
  float side = atan(ray.x, ray.z) + look.x;
  gl_FragColor = texture2D(photo, vec2(side / 6.2831853 + 0.5, 0.5 - asin(clamp(ray.y, -1.0, 1.0)) / 3.1415927));
}`;

function prepare(gl: WebGLRenderingContext, photo: HTMLImageElement) {
  const program = gl.createProgram();
  for (const [type, code] of [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, FRAGMENT]] as const) {
    const shader = gl.createShader(type)!;
    gl.shaderSource(shader, code);
    gl.compileShader(shader);
    gl.attachShader(program, shader);
  }
  gl.linkProgram(program);
  if (!gl.getProgramParameter(program, gl.LINK_STATUS)) return null;
  gl.useProgram(program);

  // Two triangles that cover the whole canvas
  gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, 1, 1]), gl.STATIC_DRAW);
  const corner = gl.getAttribLocation(program, "corner");
  gl.enableVertexAttribArray(corner);
  gl.vertexAttribPointer(corner, 2, gl.FLOAT, false, 0, 0);

  gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
  gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, photo);

  const look = gl.getUniformLocation(program, "look");
  return (view: View) => {
    const { width, height } = gl.canvas;
    const up = Math.tan((view.zoom * Math.PI) / 360);
    gl.viewport(0, 0, width, height);
    gl.uniform4f(look, (view.turn * Math.PI) / 180, (view.tilt * Math.PI) / 180, (up * width) / height, up);
    gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
  };
}

type Props = { kind: RoomKind; large?: boolean; onFail: () => void };

export default function Room360({ kind, large = false, onFail }: Props) {
  const box = useRef<HTMLDivElement>(null);
  const canvas = useRef<HTMLCanvasElement>(null);
  const draw = useRef<((view: View) => void) | null>(null);
  const drag = useRef<{ x: number; y: number; view: View } | null>(null);
  const [view, setView] = useState<View>({ turn: START[kind], tilt: -10, zoom: 78 });
  const latest = useRef(view);
  const [ready, setReady] = useState(false);

  useEffect(() => {
    latest.current = view;
    draw.current?.(view);
  }, [view]);

  useEffect(() => {
    const element = canvas.current!;
    const photo = new Image();
    let stopped = false;
    const fail = () => { if (!stopped) onFail(); };
    const resize = new ResizeObserver(() => {
      const sharp = Math.min(window.devicePixelRatio, 2);
      element.width = Math.max(1, Math.round(element.clientWidth * sharp));
      element.height = Math.max(1, Math.round(element.clientHeight * sharp));
      draw.current?.(latest.current);
    });
    photo.onerror = fail;
    photo.onload = () => {
      if (stopped) return;
      const gl = element.getContext("webgl");
      draw.current = gl && gl.getParameter(gl.MAX_TEXTURE_SIZE) >= PHOTO_WIDTH ? prepare(gl, photo) : null;
      if (!draw.current) return fail();
      resize.observe(element);
      setReady(true);
    };
    photo.src = `/images/rooms/room-${kind}-360.jpg`;
    element.addEventListener("webglcontextlost", fail);
    return () => {
      stopped = true;
      draw.current = null;
      resize.disconnect();
      element.removeEventListener("webglcontextlost", fail);
    };
  }, [kind, onFail]);

  const change = (by: Partial<View>) =>
    setView((v) => ({ turn: v.turn + (by.turn ?? 0), tilt: v.tilt, zoom: limit(v.zoom + (by.zoom ?? 0), 35, 85) }));

  function fullScreen() {
    const work = document.fullscreenElement ? document.exitFullscreen() : box.current?.requestFullscreen();
    work?.catch(() => {}); // the browser may refuse, and the normal size still works
  }

  return (
    <div ref={box} className="flex flex-col bg-mist">
      <div className={`relative overflow-hidden bg-line in-[:fullscreen]:h-auto in-[:fullscreen]:flex-1 ${large ? "h-72 sm:h-[26rem]" : "h-64"}`}>
        <canvas
          ref={canvas}
          role="img"
          aria-label={`360° photo of a ${kind} room`}
          className="absolute inset-0 size-full cursor-grab touch-pan-y select-none active:cursor-grabbing"
          onPointerDown={(e) => {
            e.currentTarget.setPointerCapture(e.pointerId);
            drag.current = { x: e.clientX, y: e.clientY, view };
          }}
          onPointerMove={(e) => {
            if (!drag.current) return;
            const from = drag.current;
            const speed = from.view.zoom / e.currentTarget.clientHeight; // the room follows your finger
            setView({
              ...from.view,
              turn: from.view.turn - (e.clientX - from.x) * speed,
              tilt: limit(from.view.tilt + (e.clientY - from.y) * speed, -55, 55),
            });
          }}
          onPointerUp={() => (drag.current = null)}
          onPointerCancel={() => (drag.current = null)}
        />
        {!ready && <p role="status" className="absolute inset-0 grid place-items-center text-muted">Loading the room…</p>}
      </div>
      <div className="flex flex-wrap items-center justify-center gap-2 p-2">
        <button type="button" className="btn btn-plain px-4" onClick={() => change({ turn: -30 })} aria-label="Look left">←</button>
        <button type="button" className="btn btn-plain px-4" onClick={() => change({ turn: 30 })} aria-label="Look right">→</button>
        <button type="button" className="btn btn-plain px-4" onClick={() => change({ zoom: -10 })} aria-label="Zoom in">+</button>
        <button type="button" className="btn btn-plain px-4" onClick={() => change({ zoom: 10 })} aria-label="Zoom out">−</button>
        {document.fullscreenEnabled && (
          <button type="button" className="btn btn-plain px-4" onClick={fullScreen} aria-label="Full screen on or off">⛶</button>
        )}
      </div>
    </div>
  );
}
