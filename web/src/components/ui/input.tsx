import type { InputHTMLAttributes } from "react";
import { cn } from "@/lib/cn";

export const inputClasses = cn(
  "h-control-lg w-full min-w-0 rounded-md border border-border-strong bg-surface px-3 text-base text-foreground sm:text-[0.9375rem]",
  "placeholder:text-foreground-muted",
  "transition-[border-color,box-shadow] duration-(--duration-fast) ease-standard",
  "focus-visible:border-primary focus-visible:shadow-[0_0_0_3px_rgb(32_91_67/0.25)] focus-visible:outline-none",
  "aria-invalid:border-danger aria-invalid:focus-visible:shadow-[0_0_0_3px_rgb(180_35_24/0.2)]",
  "disabled:cursor-not-allowed disabled:bg-disabled disabled:text-disabled-foreground",
);

export function Input({ className, ...props }: InputHTMLAttributes<HTMLInputElement>) {
  return <input className={cn(inputClasses, className)} {...props} />;
}
