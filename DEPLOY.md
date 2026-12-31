# How to put the site online

Nothing is online yet. The project is ready for it, and this guide has the steps.

| Part | Where | Folder |
|---|---|---|
| Database | MongoDB Atlas (already used) | |
| Backend | Render, free plan, with Docker | `demo/demo` |
| Website | Vercel, free Hobby plan (personal, non-commercial projects only) | `nextjs/my-app` |

Do the steps in this order, because each one needs an address from the step before.
Type every password and secret yourself, only into Atlas, Render or your own `.env`. Never put one in a file that goes to GitHub.
Buttons on these websites can move or get new names.

## 1. GitHub
Render and Vercel build from GitHub, so the newest code must be there first.

- `.env` must not be in the list of files to commit. Git already ignores it.
- Leave out the folder `demo/demo/.claude/`. It is not part of the project.

## 2. Database (Atlas)
1. Open **Database Access** and add a new database user with a new, long password made of letters and numbers only. Other characters can break the connection string.
2. Under **Specific Privileges** give it `readWrite` on the database `makemytrip`. It then cannot touch anything else.
3. Change the password of the old database user too, and put the new one in `demo/demo/.env` on your computer.

## 3. Backend (Render)
1. Choose **New**, **Web Service**, and pick the GitHub repository.
2. Settings: Language **Docker**, Root Directory `demo/demo`, Instance Type **Free**. If there is a Health Check Path, use `/`.
3. Add these environment variables:

| Name | Value |
|---|---|
| `MONGODB_URI` | The Atlas connection string with the new user from step 2 |
| `JWT_SECRET` | A new random secret, not the one from your computer (see below) |
| `FRONTEND_URL` | `http://localhost:3000` for now. Step 5 changes it |
| `DEMO_DATA` | `true` |
| `REVIEWS_ALLOW_UPCOMING` | Optional. `true` lets the examiner write a review before the trip date |

Do not set `PORT`. Render does that.

To make a secret, run this in PowerShell and copy the result:

```powershell
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

4. Let Render reach the database: on the service page open **Connect**, then **Outbound**, and copy the address ranges.
   In Atlas open **Network Access** and add each one. This is safer than `0.0.0.0/0`, which lets the whole internet try to log in.
   Other Render customers in the same region share these ranges, so the strong password still matters.
5. Deploy again if the first try could not reach the database. Then open the Render address (`https://....onrender.com`). You should see a short message from the backend.

## 4. Website (Vercel)
1. Choose **Add New**, **Project**, and import the same repository.
2. Set Root Directory to `nextjs/my-app`. Vercel finds Next.js by itself.
3. Add the environment variable `NEXT_PUBLIC_API_URL` with the Render address, starting with `https://`.
4. Deploy. The build stops with a clear message if the address is missing or does not start with `https://`.

This address is built into the website. After changing it, deploy again.

## 5. Connect the two
On Render, change `FRONTEND_URL` to the main Vercel address, for example `https://my-site.vercel.app`, and let it deploy again.
The backend accepts only this one address, so Vercel's extra preview addresses will not load any data.

## 6. Check the live site
Use a private window and also a phone:

- [ ] The site opens without asking for a Vercel login
- [ ] Flights and hotels appear
- [ ] Sign up, log in, choose a seat, use the demo payment, see the trip
- [ ] Cancel the trip and see the refund
- [ ] Price graph, price freeze and hotel rooms in 3D
- [ ] Flight status: "Turn on notifications", wait for "also when this site is closed", press "Play a demo flight", then close the tab. Messages should still arrive
- [ ] Recommendations and "Why this recommendation?"
- [ ] Admin pages work for the admin and not for a normal user (see "Make an admin" in the README)

## If something goes wrong
| What you see | What to check |
|---|---|
| "The server is waking up" | Normal on the free plan. Wait about a minute |
| "Check your connection" on every page | `FRONTEND_URL` on Render must be exactly the address in the browser |
| The Vercel build stops with "Set NEXT_PUBLIC_API_URL" | Step 4, point 3 |
| Render log: "Could not add the demo data" or a timeout | Network Access in Atlas, and the user and password in `MONGODB_URI` |
| Render log: "JWT_SECRET must be at least 32 characters" | Make a new secret (step 3) |

## Good to know
- **The free backend sleeps** after 15 minutes without visitors and needs about a minute to start. Open the site a few minutes before showing it.
  While it sleeps, unpaid bookings do not expire and demo refunds do not move on. They catch up when it wakes.
  Notifications are not sent while it sleeps either.
- Render gives 750 free hours a month, enough for one service. Without a payment card it stops the service at the limit.
- Demo flights are added for the next 45 days each time the backend starts.
- If your computer uses the same database, bookings you make at home also appear on the live site.
- There is no limit on wrong login attempts yet. Use a long password for the admin account.
- Payments stay in Demo mode while the Razorpay settings are empty. Only ever use Razorpay **test** keys.

## Try the Docker image on your own computer
Docker Desktop must be running. In `demo/demo`:

```powershell
docker build -t travel-backend .
```

```powershell
docker run --rm --env-file .env -p 127.0.0.1:8081:8080 travel-backend
```

Then open http://localhost:8081. This uses the database from your `.env`.
