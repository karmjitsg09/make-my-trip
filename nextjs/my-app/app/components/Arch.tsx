import { useId } from "react";

// A palace window: the picture is cut to the shape of the arch, with two thin brass lines around it.
const SHAPE = "M22 500V236A46 46 0 0 1 42 164A46 46 0 0 1 90 104A44 44 0 0 1 150 68C178 62 194 44 200 18C206 44 222 62 250 68A44 44 0 0 1 310 104A46 46 0 0 1 358 164A46 46 0 0 1 378 236V500Z";

export default function Arch({ src, label, className = "" }: { src: string; label: string; className?: string }) {
  const id = useId();
  return (
    <svg viewBox="-12 -8 424 522" role="img" aria-label={label} className={className}>
      <clipPath id={id}><path d={SHAPE} /></clipPath>
      <image href={src} width="400" height="512" preserveAspectRatio="xMidYMid slice" clipPath={`url(#${id})`} />
      <g fill="none" className="stroke-marigold">
        <path d={SHAPE} strokeWidth="3" />
        <path d={SHAPE} strokeWidth="1" transform="translate(200 262) scale(1.075 1.045) translate(-200 -262)" />
      </g>
    </svg>
  );
}
