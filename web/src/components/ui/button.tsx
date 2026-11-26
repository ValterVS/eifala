import type { ButtonHTMLAttributes, ComponentPropsWithRef, ReactNode } from "react";
import { cn } from "@/lib/cn";
import { Spinner } from "./spinner";

export type ButtonVariant = "primary" | "secondary" | "ghost";
export type ButtonSize = "sm" | "md" | "lg";

const VARIANTS: Record<ButtonVariant, string> = {
  primary: "bg-primary text-primary-foreground hover:bg-primary-hover",
  secondary: "border border-border-strong bg-surface text-foreground hover:bg-surface-hover",
  ghost: "text-foreground hover:bg-surface-hover",
};

const SIZES: Record<ButtonSize, string> = {
  sm: "h-8 gap-1.5 px-3 text-sm",
  md: "h-control gap-2 px-4 text-sm",
  lg: "h-control-lg gap-2 px-5 text-[0.9375rem]",
};

/** Classes of a button, for links that must look like one (navigation stays a real link). */
export function buttonClasses(variant: ButtonVariant = "primary", size: ButtonSize = "md", className?: string) {
  return cn(
    "inline-flex shrink-0 items-center justify-center rounded-md font-medium whitespace-nowrap select-none",
    "transition-colors duration-(--duration-fast) ease-standard",
    "disabled:cursor-not-allowed disabled:border-transparent disabled:bg-disabled disabled:text-disabled-foreground",
    "aria-busy:cursor-wait",
    VARIANTS[variant],
    SIZES[size],
    className,
  );
}

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: ButtonVariant;
  size?: ButtonSize;
  /** Shows a spinner, ignores repeated clicks and announces the busy state. */
  loading?: boolean;
  /** Text shown while loading (for example "Entrando…"); defaults to the children. */
  loadingText?: ReactNode;
  icon?: ReactNode;
};

export function Button({
  variant = "primary",
  size = "md",
  loading = false,
  loadingText,
  icon,
  className,
  children,
  type = "button",
  ...props
}: ButtonProps) {
  return (
    <button
      type={type}
      aria-busy={loading || undefined}
      className={cn(buttonClasses(variant, size, className), loading && "pointer-events-none")}
      {...props}
    >
      {loading ? <Spinner /> : icon}
      {loading && loadingText ? loadingText : children}
    </button>
  );
}

type IconButtonProps = ComponentPropsWithRef<"button"> & {
  /** Accessible name: icon-only buttons are never unlabeled. */
  label: string;
  variant?: Exclude<ButtonVariant, "primary">;
  size?: "sm" | "md";
};

export function IconButton({
  label,
  variant = "ghost",
  size = "md",
  className,
  children,
  type = "button",
  ...props
}: IconButtonProps) {
  return (
    <button
      type={type}
      aria-label={label}
      className={cn(
        "inline-flex shrink-0 items-center justify-center rounded-md text-foreground",
        "transition-colors duration-(--duration-fast) ease-standard disabled:cursor-not-allowed disabled:text-disabled-foreground",
        variant === "secondary" ? "border border-border-strong bg-surface hover:bg-surface-hover" : "hover:bg-surface-hover",
        size === "sm" ? "size-8" : "size-control",
        className,
      )}
      {...props}
    >
      {children}
    </button>
  );
}
