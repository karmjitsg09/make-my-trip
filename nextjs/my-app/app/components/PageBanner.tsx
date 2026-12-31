import Image from "next/image";

type Props = {
  // A file in public/images/backgrounds
  photo: "flights" | "home" | "hotels" | "status" | "trips" | "account";
  title: string;
  // The same width as the page below, so the text lines up
  width?: string;
  // Leaves room for a search box that lies half over the photo
  deep?: boolean;
  children?: React.ReactNode;
};

// The photo is only decoration, so it has no description. The dark layer keeps the text easy to read.
export function Backdrop({ photo, shade }: { photo: Props["photo"]; shade: string }) {
  return (
    <>
      <Image src={`/images/backgrounds/${photo}.webp`} alt="" fill preload unoptimized sizes="100vw" className="-z-20 object-cover object-[50%_40%]" />
      <div aria-hidden className={`absolute inset-0 -z-10 ${shade}`} />
    </>
  );
}

// The photo and heading at the top of a page
export default function PageBanner({ photo, title, width = "max-w-6xl", deep = false, children }: Props) {
  return (
    <section className="relative isolate overflow-hidden border-b-2 border-marigold bg-night text-white">
      <Backdrop photo={photo} shade="bg-linear-to-r from-night/85 via-night/70 to-night/60 sm:from-night/90 sm:via-night/65 sm:to-night/10" />
      <div className={`mx-auto w-full px-4 pt-12 sm:px-6 sm:pt-20 ${width} ${deep ? "pb-20 sm:pb-24" : "pb-10 sm:pb-14"}`}>
        <h1 className="text-4xl sm:text-6xl">{title}</h1>
        {children && <p className="mt-3 max-w-xl text-white/90 sm:text-lg">{children}</p>}
      </div>
    </section>
  );
}
