import Image from "next/image";
import { useId } from "react";

// A palace window: the photo is cut to the shape of the arch, with two thin brass lines around it.
const SHAPE = "M22 500V236A46 46 0 0 1 42 164A46 46 0 0 1 90 104A44 44 0 0 1 150 68C178 62 194 44 200 18C206 44 222 62 250 68A44 44 0 0 1 310 104A46 46 0 0 1 358 164A46 46 0 0 1 378 236V500Z";

export default function Arch({ src }: { src: string }) {
  const id = useId();
  return (
    <span aria-hidden className="relative block aspect-[424/522] overflow-hidden">
      {/* The photo fills the 400 by 512 part of the drawing below. */}
      <span className="absolute bottom-[0.4%] left-[2.8%] right-[2.8%] top-[1.5%]" style={{ clipPath: `url(#${id})` }}>
        <Image src={src} alt="" fill unoptimized sizes="(min-width: 1024px) 17rem, 50vw" className="object-cover motion-safe:transition-transform motion-safe:duration-700 motion-safe:group-hover:scale-105" />
      </span>
      <svg viewBox="-12 -8 424 522" className="absolute inset-0 size-full">
        <clipPath id={id} clipPathUnits="objectBoundingBox"><path d={SHAPE} transform="scale(0.0025 0.001953125)" /></clipPath>
        <g fill="none" className="stroke-marigold">
          <path d={SHAPE} strokeWidth="3" />
          <path d={SHAPE} strokeWidth="1" transform="translate(200 262) scale(1.075 1.045) translate(-200 -262)" />
        </g>
      </svg>
    </span>
  );
}
