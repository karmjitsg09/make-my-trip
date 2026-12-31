// Change the site name here and it changes on every page.
export const SITE_NAME = "Karmjit Travels";

// The backend address. Set NEXT_PUBLIC_API_URL when the site goes online.
export const API_URL = (process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080").replace(/\/+$/, "");

// The cities on this site: for the search forms and the ideas on the home page. code is the airport.
// Add a line here for a new city, with a photo of the same name in public/images/cities.
export const PLACES: { city: string; code?: string; text: string; tags: string[] }[] = [
  { city: "Goa", code: "GOI", text: "Sandy beaches and fresh seafood", tags: ["beaches", "good food"] },
  { city: "Delhi", code: "DEL", text: "Forts, monuments and street food", tags: ["big cities", "history"] },
  { city: "Manali", text: "Snow, pine forests and quiet roads", tags: ["mountains"] },
  { city: "Mumbai", code: "BOM", text: "The sea front, films and busy markets", tags: ["big cities", "good food"] },
  { city: "Chennai", code: "MAA", text: "A long beach and old temples", tags: ["beaches", "history"] },
  { city: "Hyderabad", code: "HYD", text: "Charminar and biryani", tags: ["history", "good food"] },
  { city: "Kolkata", code: "CCU", text: "Old houses, books and sweets", tags: ["history", "culture"] },
  { city: "Bengaluru", code: "BLR", text: "Gardens, cafes and mild weather", tags: ["big cities", "gardens"] },
];

const byName = [...PLACES].sort((a, b) => a.city.localeCompare(b.city));

export const AIRPORTS = byName.flatMap(({ city, code }) => (code ? [{ city, code }] : []));
export const HOTEL_CITIES = byName.map((place) => place.city);

export function cityPhoto(city: string): string | null {
  return HOTEL_CITIES.includes(city) ? `/images/cities/${city.toLowerCase()}.webp` : null;
}
