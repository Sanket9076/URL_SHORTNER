# URL Shortener

A full-stack URL shortening application built with **React**, **Vite**, **Java 21**, **Spring Boot 3**, **Spring Security**, and **MongoDB**.

## Demo

![URL Shortener Demo](demo.webp)

## Features
- **User Authentication**: Sign up, login, and logout using BCrypt password hashing, Spring Security, and JWT tokens stored in `HttpOnly` cookies.
- **URL Shortening**: Convert long URLs into 7-character short links anonymously, or create custom slugs when signed in.
- **Atomic Click Analytics**: Every redirect (`GET /{shortCode}`) atomically increments click counts in MongoDB.
- **Dashboard & Link Management**: View total clicks, active links, search/sort your links, copy short URLs, and delete links you own.
- **Modern UI**: Responsive dark glassmorphism interface featuring 3D animated starfield background (Three.js) and Framer Motion animations.

## Tech Stack
- **Frontend**: React 18, Vite, Tailwind CSS, Framer Motion, React Three Fiber, TanStack Router, TanStack Query, Redux Toolkit, Recharts
- **Backend**: Java 21, Spring Boot 3.4, Spring Security, Spring Data MongoDB, Bean Validation, JJWT (`io.jsonwebtoken`)
- **Database**: MongoDB

## Project Structure
```text
URL_SHORTNER/
├── BACKEND/                  # Java 21 + Spring Boot 3 Maven project
│   ├── src/main/java/com/urlshortener/
│   ├── src/main/resources/application.yml
│   ├── src/test/java/com/urlshortener/
│   ├── Dockerfile
│   ├── .env.example
│   └── pom.xml
├── FRONTEND/                 # React 18 + Vite application
│   ├── src/
│   ├── index.html
│   ├── package.json
│   └── vite.config.js
├── DEPLOYMENT_GUIDE.md
└── README.md
```

## Getting Started

### Prerequisites
- **Java 21** (JDK 21 or newer)
- **Apache Maven 3.9+**
- **MongoDB** (running locally on `mongodb://localhost:27017/url-shortner` or via MongoDB Atlas)

### Running Locally

1. **Clone the repository:**
   ```bash
   git clone https://github.com/Sanket9076/URL_SHORTNER.git
   cd URL_SHORTNER
   ```

2. **Configure environment variables (optional for local defaults):**
   Copy `BACKEND/.env.example` or export environment variables:
   - `MONGO_URI` (default: `mongodb://localhost:27017/url-shortner`)
   - `APP_URL` (default: `http://localhost:8080`)
   - `FRONTEND_URL` (optional extra CORS origin)
   - `JWT_SECRET` (use a strong 32+ character secret in production)

3. **Start the Spring Boot Backend (Default Port: `8080`):**
   ```bash
   cd BACKEND
   mvn spring-boot:run
   ```

4. **Start the Frontend Application (Default Port: `5173`):**
   ```bash
   cd FRONTEND
   npm install
   npm run dev
   ```

5. Open your browser and navigate to `http://localhost:5173`.

## API Endpoints

| Method | Endpoint | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/auth/register` | Public | Register a new user and set JWT `HttpOnly` cookie |
| `POST` | `/api/auth/login` | Public | Authenticate user and set JWT `HttpOnly` cookie |
| `POST` | `/api/auth/logout` | Public | Clear authentication cookie |
| `GET` | `/api/auth/me` | Required | Get the currently authenticated user |
| `POST` | `/api/create` | Optional | Create a short URL (custom `slug` requires authentication) |
| `GET` | `/api/user/urls` | Required | List all short URLs owned by the signed-in user |
| `DELETE` | `/api/urls/{id}` | Required | Delete a short URL owned by the signed-in user |
| `GET` | `/{shortCode}` | Public | Increment click count and `302` redirect to destination URL |

## Running Tests
```bash
cd BACKEND
mvn test
```

## Load Testing (`k6`) — With vs. Without Redis

Run the redirect benchmark against a running backend (`http://localhost:8080`):
```bash
k6 run k6/redirect-test.js
```

| Mode | Lookup Path | Click Write Path | Expected Latency & Bottleneck |
| --- | --- | --- | --- |
| **Without Redis** (MongoDB-only fallback) | Every `GET /{shortCode}` queries MongoDB (`short_urls.short_url`) | Synchronous MongoDB `updateFirst` per click | Higher p95/p99 latency under 100+ VUs due to per-request MongoDB read + write lock contention |
| **With Redis + Async Counting** | Sub-millisecond Redis `GET url:dest:{shortCode}` on cache hit | Non-blocking `@Async` `HINCRBY` in Redis, flushed to MongoDB every 10s | Consistently low p95 latency and higher throughput because MongoDB is off the hot redirect path |
