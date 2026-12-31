import type { Metadata } from "next";
import PageBanner from "../components/PageBanner";
import RequireLogin from "../components/RequireLogin";
import Profile from "./Profile";

export const metadata: Metadata = { title: "Profile" };

export default function ProfilePage() {
  return (
    <>
      <PageBanner photo="account" title="Your profile" width="max-w-2xl" />
      <RequireLogin>
        <Profile />
      </RequireLogin>
    </>
  );
}
