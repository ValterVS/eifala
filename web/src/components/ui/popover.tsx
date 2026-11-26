"use client";

import {
  type KeyboardEvent,
  type ReactNode,
  type RefObject,
  useCallback,
  useEffect,
  useId,
  useRef,
  useState,
} from "react";
import { cn } from "@/lib/cn";

export type PopoverPlacement = "bottom-start" | "bottom-end" | "top-start" | "right-start" | "right-end";

const PLACEMENTS: Record<PopoverPlacement, string> = {
  "bottom-start": "left-0 top-full mt-1.5",
  "bottom-end": "right-0 top-full mt-1.5",
  "top-start": "bottom-full left-0 mb-1.5",
  "right-start": "left-full top-0 ml-2",
  "right-end": "bottom-0 left-full ml-2",
};

/** Items reachable with the arrow keys inside the panel (links and buttons marked with this attribute). */
export const POPOVER_ITEM = "data-popover-item";

type TriggerProps = {
  ref: RefObject<HTMLButtonElement | null>;
  onClick: () => void;
  "aria-expanded": boolean;
  "aria-controls": string;
};

type PopoverProps = {
  trigger: (props: TriggerProps) => ReactNode;
  children: ReactNode;
  placement?: PopoverPlacement;
  /** Accessible name of the panel, announced when focus enters it. */
  label: string;
  className?: string;
  panelClassName?: string;
};

/**
 * Disclosure popover (WAI-ARIA disclosure pattern): a real button toggles a panel of links and buttons.
 * - Opening moves focus to the first item; arrow keys, Home and End move between items.
 * - Escape closes and returns focus to the trigger.
 * - Clicking outside or tabbing out closes it. Nothing is trapped: Tab always leaves the panel.
 */
export function Popover({ trigger, children, placement = "bottom-start", label, className, panelClassName }: PopoverProps) {
  const [open, setOpen] = useState(false);
  const panelId = useId();
  const rootRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const panelRef = useRef<HTMLDivElement>(null);

  const close = useCallback(() => {
    setOpen(false);
    triggerRef.current?.focus();
  }, []);

  useEffect(() => {
    if (!open) return;
    items(panelRef.current)[0]?.focus();
    function onPointerDown(event: PointerEvent) {
      if (!rootRef.current?.contains(event.target as Node)) setOpen(false);
    }
    document.addEventListener("pointerdown", onPointerDown);
    return () => document.removeEventListener("pointerdown", onPointerDown);
  }, [open]);

  function onKeyDown(event: KeyboardEvent<HTMLDivElement>) {
    if (event.key === "Escape") {
      event.preventDefault();
      event.stopPropagation();
      close();
      return;
    }
    const list = items(panelRef.current);
    if (list.length === 0) return;
    const index = list.indexOf(document.activeElement as HTMLElement);
    const next =
      event.key === "ArrowDown" ? list[(index + 1) % list.length]
      : event.key === "ArrowUp" ? list[(index - 1 + list.length) % list.length]
      : event.key === "Home" ? list[0]
      : event.key === "End" ? list[list.length - 1]
      : null;
    if (next) {
      event.preventDefault();
      next.focus();
    }
  }

  return (
    <div
      ref={rootRef}
      className={cn("relative", className)}
      onBlur={(event) => {
        if (open && !rootRef.current?.contains(event.relatedTarget as Node | null)) setOpen(false);
      }}
    >
      {trigger({ ref: triggerRef, onClick: () => setOpen((current) => !current), "aria-expanded": open, "aria-controls": panelId })}
      <div
        ref={panelRef}
        id={panelId}
        role="group"
        aria-label={label}
        hidden={!open}
        onKeyDown={onKeyDown}
        className={cn(
          "absolute z-(--z-popover) w-72 max-w-[calc(100vw-2rem)] rounded-lg border border-border bg-surface p-1.5 shadow-popover",
          PLACEMENTS[placement],
          panelClassName,
        )}
      >
        {open ? children : null}
      </div>
    </div>
  );
}

function items(panel: HTMLElement | null): HTMLElement[] {
  if (!panel) return [];
  return Array.from(panel.querySelectorAll<HTMLElement>(`[${POPOVER_ITEM}]`)).filter(
    (element) => !element.hasAttribute("disabled") && element.getAttribute("aria-disabled") !== "true",
  );
}

/** Row style shared by links and buttons inside a popover. */
export const popoverItemClasses = cn(
  "flex w-full items-center gap-2.5 rounded-md px-2.5 py-2 text-left text-sm text-foreground",
  "hover:bg-surface-hover focus-visible:bg-surface-hover",
  "disabled:cursor-not-allowed disabled:text-disabled-foreground",
);
