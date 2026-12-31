# Travel booking website

An internship project: a travel booking site inspired by MakeMyTrip.

## What works now
- Sign up and log in with JWT tokens
- Passwords stored as BCrypt hashes
- Separate USER and ADMIN permissions
- Flight search by route, date, passengers, cabin and price
- Hotel search by city, dates, guests, price and stars (hides rooms that are full on the chosen dates)
- Admin can add, edit, hide and show flights and hotels (without overwriting concurrent bookings)
- Flight and hotel bookings with 10-minute seat/room holds and automatic expiry
- Razorpay TEST mode payments (with server-side signature checks) or Demo payment fallback
- Reviews of hotels and flights with stars, photos, replies, helpful votes and reports that an admin checks
- Seat maps, seat and cabin upgrades, 360° room photos, a 3D room model, and saved seat and room preferences
- Prices that change with holidays and demand, a price history graph, a fare calendar and price freeze
- A saved list of hotels and flights, with a message when a price drops
- Live flight status from our own practice feed, with delay reasons, new arrival times and notifications, also when the website is closed
- Recommendations with a reason for each one, which learn from saved places, "Helpful" and "Not for me"
- Users can edit their profile, and admins can search the users
- Automated tests
- Website for phones, tablets and computers: search, results, hotel pages, login, booking, demo payment, my trips and profile
- Admin pages to manage flights and hotels and see all bookings

All six extra internship features are built. The site is online at https://karmjit-travels.vercel.app. [DEPLOY.md](DEPLOY.md) explains how it was put online.

## Built with
- Backend: Java 17, Spring Boot 4.1, Spring Security, MongoDB (`demo/demo`)
- Frontend: Next.js 16, React 19, TypeScript, Tailwind CSS 4 (`nextjs/my-app`)

## Run the backend
1. Install Java 17 or newer.
2. In `demo/demo`, copy `.env.example` to `.env` and fill in the values.
3. Run `.\mvnw.cmd spring-boot:run` on Windows, or `./mvnw spring-boot:run` on Mac and Linux.
4. Open http://localhost:8080

| Setting | What it is |
|---|---|
| `MONGODB_URI` | MongoDB connection string |
| `JWT_SECRET` | Random secret, at least 32 characters |
| `FRONTEND_URL` | Website address allowed to call the backend, for example `http://localhost:3000` |
| `DEMO_DATA` | Optional. `true` adds made-up flights for the next 45 days and made-up hotels |
| `RAZORPAY_KEY_ID` | Optional. Razorpay **test** key id (`rzp_test_...`). Leave empty for Demo payment |
| `RAZORPAY_KEY_SECRET` | Optional. Razorpay **test** key secret. Leave empty for Demo payment |
| `BOOKING_HOLD_MINUTES` | Optional. Minutes to hold seats/rooms for unpaid bookings (default `10`) |
| `DEMO_REFUND_STEP_MINUTES` | Optional. Minutes between the steps of a demo refund (default `2`) |
| `REVIEWS_ALLOW_UPCOMING` | Optional. `true` lets people review a paid booking before the trip, to show the project |
| `PRICE_FREEZE_HOURS` | Optional. How long a frozen price lasts (default `24`). The website text says 24 hours, so change `PriceNotes.tsx` too |

## Run the website
1. Install Node.js 20.9 or newer.
2. Start the backend first (see above).
3. In `nextjs/my-app`, run `npm install`, then `npm run dev`.
4. Open http://localhost:3000

If the backend is not on http://localhost:8080, copy `.env.example` to `.env.local` and set `NEXT_PUBLIC_API_URL`.

Useful files in `nextjs/my-app/app`:

| File | What it does |
|---|---|
| `lib/api.ts` | The only file that calls the backend |
| `lib/session.ts` | Saves the login and tells pages who is logged in |
| `lib/site.ts` | Site name, backend address, airports, cities and their photos |
| `lib/push.ts` | Turns on notifications for when the website is closed |
| `lib/saved.ts` | The saved list and its price-drop messages |
| `components/` | Parts shared by several pages |

## Where the login is stored
The login token is kept in the browser's `localStorage`, so a refresh does not log you out. The risk is that a harmful script running on the site could read it. To lower that risk, the site never inserts raw HTML and the token expires after 24 hours. A safer choice for a real product is an `httpOnly` cookie. The backend checks the token and role on every private request, so changing the role in the browser gives no extra access.

## Cancelling and refunds
| When | Refund |
|---|---|
| The airline cancelled the flight | 100% |
| Within 24 hours of booking (exactly 24 hours counts) | 50% |
| Later, 3 days or more before the trip | 25% |
| Later, less than 3 days before the trip | 0% |
| Before paying | Nothing to refund |

These rules are also shown on the booking page, before the user pays (`components/RefundPolicy.tsx`; change it together with the rules).

A trip that has started cannot be cancelled. A hotel stay starts at 2 pm on the check-in day.
The percentages are in `models/RefundRule.java` and the timing is in `services/RefundRules.java`.

A refund goes from Pending to Processed (sent to the bank) to Completed. A demo refund does this in
minutes and moves no money. For a Razorpay test payment, Completed means 7 working days have passed
since it was sent; the bank itself does not tell us. Public holidays are not counted.

## Reviews
- Only a paid booking can be reviewed, once, after the flight lands or from the check-out day. A unique index in MongoDB stops two reviews of one booking.
- Flight reviews belong to the flight number, because each dated flight flies only once.
- Up to 4 photos of 3 MB each. The backend opens every photo and saves a new JPEG, so a renamed file is refused and hidden data, such as where the photo was taken, is not kept.
- Photos are saved in MongoDB, so they are still there after the app is deployed again.
- An admin keeps or removes a reported review. A removed review is hidden and does not count in the rating.
- With `DEMO_DATA=true`, made-up reviews are added and marked "Demo review".

## Seats and rooms
- The seat map is drawn from the number of seats in each cabin. A preferred seat costs ₹300 more and extra legroom ₹700.
- One database update checks that the chosen seats are free and takes them, so two people can never get the same seat.
- Seats and rooms come back when a booking is cancelled or not paid in time.
- The seat map asks for news every 5 seconds and the room list every 10 seconds.
- The 360° room photos show a similar real room, not the hotel’s own room, because the demo hotels are made up. If a phone or browser can’t show them, the 3D model (made with CSS only) is shown instead.

## Prices
| Reason | Added to the standard price |
|---|---|
| Holiday or peak dates | 20% |
| Summer season | 10% |
| At least half of the seats or rooms are sold | 10% |
| At least 80% are sold (instead of the 10%) | 25% |

The dates are in `services/TravelCalendar.java` and the percentages in `application.properties`. The page always shows
what was added and why. Hotel prices are worked out for each night.

The fare calendar shows the cheapest price of seven days around the chosen date, so the user can see which day is cheaper and why.

A user can save up to 30 hotels and flights with the heart button. The site remembers the price of that moment and shows
a message when the price is lower. It looks for new prices every minute while the website is open.

A user can freeze up to 3 prices for 24 hours. They then pay the frozen price or today's price, whichever is lower.
A freeze keeps the price, not the seat. With `DEMO_DATA=true`, the older part of each price graph is made up; it is
dashed and labelled as sample data.

## Live flight status
There is no real airline behind this. `services/FlightTimeline.java` works out the news of each flight from the clock:
on time, delayed with a reason, boarding, departed, a new arrival time and landed. An admin can send their own update
from the "Edit flight" page, and it then replaces the practice news.

Paid flights are tracked by themselves. "Play a demo flight" shows a whole flight in about two minutes.
The list "Flights today" starts with the flights that have news: boarding, delayed, cancelled and in the air.

After "Turn on notifications", news about tracked flights also arrives when the website is closed:
1. The browser gives the website an address at its own notification service (Google, Mozilla, Microsoft or Apple). The backend saves it.
2. `services/PushJob.java` looks for news every 10 seconds and sends each piece of news once.
3. `services/WebPush.java` locks the message, so only that browser can read it, and signs it with our key. The key pair is
   made by itself the first time and saved in the database, so there is nothing to set up.
4. `public/sw.js` runs in the background of the browser and shows the message.

The browser itself must be running, and the backend must be awake. On the free Render plan the backend sleeps after
15 minutes without visitors, and it sends nothing until someone opens the website again. News older than 2 hours is not sent.
On an iPhone, notifications only work after adding the website to the Home Screen. Price drops of saved places are
only shown while the website is open. Logging out stops the notifications in that browser.

## Recommendations
`services/Recommender.java` gives each hotel and city points for:
1. being like the places the user booked (more after a good review, less after a bad one)
2. being chosen by travellers who share a trip with the user (collaborative filtering)
3. being like the places the user saved with the heart button
4. being like the things the user marked as helpful or not
5. its guest rating

With `DEMO_DATA=true`, the people behind the made-up reviews also count as travellers, so point 2 works for a new account
after its first trip. The website then says "sample data".

The reasons for the points are the text behind "Why this recommendation?". The points are worked out again on every
visit, so each new booking, review, saved place or click changes the result.

## Make an admin
Sign up on the website, then change that user's `role` from `USER` to `ADMIN` in the `Users` collection in MongoDB. Log out and in again to see the Admin link.

The admin lists show only flights and hotels that visitors can see. Once a hidden one has left the page, it cannot be found again from the website yet.

## Run the tests
In `demo/demo`, run `.\mvnw.cmd test`. The tests do not use the real database.

## API so far
| Method | Path | Who can use it |
|---|---|---|
| POST | `/user/signup` | Everyone |
| POST | `/user/login` | Everyone |
| GET, PUT | `/user/me` | Logged-in users |
| GET, PUT | `/user/preferences` | Logged-in users |
| GET | `/admin/users` | Admins |
| GET | `/flights`, `/flights/{id}` | Everyone |
| GET | `/hotels`, `/hotels/{id}` | Everyone |
| GET | `/flights/{id}/seats`, `/hotels/{id}/rooms` | Everyone |
| GET | `/flights/{id}/price-history`, `/hotels/{id}/price-history` | Everyone |
| GET | `/flights/fare-calendar` | Everyone |
| GET | `/flights/live`, `/flights/{id}/status` | Everyone |
| GET | `/saved` | Logged-in users |
| PUT, DELETE | `/saved/{type}/{targetId}` | Logged-in users |
| GET, POST | `/price-freezes` | Logged-in users |
| DELETE | `/price-freezes/{id}` | Logged-in users (own only) |
| GET, POST | `/tracking` | Logged-in users |
| POST | `/tracking/demo`, `/tracking/seen` | Logged-in users |
| DELETE | `/tracking/{flightId}` | Logged-in users |
| GET | `/push/key` | Logged-in users |
| POST, DELETE | `/push/subscriptions` | Logged-in users |
| GET | `/recommendations` | Logged-in users |
| POST, DELETE | `/recommendations/feedback` | Logged-in users |
| POST | `/admin/flights/{id}/status` | Admins |
| POST | `/admin/flights`, `/admin/hotels` | Admins |
| PUT | `/admin/flights/{id}`, `/admin/hotels/{id}` | Admins |
| PATCH | `/admin/flights/{id}/activate`, `/deactivate` (same for hotels) | Admins |
| POST | `/bookings/flights`, `/bookings/hotels` | Logged-in users |
| GET | `/bookings`, `/bookings/{id}` | Logged-in users (own only) |
| POST | `/bookings/{id}/payments/start`, `/bookings/{id}/payments/confirm` | Logged-in users (own only) |
| GET | `/bookings/{id}/cancellation` | Logged-in users (own only). Shows the refund before cancelling |
| POST | `/bookings/{id}/cancel` | Logged-in users (own only) |
| GET | `/admin/bookings`, `/admin/bookings/cancel-reasons` | Admins |
| GET | `/reviews`, `/reviews/summaries`, `/reviews/photos/{id}` | Everyone |
| GET, POST | `/bookings/{id}/review` | Logged-in users (own only) |
| POST, DELETE | `/reviews/{id}/helpful` | Logged-in users |
| POST | `/reviews/{id}/replies`, `/reviews/{id}/flag` | Logged-in users |
| GET | `/admin/reviews/flagged` | Admins |
| POST | `/admin/reviews/{id}/moderation` | Admins |
| DELETE | `/admin/reviews/{id}/replies/{replyId}` | Admins |

## Pictures and demo data
The demo hotels are saved with simple drawings, and the website shows a real photo of a similar hotel instead (`HotelPicture.tsx`). The hotel, city and background photos are from Unsplash, free to use under the [Unsplash License](https://unsplash.com/license): Fabio Fistarol ([sagar-lehar-resort](https://unsplash.com/photos/qai_Clhyq0s)); Zoshua Colah ([coconut-lane-stay](https://unsplash.com/photos/kRGvZqCUIt4), [the-harbour-lantern](https://unsplash.com/photos/SXePqzrArfY), [garden-byte-hotel](https://unsplash.com/photos/awY6zBWL668)); Maverick Frame ([metro-nest-mumbai](https://unsplash.com/photos/-l1mdvHjaR4)); Dad hotel ([chandni-court-hotel](https://unsplash.com/photos/FCSDBKliyTQ)); Andreas Conrad FrontRowSociety ([rajpath-budget-inn](https://unsplash.com/photos/5uloPe0ltm0)); Ish Consul ([pearl-minar-suites](https://unsplash.com/photos/HzsNeQQqPkA)); Sasha Kaunas ([marina-breeze-hotel](https://unsplash.com/photos/xEaAoizNFV8)); Thilina Alagiyawanna ([howrah-heritage-house](https://unsplash.com/photos/jovr2uleMYg)); rashid khreiss ([pine-ridge-retreat](https://unsplash.com/photos/nB6kI5sxdVc)). Backgrounds and cities: Manuinder Sekhon ([home](https://unsplash.com/photos/lAhhKIYEU6g)); Astra Liu ([flights](https://unsplash.com/photos/pEZ9uGCEdF4)); Zion C ([hotels](https://unsplash.com/photos/4Y7DTHX1ins)); Cemrecan Yurtman ([status](https://unsplash.com/photos/JQzCfFhhLzQ)); Udayaditya Barua ([trips](https://unsplash.com/photos/LNPMEcPdBcs)); Ravi Shekhar ([account](https://unsplash.com/photos/P0a6TT0CvKg)); alexey turenkov ([goa](https://unsplash.com/photos/bWJiSZjIgTM)); SIBY ([chennai](https://unsplash.com/photos/QXIBCvvA_jc)); Avijeet Si ([mumbai](https://unsplash.com/photos/DX6363L6m5o)); shalender kumar ([delhi](https://unsplash.com/photos/XjKaPInYVCM)); Aaron Antony Paul ([bengaluru](https://unsplash.com/photos/ymT1QvLdOp0)); Kanishq Kancharla ([hyderabad](https://unsplash.com/photos/pWH7AigRk18)); Paras Verma ([kolkata](https://unsplash.com/photos/KucspYX1Ft0)); Vivek ([manali](https://unsplash.com/photos/b3NqTsm5MCI)). The 360° room photos in `nextjs/my-app/public/images/rooms` are by Greg Zaal from Poly Haven ([Cabin](https://polyhaven.com/a/cabin), [Hotel Room](https://polyhaven.com/a/hotel_room) and [Lythwood Room](https://polyhaven.com/a/lythwood_room)), free to use under CC0. They were made smaller for this website. The plane seat pictures in `nextjs/my-app/public/images/seats` are 3D pictures made with Blender for this project. All airlines, flight numbers and hotels in the demo data are made up.
