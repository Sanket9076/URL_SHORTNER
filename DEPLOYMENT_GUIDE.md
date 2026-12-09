# Deployment Guide

Follow these steps to deploy the Spring Boot backend and React frontend to production.

## 1. Setup Database (MongoDB Atlas)
1. Go to [MongoDB Atlas](https://www.mongodb.com/cloud/atlas/register) and create a free account.
2. Create a free M0 cluster.
3. Create a Database User and save the **username** and **password**.
4. Under **Network Access**, allow access as needed for your backend host (e.g., `0.0.0.0/0` for dynamic PaaS IPs).
5. Click **Connect** -> **Drivers** and copy the connection string (`mongodb+srv://...`), replacing `<password>` with your database user password.

## 2. Deploy Backend (Render via Docker)
The `BACKEND/` directory includes a multi-stage `Dockerfile` for Java 21 + Spring Boot 3.

1. Create a free account on [Render](https://render.com/).
2. Click **New +** -> **Web Service** and connect your `URL_SHORTNER` GitHub repository.
3. Configure the service:
   - **Root Directory**: `BACKEND`
   - **Language / Environment**: `Docker` (Render will automatically use `BACKEND/Dockerfile`)
4. Add the following **Environment Variables**:
   - `SPRING_PROFILES_ACTIVE`: `prod` (enables fail-fast secret checks and defaults cookies to `COOKIE_SECURE=true`, `COOKIE_SAME_SITE=None`)
   - `MONGO_URI`: Your MongoDB Atlas connection string
   - `JWT_SECRET`: A strong random string (at least 32 bytes; startup fails in `prod` if left at a dev/example default)
   - `ANALYTICS_SALT`: A random string (at least 16 bytes) for salted SHA-256 IP hashing (startup fails in `prod` if left at a dev/example default)
   - `APP_URL`: Your Render service URL (e.g., `https://url-shortner-api.onrender.com`)
   - `FRONTEND_URL`: Your Vercel frontend URL (set after Step 3)
   - `CORS_ALLOWED_ORIGINS`: Comma-separated allowed browser origins (e.g., `https://your-app.vercel.app`, or multiple Vercel preview/prod domains). Combined with `FRONTEND_URL` automatically; trailing slashes are stripped.
   - `COOKIE_SECURE`: `true` (default in `prod` profile; required for `SameSite=None` over HTTPS)
   - `COOKIE_SAME_SITE`: `None` (default in `prod` profile; required for cross-site cookies between Vercel and Render)
   - *(Optional)* `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`, `REDIS_SSL` (`true` for Upstash TLS, `false` for internal Render Key Value; if omitted, the backend automatically falls back to MongoDB & in-memory rate limiting)
   - *(Optional)* `SAFE_BROWSING_ENABLED=true` and `SAFE_BROWSING_API_KEY` for Google Safe Browsing URL checks
5. Click **Create Web Service** and copy your live backend URL once deployed.

## 3. Deploy Frontend (Vercel)
1. Create an account on [Vercel](https://vercel.com/) and import your `URL_SHORTNER` repository.
2. Set the **Root Directory** to `FRONTEND` (Framework Preset: **Vite**).
3. Add the **Environment Variable**:
   - **Name**: `VITE_API_URL`
   - **Value**: Your live Render backend URL (e.g., `https://url-shortner-api.onrender.com`)
4. Click **Deploy** and copy your live Vercel URL.

## 4. Final CORS Sync
Return to Render -> **Environment Variables**, set `FRONTEND_URL` (and optionally `CORS_ALLOWED_ORIGINS` for multiple preview/custom origins) to your exact Vercel origin (e.g., `https://your-app.vercel.app`), and redeploy/restart the backend service so CORS and `SameSite=None; Secure` cookies work cleanly in production.
