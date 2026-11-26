/** Joins class names, skipping empty values. Variants are plain objects; no runtime class merging. */
export function cn(...values: Array<string | false | null | undefined>): string {
  return values.filter(Boolean).join(" ");
}
