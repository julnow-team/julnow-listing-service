# julnow-listing-service
JulNow listing microservice: category, listing, photo, review, wishlist

Port 8082, database `julnow_listing` (Postgres on localhost:5433, see julnow-infra).

## Run

Start the database first (`docker compose up -d postgres` in julnow-infra), then:

```powershell
.\gradlew.bat bootRun
```

Checks:

- Health: http://localhost:8082/actuator/health shows `UP`
- Swagger: http://localhost:8082/swagger-ui/index.html

## Settings (all optional in dev)

| Variable | Default |
|---|---|
| `DB_HOST` | `localhost` |
| `DB_PORT` | `5433` |
| `DB_USERNAME` | `julnow` |
| `DB_PASSWORD` | `julnow_dev_password` |

## Database changes

`V1__init.sql` is only a placeholder. Add tables as `V2__...sql` and later. Never edit a migration after it is merged.
