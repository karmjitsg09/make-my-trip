import type { Metadata } from "next";
import { Suspense } from "react";
import { Loading } from "../components/Messages";
import PageBanner from "../components/PageBanner";
import HotelResults from "./HotelResults";

export const metadata: Metadata = { title: "Hotels" };

export default function HotelsPage() {
  return (
    <>
      <PageBanner photo="hotels" title="Hotels" deep>
        Look around the rooms in 360° before you choose.
      </PageBanner>
      <div className="page relative -mt-24">
        <Suspense fallback={<div className="pt-20"><Loading /></div>}>
          <HotelResults />
        </Suspense>
      </div>
    </>
  );
}
