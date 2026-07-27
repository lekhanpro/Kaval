import type { Metadata, Viewport } from "next";
import { Geist, Geist_Mono } from "next/font/google";
import "./globals.css";

const geistSans = Geist({
  variable: "--font-geist-sans",
  subsets: ["latin"],
});

const geistMono = Geist_Mono({
  variable: "--font-geist-mono",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  title: "Kaval — truthful emergency response for Android",
  description:
    "Kaval is a safety-first Android emergency response app built for trusted guardian alerts, live location visibility, and truthful SOS state handling. Functional prototype under validation.",
  applicationName: "Kaval",
  openGraph: {
    title: "Kaval — truthful emergency response for Android",
    description:
      "Never tell the user or guardian that help is active unless the app can prove it.",
    type: "website",
  },
};

export const viewport: Viewport = {
  themeColor: "#071017",
  colorScheme: "dark",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html
      lang="en"
      className={`${geistSans.variable} ${geistMono.variable} h-full antialiased`}
    >
      <body className="min-h-full bg-void font-sans">{children}</body>
    </html>
  );
}
