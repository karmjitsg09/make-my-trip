import type { Metadata } from "next";
import PageBanner from "../components/PageBanner";
import RequireLogin from "../components/RequireLogin";
import SavedList from "./SavedList";

export const metadata: Metadata = { title: "Saved" };

export default function SavedPage() {
  return (
    <>
      <PageBanner photo="home" title="Saved" width="max-w-3xl">
        We tell you when a price drops, and suggest places like these.
      </PageBanner>
      <RequireLogin>
        <SavedList />
      </RequireLogin>
    </>
  );
}
