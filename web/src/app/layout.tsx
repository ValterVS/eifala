import type { Metadata, Viewport } from "next";
import { Inter, Manrope } from "next/font/google";
import "./globals.css";

/*
 * Fonts are downloaded at build time by next/font and served from this application's own origin:
 * the browser never contacts a font service. Both families are licensed under the SIL Open Font License.
 * Manrope: brand and headings. Inter: interface text (docs/design-system.md, "Tipografia").
 */
const display = Manrope({
  variable: "--font-manrope",
  subsets: ["latin"],
  weight: ["600", "700", "800"],
  display: "swap",
});

const sans = Inter({
  variable: "--font-inter",
  subsets: ["latin"],
  display: "swap",
});

export const metadata: Metadata = {
  title: { default: "Ei, fala!", template: "%s · Ei, fala!" },
  description: "Plataforma de atendimento inteligente. Toda boa conexão começa com uma conversa.",
  applicationName: "Ei, fala!",
};

export const viewport: Viewport = {
  themeColor: "#f5f4ee",
  colorScheme: "light",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="pt-BR" className={`${display.variable} ${sans.variable} h-full antialiased`}>
      <body className="flex min-h-full flex-col">{children}</body>
    </html>
  );
}
