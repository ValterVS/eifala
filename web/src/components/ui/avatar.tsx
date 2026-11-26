import { cn } from "@/lib/cn";

/** Up to two initials of a real name; never a placeholder photo or an invented logo. */
export function initials(name: string): string {
  const words = name.trim().split(/\s+/).filter(Boolean);
  if (words.length === 0) return "?";
  const first = words[0].charAt(0);
  const last = words.length > 1 ? words[words.length - 1].charAt(0) : "";
  return (first + last).toLocaleUpperCase("pt-BR");
}

type AvatarProps = {
  name: string;
  /** People are round; companies are rounded squares. */
  kind?: "person" | "company";
  size?: "sm" | "md" | "lg";
  className?: string;
};

const SIZES = { sm: "size-7 text-[0.6875rem]", md: "size-8 text-xs", lg: "size-10 text-sm" };

/** Decorative: the name is always written next to it, so it is hidden from assistive technology. */
export function Avatar({ name, kind = "person", size = "md", className }: AvatarProps) {
  return (
    <span
      aria-hidden="true"
      className={cn(
        "inline-flex shrink-0 items-center justify-center font-semibold select-none",
        kind === "person"
          ? "rounded-full bg-surface-muted text-foreground ring-1 ring-border"
          : "rounded-md bg-primary text-primary-foreground",
        SIZES[size],
        className,
      )}
    >
      {initials(name)}
    </span>
  );
}
