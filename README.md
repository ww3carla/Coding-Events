# Coding Events

A Spring Boot web application for organizing coding meetups. Events have a category, contact details and tags, and what a user can see or change depends on their role.

**Demo:** https://coding-events.onrender.com

The demo service sleeps when idle, so the first request can be slow. If it does not load, follow [Run locally](#run-locally).

## Features

- Registration and form login, with passwords hashed using BCrypt
- Three roles: `USER`, `DEVELOPER` and `ADMIN`
- Browse events, filter them by category and view their details
- Create and delete events, and add tags to them
- Manage categories and tags
- Server-side validation, with duplicate usernames and emails rejected

## Access rules

Every route needs an explicit rule in [`SecurityConfig`](src/main/java/com/ww3carla/coding_events/config/SecurityConfig.java). Anything without one is denied.

| Route | Anonymous | USER | DEVELOPER | ADMIN |
|---|:---:|:---:|:---:|:---:|
| `/`, `/login`, `/register` | ✅ | ✅ | ✅ | ✅ |
| `/events`, `/events/detail`, `/categories`, `/tags` | – | ✅ | ✅ | ✅ |
| `/events/create`, `/events/delete`, `/events/add-tag` | – | – | ✅ | ✅ |
| `/users`, `/users/{id}` | – | – | ✅ | ✅ |
| `/categories/create`, `/tags/create` | – | – | – | ✅ |
| `/roles`, `/roles/{id}` | – | – | – | ✅ |

The rules cover both the form (`GET`) and its submission (`POST`). Anonymous visitors are redirected to the login page; logged-in users without the right role get `403 Forbidden`. `POST` requests also need a CSRF token.

## Tech stack

Java 21, Spring Boot 4, Spring MVC, Spring Security, Spring Data JPA (Hibernate), PostgreSQL, Thymeleaf, Bootstrap, Gradle, Docker, Render

## Run locally

You need JDK 21 and Docker (or your own PostgreSQL server).

1. Start a database:

   ```bash
   docker run --name coding-events-db -e POSTGRES_DB=codingevents -e POSTGRES_PASSWORD=postgres -p 5432:5432 -d postgres:17
   ```

2. Copy `.env.example` to `.env`. Its values match the database above, and Git ignores `.env`.

   ```bash
   cp .env.example .env
   ```

3. Start the application (`.\gradlew.bat bootRun` on Windows). The tables and the three roles are created at startup.

   ```bash
   ./gradlew bootRun
   ```

4. Open http://localhost:8080 and register. New accounts get the `USER` role. To make one an admin, replace `your_username` and log in again:

   ```bash
   docker exec coding-events-db psql -U postgres -d codingevents -c "INSERT INTO users_roles(users_id, roles_id) SELECT u.id, r.id FROM users u, roles r WHERE u.username = 'your_username' AND r.role = 'ADMIN';"
   ```

Never put real credentials in `application.properties`; use `.env` or environment variables.

## Tests

```bash
./gradlew test
```

The tests use an in-memory H2 database, so they need no setup. They check every controller route as an anonymous visitor and as each role. One test compares the controllers with the access table, so a new route without a test case fails the suite.

Other tests cover registration, form errors, missing items and the error page.

## Project structure

```text
src/main/java/com/ww3carla/coding_events
├── config        security rules and user loading
├── controllers   web routes
├── data          event, category and tag repositories
├── mapper        entity to DTO conversion
├── models        JPA entities, form objects and DTOs
├── repository    user and role repositories
└── service       user and role logic
```

## Deployment

The [`Dockerfile`](Dockerfile) builds and runs the application. The host must provide `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`. `PORT` is optional and defaults to `8080`.
