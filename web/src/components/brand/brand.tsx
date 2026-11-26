import { BUBBLE_PATH, LOGO_WIDTH, WORDMARK_PATH, WORDMARK_TRANSFORM } from "./brand-geometry";

type Tone = "default" | "inverse";

/*
 * Brand colors are fixed by the identity, not by the theme: the mark looks the same everywhere. They are
 * SVG presentation attributes (not inline styles), which the Content Security Policy allows.
 */
const FOREST = "#205B43";
const LIME = "#C8E6A0";
const OFFWHITE = "#F5F4EE";

const COLORS: Record<Tone, { bubble: string; mark: string; text: string }> = {
  default: { bubble: FOREST, mark: LIME, text: FOREST },
  inverse: { bubble: LIME, mark: FOREST, text: OFFWHITE },
};

function SymbolShapes({ tone }: { tone: Tone }) {
  const colors = COLORS[tone];
  return (
    <>
      <path fill={colors.bubble} d={BUBBLE_PATH} />
      <g fill={colors.mark}>
        <rect x="14.2" y="7.4" width="3.6" height="8.6" rx="1.8" />
        <circle cx="16" cy="19.7" r="2" />
      </g>
    </>
  );
}

type BrandProps = {
  tone?: Tone;
  className?: string;
  /** Accessible name. Omit when the mark is decorative (for example, next to the written name). */
  label?: string;
};

/** Compact symbol: collapsed sidebar, mobile header, favicon-sized uses. */
export function BrandSymbol({ tone = "default", className, label }: BrandProps) {
  return (
    <svg
      viewBox="0 0 32 32"
      className={className}
      role={label ? "img" : undefined}
      aria-label={label}
      aria-hidden={label ? undefined : true}
      focusable="false"
    >
      <SymbolShapes tone={tone} />
    </svg>
  );
}

/**
 * Horizontal logo: symbol and wordmark. Named "Ei, fala!" by default; pass `decorative` when the
 * surrounding element (a link, for example) already carries the name.
 */
export function BrandLogo({ tone = "default", className, label = "Ei, fala!", decorative = false }: BrandProps & { decorative?: boolean }) {
  return (
    <svg
      viewBox={`0 0 ${LOGO_WIDTH} 32`}
      className={className}
      role={decorative ? undefined : "img"}
      aria-label={decorative ? undefined : label}
      aria-hidden={decorative || undefined}
      focusable="false"
    >
      <SymbolShapes tone={tone} />
      <path fill={COLORS[tone].text} transform={WORDMARK_TRANSFORM} d={WORDMARK_PATH} />
    </svg>
  );
}
