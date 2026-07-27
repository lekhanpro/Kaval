"use client";

import { useEffect, useState } from "react";
import clsx from "clsx";
import { meta, nav } from "@/lib/content";

export function Nav({
  items = nav,
}: {
  items?: readonly { label: string; href: string }[];
}) {
  const [lifted, setLifted] = useState(false);

  useEffect(() => {
    const onScroll = () => setLifted(window.scrollY > 24);
    onScroll();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => window.removeEventListener("scroll", onScroll);
  }, []);

  return (
    <header
      className={clsx(
        "fixed inset-x-0 top-0 z-40 transition-colors duration-300",
        lifted && "border-b border-line/60 bg-void/80 backdrop-blur-md",
      )}
    >
      <div className="mx-auto flex h-16 w-full max-w-6xl items-center justify-between px-5 md:px-8">
        <a href="#top" className="flex items-center gap-2.5">
          <span
            className="h-2 w-2 rounded-full bg-trust"
            aria-hidden
          />
          <span className="text-sm font-semibold tracking-[0.16em]">KAVAL</span>
        </a>

        <nav aria-label="Sections" className="hidden items-center gap-7 lg:flex">
          {items.map((item) => (
            <a
              key={item.href}
              href={item.href}
              className="text-[13px] text-ink-dim transition-colors hover:text-ink"
            >
              {item.label}
            </a>
          ))}
        </nav>

        <a
          href={meta.repo}
          target="_blank"
          rel="noreferrer noopener"
          className="rounded-full border border-line px-3.5 py-1.5 text-[13px] text-ink-dim transition-colors hover:border-trust/60 hover:text-ink"
        >
          Source
        </a>
      </div>
    </header>
  );
}
