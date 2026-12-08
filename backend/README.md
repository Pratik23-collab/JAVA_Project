# FitPulse Backend Services

This directory contains the server-side API implementations for the FitPulse platform.

## Structure

- `src/` & `prisma/` — **Node.js + Express + TypeScript** REST API (primary runtime used by `npm run dev` and Vercel/Render deployments)
- `java-spring/` — **Java 21 + Spring Boot 3.3.4** enterprise backend with Spring Security 6, JWT auth, JPA/Hibernate, and Thymeleaf views
- `.env.example` — Environment variable reference (`JWT_SECRET`, `FITPULSE_JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `DATABASE_URL`, `FRONTEND_URL`)

## Running Node/Express API

```bash
cp .env.example .env
npm install
npm run prisma:generate
npm run dev
```

Run TypeScript build & Prisma client generation:
```bash
npm run build
```

## Running Java Spring Boot API

See [java-spring/README.md](./java-spring/README.md) for full details:

```bash
cd java-spring
mvn clean spring-boot:run
```

Run tests:
```bash
cd java-spring
mvn test
```

For production (`prod` profile), set `JWT_SECRET` (or `FITPULSE_JWT_SECRET`) and `CORS_ALLOWED_ORIGINS` in the runtime environment.
