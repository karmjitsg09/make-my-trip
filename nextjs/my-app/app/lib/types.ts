// These match the JSON sent by the Spring Boot backend (its dto folder).
export type CabinType = "ECONOMY" | "PREMIUM_ECONOMY" | "BUSINESS";
export type FlightStatus = "SCHEDULED" | "DELAYED" | "BOARDING" | "DEPARTED" | "LANDED" | "CANCELLED";
export type BookingStatus = "PENDING" | "CONFIRMED" | "CANCELLED" | "EXPIRED" | "COMPLETED";
export type PaymentMode = "RAZORPAY_TEST" | "DEMO";

export type Page<T> = { items: T[]; page: number; size: number; totalItems: number; totalPages: number };

export type User = {
  id: string;
  firstname: string;
  lastname: string | null;
  email: string;
  role: string;
  phoneNumber: string | null;
};

export type LoginResult = { token: string; expiresInSeconds: number; user: User };

export type PriceLine = { label: string; amount: number };

// price is what a seat costs now. standardPrice is the price the admin set.
export type Cabin = {
  type: CabinType;
  price: number;
  standardPrice: number;
  adjustments: PriceLine[];
  totalSeats: number;
  availableSeats: number;
};

export type Flight = {
  id: string;
  flightNumber: string;
  airline: string;
  fromCode: string;
  fromCity: string;
  toCode: string;
  toCity: string;
  departureTime: string;
  arrivalTime: string;
  durationMinutes: number;
  basePrice: number;
  totalSeats: number;
  availableSeats: number;
  cabins: Cabin[];
  status: FlightStatus;
  liveStatus: FlightStatus;
  delayMinutes: number;
  active: boolean;
};

export type SeatPosition = "WINDOW" | "MIDDLE" | "AISLE";
export type SeatKind = "STANDARD" | "PREFERRED" | "EXTRA_LEGROOM";

export type Seat = {
  number: string;
  row: number;
  letter: string;
  position: SeatPosition;
  kind: SeatKind;
  fee: number;
  taken: boolean;
};

export type CabinSeats = { type: CabinType; letters: string; availableSeats: number; seats: Seat[] };
export type SeatMap = { flightId: string; cabins: CabinSeats[] };

export type Preferences = { seatPosition: SeatPosition | null; cabinType: CabinType | null; roomTypeName: string | null };

export type PriceHistory = {
  currentPrice: number;
  changes: { oldPrice: number; newPrice: number; reason: string; at: string; sample: boolean }[];
};

// price is null when no flight has enough seats that day.
export type FareDay = { date: string; price: number | null; note: string | null };

// priceNow is null when it is hidden, cancelled or sold out. cabin is the cheapest one, only for flights.
export type SavedItem = {
  type: "FLIGHT" | "HOTEL";
  targetId: string;
  title: string;
  city: string;
  image: string | null;
  departureTime: string | null;
  cabin: CabinType | null;
  savedPrice: number;
  priceNow: number | null;
};

export type PriceFreeze = {
  id: string;
  type: "FLIGHT" | "HOTEL";
  targetId: string;
  option: string;
  checkIn: string | null;
  checkOut: string | null;
  title: string;
  price: number;
  expiresAt: string;
};

export type StatusUpdate = {
  at: string;
  status: FlightStatus;
  title: string;
  reason: string | null;
  expectedDeparture: string;
  expectedArrival: string;
  important: boolean;
};

export type FlightStatusInfo = {
  flightId: string;
  flightNumber: string;
  airline: string;
  fromCode: string;
  fromCity: string;
  toCode: string;
  toCity: string;
  departureTime: string;
  arrivalTime: string;
  expectedDeparture: string;
  expectedArrival: string;
  delayMinutes: number;
  status: FlightStatus;
  title: string;
  reason: string | null;
  updates: StatusUpdate[];
  demo: boolean;
};

export type TrackedFlight = { flight: FlightStatusInfo; unseen: number };

export type Recommendation = {
  type: "HOTEL" | "DESTINATION";
  id: string;
  title: string;
  city: string;
  text: string | null;
  image: string | null;
  fromCode: string | null;
  toCode: string | null;
  headline: string;
  why: string[];
  markedHelpful: boolean;
};

export type RoomType = {
  name: string;
  pricePerNight: number;
  capacity: number;
  totalRooms: number;
  images: string[] | null;
};

// One room type on the chosen dates. stayPrice is one room for all nights, before taxes.
export type RoomOffer = {
  name: string;
  capacity: number;
  images: string[] | null;
  totalRooms: number;
  freeRooms: number;
  standardPrice: number;
  pricePerNight: number;
  stayPrice: number;
  adjustments: PriceLine[];
};

export type Hotel = {
  id: string;
  name: string;
  city: string;
  address: string;
  description: string | null;
  starRating: number;
  amenities: string[];
  images: string[];
  lowestPrice: number;
  roomTypes: RoomType[];
  active: boolean;
};

export type Traveller = { firstName: string; lastName: string | null; age: number };

export type PriceBreakdown = {
  unitPrice: number;
  quantity: number;
  nights: number;
  baseAmount: number;
  lines: PriceLine[];
  taxesAndFees: number;
  totalAmount: number;
  currency: string;
  frozen: boolean;
};

export type Booking = {
  id: string;
  reference: string;
  userId: string;
  type: "FLIGHT" | "HOTEL";
  flightId: string | null;
  flightNumber: string | null;
  airline: string | null;
  fromCode: string | null;
  toCode: string | null;
  departureTime: string | null;
  arrivalTime: string | null;
  cabinType: CabinType | null;
  seatCount: number;
  seats: string[];
  hotelId: string | null;
  hotelName: string | null;
  city: string | null;
  roomTypeName: string | null;
  roomCount: number;
  checkIn: string | null;
  checkOut: string | null;
  guestCount: number;
  travellers: Traveller[];
  priceBreakdown: PriceBreakdown;
  totalAmount: number;
  status: BookingStatus;
  paymentStatus: "PENDING" | "PAID" | "FAILED" | "REFUNDED";
  paymentMode: PaymentMode | null;
  paymentId: string | null;
  paidAt: string | null;
  createdAt: string;
  holdExpiresAt: string;
  cancelReason: CancelReason | null;
  cancelledAt: string | null;
  refund: Refund | null;
};

export type CancelReason =
  | "CHANGE_OF_PLANS"
  | "BOOKED_BY_MISTAKE"
  | "WRONG_DATES"
  | "FOUND_BETTER_PRICE"
  | "ILLNESS_OR_EMERGENCY"
  | "OTHER";

export type Refund = {
  status: "NONE" | "PENDING" | "PROCESSED" | "COMPLETED";
  amount: number;
  percent: number;
  ruleText: string;
  refundId: string | null;
  expectedBy: string | null;
  processedAt: string | null;
  completedAt: string | null;
};

export type CancellationPreview = {
  paidAmount: number;
  refundAmount: number;
  percent: number;
  rule: string;
  expectedBy: string | null;
  rules: { rule: string; percent: number; text: string }[];
};

export type CancelReasonCount = { reason: CancelReason; count: number };

export type PaymentStart = {
  mode: PaymentMode;
  label: string;
  orderId: string;
  keyId: string | null;
  amountInPaise: number;
  amount: number;
  currency: string;
};

export type ReviewType = "HOTEL" | "FLIGHT";
export type FlagReason = "SPAM" | "RUDE" | "NOT_TRUE" | "PRIVATE_DETAILS" | "OTHER";

export type Review = {
  id: string;
  type: ReviewType;
  targetId: string;
  targetName: string;
  authorName: string;
  rating: number;
  text: string;
  photoIds: string[];
  createdAt: string;
  helpfulCount: number;
  replies: { replyId: string; authorName: string; text: string; createdAt: string }[];
  demo: boolean;
  removed: boolean;
  mine: boolean;
  helpfulByMe: boolean;
  reportedByMe: boolean;
};

// stars holds the number of 1, 2, 3, 4 and 5 star reviews, in that order.
export type ReviewSummary = { targetId: string; average: number; count: number; stars: number[]; demoCount: number };

export type BookingReview = { canReview: boolean; message: string | null; review: Review | null };

export type FlaggedReview = { review: Review; reasons: FlagReason[] };
