import type { Metadata } from "next";
import RequireLogin from "../../../components/RequireLogin";
import CancelBooking from "./CancelBooking";

export const metadata: Metadata = { title: "Cancel booking" };

export default async function CancelPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return (
    <RequireLogin>
      <CancelBooking id={id} />
    </RequireLogin>
  );
}
