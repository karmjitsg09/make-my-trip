import type { Metadata } from "next";
import Link from "next/link";
import Reviews from "../../../components/Reviews";

type Props = { params: Promise<{ number: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  return { title: `Reviews of flight ${decodeURIComponent((await params).number)}` };
}

// Reviews belong to the flight number, because each dated flight flies only once.
export default async function FlightReviewsPage({ params }: Props) {
  const number = decodeURIComponent((await params).number).toUpperCase();
  return (
    <div className="page">
      <h1 className="text-3xl font-bold">Reviews of flight {number}</h1>
      <p className="mb-5 mt-1 text-muted">
        From travellers on any date. <Link href="/flights" className="link">See all flights</Link>
      </p>
      <Reviews type="FLIGHT" target={number} />
    </div>
  );
}
