# hk-daily-places

A daily Hong Kong places guide. One new place every day — hiking trails, shopping malls, movies, and food. Live at https://hkdailyplaces.win.

## What it is

- Public site, server-rendered with Thymeleaf. No JavaScript on public pages, so the full text is in the HTML.
- Home page lists the latest 12 places. Detail pages at `/place/{slug}`. Category pages at `/category/{hiking|shopping|movie|food}`.
- Search at `/search`. Listing pages paginate (12 per page) and sort by newest, oldest, or most viewed.
- Each detail page view adds one to the view count, which feeds the "most viewed" sort.
- FOOD section (食乜嘢？): branch lists with a multi-marker map and Google Maps links. Branch data lives in the `map_locations` table.
- Related places ("you might also like") come from a char-bigram TF-IDF recommender (`tools/related/related.py`) that runs twice a day.
- Admin CMS at `/admin`: React 18 + Vite, behind a login. Add, edit, and delete places, switch draft/published, upload images to Cloudinary, and run SQL in the built-in database console. Admin accounts live in the database with BCrypt-hashed passwords.

## Stack

- Java 17, Spring Boot 3.2.5, Spring Data JPA, Thymeleaf
- Neon Postgres (source of truth), Hibernate `ddl-auto=update`
- MongoDB Atlas Search for `/search`, with a Postgres ILIKE fallback when Mongo is down or not configured
- React 18 + Vite admin CMS, built into the jar and served at `/admin`
- Cloudinary for CMS image uploads (optional); other images are hotlinked
- Docker, hands-on AWS EC2 (t3.small), nginx + Let's Encrypt TLS, Cloudflare DNS
- GitHub Actions for the daily content audit and the related-places recommender

## How it runs

- One Docker container, built in stages: Node builds the CMS, Maven builds the jar, `eclipse-temurin:17-jre` runs it. nginx on the same host proxies to port 8080 and terminates TLS.
- The Hikari pool is small on purpose (minimum-idle 0, maximum 3) so Neon can scale to zero when idle.
- The old Render service now serves only a static redirect to hkdailyplaces.win. The app itself runs on EC2.

## Daily publishing

- A scheduled job runs at about 08:19 HKT and publishes one place a day, rotating HIKING → SHOPPING → MOVIE → FOOD.
- Each post is checked before publishing: three source links that return HTTP 200, and a hero image that is verified live and rights-clear (Wikimedia Commons, TMDB, or similar). Movie posts cover films currently showing or coming soon in Hong Kong.
- Publishing goes through `POST /api/internal/places` with an `X-Job-Token` header matched against `DAILY_JOB_TOKEN`. A repeated slug returns 409.

## Content audit

- `tools/audit/audit.py` scores every published post on five deterministic dimensions and flags duplicates. The GitHub Actions workflow `content-audit-daily` runs it daily at 11:00 HKT and writes scores back to the `places` table.
- `tools/audit/llm_audit.py` scores the same posts with an LLM (Gemini/Groq rotation) on a second rubric.
- Scores live in `audit_score` / `audit_status` / `audited_at` and `audit_llm_score` / `audit_llm_at`. Rewrites clear all five columns so the post gets scored again.

## Architecture

```mermaid
flowchart LR
    V([Visitor]) --> CF[Cloudflare]
    CF --> NG[nginx on EC2<br/>Let's Encrypt TLS]
    NG --> APP[hkplaces :8080<br/>Spring Boot 3.2.5]
    APP --> PG[(Neon Postgres<br/>places, map_locations)]
    APP --> MG[(MongoDB Atlas Search)]
    APP -.->|search fallback<br/>Postgres ILIKE| PG
    CMS([Admin CMS<br/>React 18 + Vite]) --> APP
    JOB([Daily publisher<br/>~08:19 HKT]) -->|POST /api/internal/places<br/>X-Job-Token| APP
```

Full system design diagram (Eraser): https://app.eraser.io/workspace/TktXTd3qaUMdwgCVHXME

## Run it locally

Prerequisites: Java 17, Maven, a Postgres database (local or Neon). Node 20 only if you want to build the admin CMS.

```bash
export DATABASE_URL='jdbc:postgresql://localhost:5432/hkdaily'
export DB_USER='postgres'
export DB_PASSWORD='...'
mvn spring-boot:run
# http://localhost:8080
```

Optional environment variables (names only — never commit values):

- `MONGODB_URI` — Atlas Search. Without it, search falls back to Postgres ILIKE.
- `CLOUDINARY_URL` — CMS image uploads. Without it, uploads return 503.
- `GOOGLE_MAPS_API_KEY` — branch maps on FOOD detail pages.
- `ADMIN_USERNAME` / `ADMIN_PASSWORD` — bootstrap the first admin account when `admin_users` is empty.
- `DAILY_JOB_TOKEN` — enables `POST /api/internal/places`.

With Docker:

```bash
docker build -t hkplaces .
docker run -p 8080:8080 --env-file .env hkplaces
```

Admin CMS on its own, in dev mode:

```bash
cd admin && npm install && npm run dev
```
