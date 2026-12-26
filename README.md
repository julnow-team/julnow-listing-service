# julnow-listing-service
JulNow listing microservice: category, listing, review, wishlist

Port 8082, database `julnow_listing` (Postgres on localhost:5433, see julnow-infra).

## Modules

- `category`: Rental, Stay, Travel and their sub types
- `listing`: listings and their photos (`/api/listings/{id}/photos`), the owner's own listings (`/api/listings/mine`) and the admin review (`/api/admin/listings`)
- `review`: reviews and ratings on a listing
- `wishlist`: saved listings of a tenant or owner (`/api/listings/wishlist`)

## Folders

Same layout as auth-service, one sub folder per module:

```
com.julnow.listing
├── controller/
├── service/service/       interfaces
├── service/serviceImpl/
├── mapper/<module>/       SQL in resources/mybatis/<module>/XxxMapper.xml
├── model/<module>/
├── model/dto/request/<module>/<feature>/
├── model/dto/response/<module>/<feature>/
├── common/
└── config/
```

## Run

Start the database first (`docker compose up -d postgres` in julnow-infra), then:

```powershell
.\gradlew.bat bootRun
```

Checks:

- Health: http://localhost:8082/actuator/health shows `UP`
- Swagger: http://localhost:8082/swagger-ui/index.html

`bootRun` uses the `dev` profile. On an empty database it adds demo listings (`config/ListingSeeder`).
It also adds two listings with flags for the admin review and five live listings of the second demo owner (1002, to show the
plan limit), each only when its title is not there yet.

Approving, creating and resubmitting a listing asks auth-service for the owner's plan. Without auth-service they answer 503.

## Settings (all optional in dev)

| Variable | Default |
|---|---|
| `DB_HOST` | `localhost` |
| `DB_PORT` | `5433` |
| `DB_USERNAME` | `julnow` |
| `DB_PASSWORD` | `julnow_dev_password` |
| `PHOTOS_DIR` | `./uploads` |
| `AUTH_SERVICE_URL` | `http://localhost:8081` |
| `INTERNAL_API_SECRET` | none, only the `dev` profile has one (`bootRun` uses it) |

`INTERNAL_API_SECRET` is the shared secret for `/internal/**` (header `X-Internal-Secret`, at least 32 bytes). auth-service and booking-service need the same text.
Without it and without the `dev` profile the service does not start.

## Photos

Uploaded photos are files in `PHOTOS_DIR`, the database has only their link. The folder is not in Git.

Set `PHOTOS_DIR` to a full path, for example `D:\julnow\photos` (how: `julnow-infra/docs/SETUP.md` A4). The default `./uploads`
depends on where the service is started, so IntelliJ and `bootRun` can use two different folders.

Back up this folder together with the database, and copy both to move the data to another laptop.

## Database changes

`V1__init.sql` is only a placeholder. Add tables as `V2__...sql` and later. Never edit a migration after it is merged.
