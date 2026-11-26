import { CircleAlert, CircleCheck, Info, TriangleAlert } from "lucide-react";
import type { ReactNode } from "react";
import { cn } from "@/lib/cn";

type Tone = "info" | "success" | "warning" | "danger";

const TONES: Record<Tone, { container: string; icon: typeof Info }> = {
  info: { container: "border-border bg-surface-muted text-foreground", icon: Info },
  success: { container: "border-success/30 bg-success-surface text-success", icon: CircleCheck },
  warning: { container: "border-warning/30 bg-warning-surface text-warning", icon: TriangleAlert },
  danger: { container: "border-danger/30 bg-danger-surface text-danger", icon: CircleAlert },
};

type AlertProps = {
  tone?: Tone;
  title?: string;
  children?: ReactNode;
  /** "alert" interrupts screen readers (errors after an action); "status" is polite. */
  role?: "alert" | "status";
  id?: string;
  className?: string;
};

/** Message with an icon and text: the state is never conveyed by color alone. */
export function Alert({ tone = "info", title, children, role, id, className }: AlertProps) {
  const { container, icon: Icon } = TONES[tone];
  return (
    <div id={id} role={role} className={cn("flex gap-3 rounded-md border px-3.5 py-3 text-sm", container, className)}>
      <Icon aria-hidden="true" className="mt-0.5 size-4 shrink-0" />
      <div className="min-w-0">
        {title ? <p className="font-semibold">{title}</p> : null}
        {children ? <div className={cn(title && "mt-0.5", "text-foreground")}>{children}</div> : null}
      </div>
    </div>
  );
}
