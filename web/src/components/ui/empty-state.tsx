import type { LucideIcon } from "lucide-react";
import type { ReactNode } from "react";
import { cn } from "@/lib/cn";

type EmptyStateProps = {
  icon: LucideIcon;
  title: string;
  /** Heading level that fits the page outline. */
  headingLevel?: 2 | 3;
  children?: ReactNode;
  className?: string;
};

/** Honest empty state: says what is missing and why, without fake data or zeros. */
export function EmptyState({ icon: Icon, title, headingLevel = 2, children, className }: EmptyStateProps) {
  const Heading = headingLevel === 2 ? "h2" : "h3";
  return (
    <div className={cn("flex flex-col items-start gap-3 rounded-lg border border-dashed border-border-strong/60 px-5 py-6 sm:px-6", className)}>
      <span className="inline-flex size-10 items-center justify-center rounded-md bg-surface-muted text-primary">
        <Icon aria-hidden="true" className="size-5" />
      </span>
      <div className="max-w-prose">
        <Heading className="font-display text-base font-bold text-foreground">{title}</Heading>
        {children ? <div className="mt-1 text-sm leading-relaxed text-foreground-muted">{children}</div> : null}
      </div>
    </div>
  );
}
