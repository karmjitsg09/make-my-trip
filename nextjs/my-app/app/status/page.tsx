import type { Metadata } from "next";
import FlightStatusPage from "./FlightStatusPage";

export const metadata: Metadata = { title: "Flight status" };

export default function Page() {
  return <FlightStatusPage />;
}
