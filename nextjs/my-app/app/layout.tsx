import type { Metadata } from "next";
import { Anek_Latin, Rozha_One } from "next/font/google";
import "./globals.css";
import FlightAlerts from "./components/FlightAlerts";
import Footer from "./components/Footer";
import Header from "./components/Header";
import WakingUp from "./components/WakingUp";
import { SITE_NAME } from "./lib/site";

const anek = Anek_Latin({ variable: "--font-anek", subsets: ["latin"] });
const rozha = Rozha_One({ variable: "--font-rozha", subsets: ["latin"], weight: "400" });

export const metadata: Metadata = {
  title: { default: `${SITE_NAME}: flights and hotels in India`, template: `%s | ${SITE_NAME}` },
  description: "Search flights and hotels across India, book your seats or rooms and keep all your trips in one place.",
};

export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return (
    <html lang="en" className={`${anek.variable} ${rozha.variable} h-full antialiased`}>
      <body className="flex min-h-full flex-col font-sans">
        <a href="#main" className="btn btn-accent sr-only z-50 focus:not-sr-only focus:absolute focus:m-2">
          Skip to content
        </a>
        <Header />
        <WakingUp />
        <main id="main" className="flex-1">
          {children}
        </main>
        <Footer />
        <FlightAlerts />
      </body>
    </html>
  );
}
