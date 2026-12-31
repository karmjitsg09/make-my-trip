import { Backdrop } from "./PageBanner";

// Log in and sign up: a photo behind the whole page, down to the footer also on a tall screen.
export default function PhotoPage({ children }: { children: React.ReactNode }) {
  return (
    <section className="relative isolate -mb-16 min-h-[max(40rem,calc(100dvh-15rem))] bg-night text-white sm:py-8">
      <Backdrop photo="account" shade="bg-night/60" />
      {children}
    </section>
  );
}
