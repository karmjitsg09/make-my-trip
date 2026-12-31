import type { Metadata } from "next";
import { Suspense } from "react";
import { Loading } from "../components/Messages";
import PageBanner from "../components/PageBanner";
import FlightResults from "./FlightResults";

export const metadata: Metadata = { title: "Flights" };

export default function FlightsPage() {
  return (
    <>
      <PageBanner photo="flights" title="Flights" deep>
        Compare the price of each day, freeze it or choose your seat.
      </PageBanner>
      <div className="page relative -mt-24">
        <Suspense fallback={<div className="pt-20"><Loading /></div>}>
          <FlightResults />
        </Suspense>
      </div>
    </>
  );
}
