"use client";

import Image from "next/image";
import { useState } from "react";

const FOLDER = "/images/hotels/";
// The demo hotels are saved with a drawing. We show a real photo of a similar hotel instead.
const DRAWINGS: Record<string, string> = {
  "beach.svg": "marina-breeze-hotel",
  "city.svg": "the-harbour-lantern",
  "hills.svg": "pine-ridge-retreat",
};
const PHOTOS = [
  "sagar-lehar-resort", "coconut-lane-stay", "the-harbour-lantern", "metro-nest-mumbai", "chandni-court-hotel", "rajpath-budget-inn",
  "garden-byte-hotel", "pearl-minar-suites", "marina-breeze-hotel", "howrah-heritage-house", "pine-ridge-retreat",
];
const SPARE = `${FOLDER}the-harbour-lantern.jpg`;

export const isDrawing = (src?: string) => Boolean(src?.startsWith(FOLDER) && DRAWINGS[src.slice(FOLDER.length)]);

function photoFor(src: string, name = "") {
  const own = name.toLowerCase().replaceAll(" ", "-");
  return `${FOLDER}${PHOTOS.includes(own) ? own : DRAWINGS[src.slice(FOLDER.length)]}.jpg`;
}

type Props = { src?: string; name?: string; alt: string; className?: string };

// Admins can type any picture address, so a broken one falls back to a photo that always works.
export default function HotelPicture({ src, name, alt, className = "" }: Props) {
  const [failed, setFailed] = useState(false);
  const usable = src && !failed && /^(\/(?!\/)|https:\/\/)/.test(src);
  return (
    <Image
      src={!usable ? SPARE : isDrawing(src) ? photoFor(src, name) : src}
      alt={alt}
      width={1200}
      height={750}
      unoptimized
      onError={() => setFailed(true)}
      className={`object-cover ${className}`}
    />
  );
}
