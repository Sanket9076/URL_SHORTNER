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
   - `MONGO_URI`: Your MongoDB Atlas connection string
   - `JWT_SECRET`: A strong random string (at least 32 characters)
   - `ANALYTICS_SALT`: A random string for salted SHA-256 IP hashing
   - `APP_URL`: Your Render service URL (e.g., `https://url-shortner-api.onrender.com`)
   - `FRONTEND_URL`: Your Vercel frontend URL (set after Step 3)
   - `COOKIE_SECURE`: `true`
   - `COOKIE_SAME_SITE`: `None` (required for cross-origin cookies between Vercel and Render)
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
Return to Render -> **Environment Variables**, set `FRONTEND_URL` to your exact Vercel origin (e.g., `https://your-app.vercel.app`), and redeploy/restart the backend service so CORS and cookies work cleanly in production.
