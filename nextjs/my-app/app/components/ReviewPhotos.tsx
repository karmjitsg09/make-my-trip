import Image from "next/image";
import { API_URL } from "../lib/site";
import type { Review } from "../lib/types";

export default function ReviewPhotos({ review }: { review: Review }) {
  if (review.photoIds.length === 0) return null;
  return (
    <ul className="mt-3 flex flex-wrap gap-2">
      {review.photoIds.map((id, i) => (
        <li key={id}>
          <a href={`${API_URL}/reviews/photos/${id}`} target="_blank" rel="noreferrer">
            <Image
              src={`${API_URL}/reviews/photos/${id}`}
              alt={`Photo ${i + 1} from ${review.authorName}, opens larger`}
              width={96}
              height={96}
              unoptimized
              className="size-24 rounded-lg border border-line object-cover"
            />
          </a>
        </li>
      ))}
    </ul>
  );
}
