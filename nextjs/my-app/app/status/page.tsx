import type { Metadata } from "next";
import PageBanner from "../components/PageBanner";
import FlightStatusPage from "./FlightStatusPage";

export const metadata: Metadata = { title: "Flight status" };

export default function Page() {
  return (
    <>
      <PageBanner photo="status" title="Flight status">
        Track flights to hear about delays, boarding and new arrival times. The news comes from our own practice feed,
        not from a real airline.
      </PageBanner>
      <FlightStatusPage />
    </>
  );
}
