# Antigravity prompts: my MakeMyTrip internship project

**Deadline:** 8 June 2027. One submission only, and it can't be changed.

## How to use this file

1. In Antigravity, open the folder `C:\Users\Karmjit.S.G\OneDrive\Desktop\elevance`. It holds both the backend (`demo/demo`) and the frontend (`nextjs/my-app`).
2. Paste **Prompt 0** first. Paste it again whenever you start a new chat.
3. Then go in order, **one prompt at a time**. Read the plan before you approve it.
4. After each prompt: run the app, try the feature yourself, make sure you can explain it, then commit.
5. For Prompts 6 to 11, open the portal and paste the original task text where marked. The checklists here are a summary; the portal wording is what you're marked on.

**Before you start:** the internship policy says to complete the tasks independently, and it doesn't clearly say how much AI help is allowed. Ask your mentor. Never use code from another intern's project.

**Never paste passwords or keys into a chat.** Put them in environment variables yourself.

---

## Prompt 0: Project rules (paste first in every new chat)

```text
You are helping me build my internship project, a travel booking site like MakeMyTrip. I am a student and must understand and explain everything in it.

PROJECT
- Backend: demo/demo. Spring Boot 4.1.0, Java 17, Maven wrapper, Spring Data MongoDB, Spring Security, Validation, Lombok. Package: com.makemytrip.demo
- Existing backend packages: config, controllers, models, repositaries (spelled that way), services
- Frontend: nextjs/my-app. Next.js 16.2.10 (App Router, folder "app"), React 19, TypeScript, Tailwind 4
- Database: MongoDB Atlas, database name "makemytrip", existing collection "Users"

RULES
1. Read the existing code before changing anything. Extend my project; do not replace it or start a new one.
2. Show me a short plan first (files, endpoints, data fields) and WAIT for my approval.
3. Work in small steps. Keep the code simple enough for a student to explain.
4. Spring Boot 4 and Next.js 16 are newer than many examples online. Check the official docs for these versions. For Next.js, also read nextjs/my-app/AGENTS.md and the guides in node_modules/next/dist/docs.
5. Never print, log or commit passwords or keys. Read them from environment variables. If one is needed, tell me its name and I will set it.
6. Do not delete files, drop database data, commit, push or deploy without asking me.
7. Calculate prices, refunds and permissions on the backend. Never trust those values from the browser.
8. Do not copy code from any other intern's repository or from the real MakeMyTrip site. Use our own design and name.
9. Validate input and return clear errors with correct status codes: 400, 401, 403, 404, 409.
10. Write tests for the important rules, run them, and show me the real result. If something fails or was not tested, say so.
11. Tests must not use my real Atlas database.

AT THE END OF EVERY TASK give me:
- What changed, file by file
- How to try it myself, step by step
- A simple explanation of how it works
- 3 questions an evaluator might ask, with answers
- A suggested commit message

Reply with a short summary of my current project so I know you have read it. Do not change anything yet.
```

---

## Prompt 1: Fix signup and login (DONE on 30 December 2026, do not paste again)

```text
Fix my existing signup and login. A review found these problems:

1. POST /user/signup accepts "role" from the request, so anyone can become ADMIN.
2. Signup and login both return the password hash.
3. A wrong password returns 200 with an empty body.
4. Login takes the email and password as URL parameters.
5. Login gives no token or session, and SecurityConfig allows every request.
6. There is no CORS setup, so the Next.js site cannot call the API.
7. Error replies do not include a useful message.
8. The signup reply does not include the user's id.
9. The MongoDB connection string, with its password, is written in application.properties.
10. controllers/ResponceBody.java is an unused annotation.

Please do this:
- Add separate request and response classes. Never return the password. Always set the role to USER on the server.
- Validate email format and a minimum password length. Store emails in lowercase, with a unique index.
- Read login details from a JSON body. Return 401 with the same message for an unknown email and a wrong password.
- Add JWT login with an expiry time, plus GET /user/me.
- Public: signup, login, and searching flights and hotels. ADMIN only: /admin/**. Everything else needs login.
- Allow CORS only from the frontend URL, set by an environment variable (http://localhost:3000 for local use).
- Add one global error handler with a consistent JSON format.
- Move the connection string to MONGODB_URI and the JWT key to JWT_SECRET. Add .env.example with empty values, and make sure .env is ignored by Git. Tell me how to set these variables on Windows.
- Explain a safe way for me to make my own account ADMIN.

Test: signup, duplicate email, sending role=ADMIN, correct login, wrong password, no token, USER calling an admin URL, and that no reply contains a password.
```

---

## Prompt 2: Git and my own GitHub repository (DONE on 30 December 2026, do not paste again)

```text
Help me put this project in one GitHub repository under my own account.

- Suggest one repository containing both demo/demo and nextjs/my-app.
- nextjs/my-app already has its own .git folder. Explain what that means and ask me before changing it.
- Create a root .gitignore covering target, node_modules, .next, .idea, .env files and logs.
- Before the first commit, search every file that would be committed for passwords, connection strings and keys. Show me file names only, never the values.
- Check that Git uses my own name and email. It may currently be set to "Your Name".
- Write a short README: what the project is, how to run it, and which environment variables it needs.
- Give me the commands one at a time and explain each. I will run the commit and push myself.
```

---

## Prompt 3: Flights and hotels (DONE on 30 December 2026, do not paste again)

```text
Add flights and hotels to the backend. Plan first.

FLIGHT: flight number, airline, from and to airport (code and city), departure and arrival time, base price, cabin classes, total and available seats, status.
HOTEL: name, city, address, description, star rating, amenities, images, and room types (name, price per night, capacity, total rooms, images).

- Public search for flights: from, to, date, passengers, price range, sort, paging.
- Public search for hotels: city, check-in, check-out, guests, price range, stars, sort, paging.
- Public details page data for one flight and one hotel.
- ADMIN only: create, update, deactivate.
- Store times in UTC and money in a decimal type, not double.
- Add indexes for the search fields and explain why each is needed.
- Add demo data that runs only when I turn it on with a setting, and never twice. Use real Indian cities and airport codes, but made-up airlines, flight numbers and hotels. Flight dates must be in the future, relative to today. Use images I am allowed to use, and list their sources.

Test: search filters, invalid dates, paging, and admin-only access.
```

---

## Prompt 4: Bookings and test payments (DONE on 30 December 2026, do not paste again)

```text
Add bookings for flights and hotels, with payment in test mode only.

- Booking: user, type, flight or hotel and room, travellers, dates, price breakdown, status, payment status, created time, unique reference.
- Statuses: PENDING, CONFIRMED, CANCELLED, EXPIRED, COMPLETED.
- The server calculates the total. Ignore any price sent by the browser.
- Creating a booking holds the seat or room for 10 minutes. If it is not paid, it expires and is released.
- Two people must never get the last seat or room. Use an atomic database update and explain it to me.
- Payment: Razorpay TEST mode. Verify the signature on the server before confirming. Read the keys from environment variables.
- If the keys are missing, show a clearly labelled "Demo payment" option instead.
- Users can only see their own bookings. ADMIN can see all.

Test: correct total, changed price ignored, two people booking the last seat at once, expired hold, wrong payment signature, and opening another user's booking.
```

---

## Prompt 5: Frontend (DONE on 30 December 2026, do not paste again)

```text
Build the Next.js frontend and connect it to my backend. Right now it is only the starter page, a Header with one link, and practice pages (/about and /karmjit).

Pages: home with flight and hotel search, flight results, hotel results, hotel details, signup, login, booking and payment, booking confirmation, my trips (dashboard), profile, and a simple admin area.

- Suggest an original name, colours and style, and let me choose. Do not copy MakeMyTrip's logo or design.
- Keep one API helper file. Read the backend address from an environment variable.
- Explain where the login token is stored and the security trade-off before you build it.
- Show loading, empty and error messages on every page.
- Mobile first. It must work at 360px, 768px and 1280px wide with no sideways scrolling.
- Accessible: labels on inputs, keyboard use, readable contrast.
- Replace the default title, description and starter content. Ask me before removing my practice pages.

At the end, open the site in the browser and go through signup, login, search, booking and my trips. Show me screenshots at mobile and desktop sizes, and list anything that does not work.
```

---

# The 6 internship tasks

## Prompt 6: Cancellation and refunds (BUILT on 30 December 2026, not committed yet, do not paste again)

```text
Build this internship task on top of my bookings.

ORIGINAL TASK TEXT: [paste the cancellation task from the portal]

Checklist:
- Cancel a flight or hotel booking from the dashboard.
- The user must choose a reason from a fixed dropdown list. Save it so ADMIN can see which reasons are common.
- The refund is calculated automatically on the server from clear rules, including partial refunds.
- The portal's example must work: cancelling within 24 hours OF MAKING THE RESERVATION gives 50%. This is counted from the booking time, not the departure time.
- First, propose a small table of refund rules covering every case, including after 24 hours and after departure. Wait for my approval. Keep the rules in one place.
- Show the refund amount and the rule used BEFORE the user confirms.
- Refund tracker: Pending, Processed, Completed, with dates and the expected timeline.
- Release the seat or room after cancelling.
- Cancelling twice must never refund twice.

Test: just before, exactly at and just after 24 hours; an unpaid booking; a second cancel; another user's booking; and a missing reason.
```

## Prompt 7: Reviews and ratings (BUILT on 30 December 2026, do not paste again)

```text
Build this internship task.

ORIGINAL TASK TEXT: [paste the review task from the portal]

Checklist:
- Rate hotels AND flights from 1 to 5 stars, with a written review.
- Upload photos. Limit the number, size and type, and check the real file content, not only the name. Suggest free storage that keeps files after a redeploy.
- Users can reply to reviews.
- Users can mark a review as helpful, once per person.
- Users can flag a review. ADMIN sees flagged reviews and can keep or remove them.
- Sort by most helpful, newest and highest rated. Filter by star rating and by reviews with photos.
- Show the average rating and the number of reviews for each star.
- One review per user per booking. Only people with a real booking can review.
- Show review text safely so nobody can add scripts to the page.
- Label any sample reviews as demo data.

Test: rating 0 and 6, a second review, a review without a booking, voting twice, a wrong file type, each sort order, and moderator-only actions.
```

## Prompt 8: Seat and room selection (BUILT on 30 December 2026, do not paste again)

```text
Build this internship task.

ORIGINAL TASK TEXT: [paste the seat and room task from the portal]

Checklist:
- Interactive seat map from real data: available, taken, selected and premium seats.
- Grid of hotel room types with price, capacity, amenities and rooms left.
- Show the extra cost of premium seats and better rooms clearly, and update the total straight away.
- Room images plus a 3D or 360-degree preview. Suggest a light option that works on phones and loads only when opened.
- Save seat and room preferences in the profile, and use them to highlight good matches in the next booking.
- Availability updates live for everyone looking at the same flight or hotel. Compare WebSocket and Server-Sent Events, recommend one, and explain why.
- Hold the seat while the user pays, then release it if they do not.
- Usable with a keyboard and on a small screen. Do not rely on colour alone.

Test: two users choosing the same seat, hold expiry, the premium price in the total, saved preferences, and a live update in two browser windows.
```

## Prompt 9: Dynamic pricing (BUILT on 30 December 2026, do not paste again)

```text
Build this internship task.

ORIGINAL TASK TEXT: [paste the pricing task from the portal]

Checklist:
- The server changes prices using demand (how full it is), season, and holidays or peak dates.
- The portal's example must work: +20% during holidays or peak periods.
- ADMIN can manage the holiday dates and percentages.
- Set a minimum and maximum price, and explain how several rules combine.
- Show the user why the price changed, for example "Base price + holiday 20%".
- Save every price change and show a price history graph. Use real saved history, and label any demo history.
- Price freeze: lock a price for a limited time with a countdown. The booking must use the frozen price, only for that user, and only until it expires.
- Displayed prices update live, using the same live-update method as the seat map.
- If the price changes during checkout, tell the user and ask them to confirm.

Test: each rule alone, rules together, the limits, first and last holiday day, a valid freeze, an expired freeze, and using another user's freeze.
```

## Prompt 10: Live flight status (BUILT on 30 December 2026, do not paste again)

```text
Build this internship task.

ORIGINAL TASK TEXT: [paste the flight status task from the portal]

Checklist:
- A mock flight status API that simulates updates: On Time, Delayed, Boarding, Departed, Landed, Cancelled.
- Statuses must follow a sensible order. A landed flight cannot go back to boarding.
- Each update has a time, a reason for any delay, the new departure time and the new estimated arrival.
- Users can track several flights at once in the dashboard, with live estimated arrival times.
- Browser push notifications for delays, changed departure times and changed arrival times. Ask permission only after the user clicks a button.
- Also keep a notification list inside the site for people who block push notifications.
- Do not send the same notification twice.
- ADMIN can trigger an update such as "Delayed by 1h", so I can show it in my evaluation meeting.
- Label the data clearly as simulated.

Test: status order, delay calculation, several tracked flights, duplicate notifications, blocked permission, and reconnecting after the internet drops.
```

## Prompt 11: Recommendations (BUILT on 30 December 2026, do not paste again)

```text
Build this internship task.

ORIGINAL TASK TEXT: [paste the recommendations task from the portal]

Checklist:
- Suggest hotels, flights or destinations from the user's bookings, searches, views and saved preferences.
- Add tags such as beach, mountain, city and heritage, so a message like "You liked beaches! Try Bali" is based on real activity.
- Every suggestion has a "Why this recommendation?" tooltip with the true reason. It must work on touch screens too.
- Use collaborative filtering (people with similar activity) together with tag matching. Keep the maths simple and explain it to me with a small example.
- Buttons for Helpful and Not relevant. The feedback must change later suggestions.
- New users with no history see popular choices, labelled as popular.
- Do not suggest things that are sold out, inactive or already marked not relevant.
- Let users clear their activity history.

Test: two users with different interests get different results, feedback changes the results, a new user, and each reason matches the real activity.
```

---

## Prompt 12: Full check before going live

```text
Check the whole project before I deploy. Report first. Do not change anything until I approve.

1. Run all backend tests, the frontend lint and the production build. Show me the real results.
2. Go through the 6 tasks one by one. For every requirement tell me: working, partly working or missing, and how you checked it.
   TASK TEXT: [paste all 6 tasks from the portal]
3. In the browser, test the full journey as a visitor, a user and an admin.
4. Check 360px, 768px and 1280px screens.
5. Security: user A opening user B's data, admin URLs as a normal user, changed prices, file uploads, and secrets in the code or Git history.
6. List the problems from most to least serious. Then fix them one at a time after I agree.
```

## Prompt 13: Deploy

```text
Help me deploy using my own accounts. Explain each step. I will sign in and enter every key myself.

- Frontend on Vercel. The internship rules ask for Netlify or Vercel.
- Backend on a host that runs Java 17. Compare the current free options, including whether they go to sleep when nobody is using them.
- Database on my MongoDB Atlas, with a separate database user that has only the access it needs.
- List every environment variable for each service, names only.
- Allow CORS only from my live frontend address.
- Check that live updates and push notifications work on the live HTTPS site.
- Show a friendly "starting up" message if the backend is waking up.

Then test the live site in a private window and on a phone: signup, search, booking, test payment, cancelling, and all 6 tasks. The site must open without needing special access.
```

## Prompt 14: Project report

```text
Help me prepare my project report. Use only what is really in my code. Do not invent features, numbers or test results.

Give me an outline and ask me questions for each part, so I can write it in my own words:
1. Introduction and what I built
2. Tools used, and why
3. Architecture diagram and database design
4. Each of the 6 tasks: requirement, how I built it, screenshots to take
5. Problems I faced and how I solved them
6. Testing, with real results
7. Security
8. Limits and future improvements
9. Tools and help I used, including AI tools
10. GitHub link and live link

Then ask me 15 practice questions for the evaluation meeting, one at a time, and give feedback on my answers.
```

---

## Before pressing Submit

- [ ] All 6 tasks checked against the original portal text
- [ ] Live link opens in a private window and on a phone
- [ ] GitHub repository is public, under my account, with no secrets in it
- [ ] Report is complete and in my own words
- [ ] I can explain every feature
- [ ] I understand that submitting ends the internship and can't be changed
