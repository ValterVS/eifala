import { cn } from "@/lib/cn";

/** Loading placeholder. Hidden from assistive technology; pair it with a text status. */
export function Skeleton({ className }: { className?: string }) {
  return <span aria-hidden="true" className={cn("block animate-pulse rounded-md bg-surface-muted", className)} />;
}
