import type { Metadata } from "next";
import PageBanner from "../components/PageBanner";
import RequireLogin from "../components/RequireLogin";
import Trips from "./Trips";

export const metadata: Metadata = { title: "My trips" };

export default function TripsPage() {
  return (
    <>
      <PageBanner photo="trips" title="My trips" width="max-w-3xl" />
      <RequireLogin>
        <Trips />
      </RequireLogin>
    </>
  );
}
