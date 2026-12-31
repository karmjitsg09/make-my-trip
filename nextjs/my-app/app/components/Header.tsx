"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState } from "react";
import { turnOffPush } from "../lib/push";
import { priceDrop, useSaved } from "../lib/saved";
import { clearSession, useSession } from "../lib/session";
import { SITE_NAME } from "../lib/site";
import { useTracking } from "../lib/tracking";

export default function Header() {
  const [open, setOpen] = useState(false);
  const { ready, session } = useSession();
  const pathname = usePathname();
  const news = useTracking().flights.reduce((sum, tracked) => sum + tracked.unseen, 0);
  const drops = useSaved().filter((item) => priceDrop(item) > 0).length;
  const close = () => setOpen(false);

  const links = [
    { href: "/flights", label: "Flights", news: 0 },
    { href: "/hotels", label: "Hotels", news: 0 },
    { href: "/status", label: "Flight status", news },
  ];
  if (session) {
    links.push(
      { href: "/saved", label: "Saved", news: drops },
      { href: "/trips", label: "My trips", news: 0 },
      { href: "/profile", label: "Profile", news: 0 },
    );
  }
  if (session?.user.role === "ADMIN") links.push({ href: "/admin", label: "Admin", news: 0 });

  async function logOut() {
    // Not longer than two seconds, also when the backend is asleep
    await Promise.race([turnOffPush().catch(() => {}), new Promise((done) => setTimeout(done, 2000))]);
    clearSession();
    // eslint-disable-next-line @next/next/no-location-assign-relative-destination -- on purpose:
    window.location.assign("/"); // a full reload also clears any private data on the page
  }

  return (
    <header className="border-b border-marigold/50 bg-night text-white">
      <div className="mx-auto flex max-w-6xl flex-wrap items-center justify-between gap-x-2 px-4 py-3.5 sm:px-6">
        <Link href="/" onClick={close} className="font-display text-2xl text-brass">
          {SITE_NAME}
        </Link>
        <button
          type="button"
          className="btn btn-dark lg:hidden"
          aria-expanded={open}
          aria-controls="site-menu"
          onClick={() => setOpen(!open)}
        >
          {open ? "Close" : "Menu"}
        </button>
        <nav
          id="site-menu"
          aria-label="Main"
          className={`${open ? "flex" : "hidden"} w-full flex-col gap-1 pt-3 lg:flex lg:w-auto lg:flex-row lg:items-center lg:gap-2 lg:pt-0`}
        >
          {links.map((link) => {
            const current = pathname === link.href || pathname.startsWith(`${link.href}/`);
            return (
              <Link
                key={link.href}
                href={link.href}
                onClick={close}
                aria-current={current ? "page" : undefined}
                className={`px-3 py-2.5 font-medium underline-offset-8 decoration-marigold decoration-2 hover:text-brass ${current ? "text-brass underline" : ""}`}
              >
                {link.label}
                {link.news > 0 && (
                  <span className="ml-1.5 inline-block rounded-full bg-danger px-2 py-0.5 text-sm font-bold text-white">
                    {link.news}
                    <span className="sr-only"> new</span>
                  </span>
                )}
              </Link>
            );
          })}
          {ready && session && (
            <button type="button" onClick={logOut} className="btn btn-dark">
              Log out
            </button>
          )}
          {ready && !session && (
            <>
              <Link href="/login" onClick={close} className="btn btn-dark">
                Log in
              </Link>
              <Link href="/signup" onClick={close} className="btn btn-accent">
                Sign up
              </Link>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
