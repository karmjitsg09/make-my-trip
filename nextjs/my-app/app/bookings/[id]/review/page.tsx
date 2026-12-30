import type { Metadata } from "next";
import RequireLogin from "../../../components/RequireLogin";
import WriteReview from "./WriteReview";

export const metadata: Metadata = { title: "Write a review" };

export default async function ReviewPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return (
    <RequireLogin>
      <WriteReview id={id} />
    </RequireLogin>
  );
}
