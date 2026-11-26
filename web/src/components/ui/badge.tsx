import type { ReactNode } from "react";
import { cn } from "@/lib/cn";

type Tone = "neutral" | "brand";

const TONES: Record<Tone, string> = {
  neutral: "bg-surface-muted text-foreground ring-border",
  brand: "bg-sidebar-active text-primary ring-primary/20",
};

/** Short label for a real attribute (a role, "current"). Never decorative or invented. */
export function Badge({ tone = "neutral", children, className }: { tone?: Tone; children: ReactNode; className?: string }) {
  return (
    <span
      className={cn(
        "inline-flex items-center rounded-sm px-1.5 py-0.5 text-xs font-medium whitespace-nowrap ring-1 ring-inset",
        TONES[tone],
        className,
      )}
    >
      {children}
    </span>
  );
}
