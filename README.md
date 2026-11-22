# Smart Recipe & Meal Planning Assistant

Year Project 1 – FIT BUT, 2026/2027
Supervisor: Ing. Vladimír Bartík, Ph.D.

A web application that suggests recipes and meal plans based on the user's dietary goals.
Nutritional values are calculated in Java from official data (USDA FoodData Central, Open Food Facts);
a language model with RAG is added in the summer semester.

## Project structure

| Folder | Content |
|---|---|
| `backend/` | Spring Boot application (Java 21) |
| `frontend/` | Angular + Bootstrap (later) |
| `docs/` | Proposal and database diagrams |
| `compose.yaml` | Local PostgreSQL 17 + pgvector database |

## Running locally

Requirements: Java 21, Docker Desktop.

1. Start the database (from the project root):
   ```
   docker compose up -d
   ```
2. Start the application:
   ```
   cd backend
   mvnw.cmd spring-boot:run
   ```
3. Open http://localhost:8081/api/status

The app runs on port **8081** because 8080 is used by the local Oracle database.

Stop the database with `docker compose down` (the data is kept).
