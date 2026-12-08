# Aurelia Pavilions — Marriage Hall Booking Management System

Full-stack **Marriage Hall Booking Management System** built strictly to the mini-project specification:

- **Frontend**: Semantic **HTML5**, **Bootstrap 5.3** (CSS/JS), and **Vanilla JavaScript (`fetch()` + `URLSearchParams`)** inside `src/main/resources/static/` (`index.html`, `css/style.css`, `js/aurelia-app.js`, `images/*`)
- **Backend**: **Java 17 + Spring Boot 3.4** 4-layer REST architecture:
  1. **Presentation Layer (`@RestController`, `@RestControllerAdvice`)**: `MarriageHallController`, `HallController`, `GlobalExceptionHandler`
  2. **Business Logic Layer (`@Service`)**: `MarriageHallService`, `MarriageHallServiceImpl`
  3. **Persistence Layer (`@Repository` / `@Entity`)**: `MarriageHallRepository extends JpaRepository<MarriageHallBooking, Integer>`, `HallRepository`, `MarriageHallBooking`, `Hall`
  4. **Database Layer (MySQL)**: `marriage_hall_bookings` & `halls` tables via `schema.sql` and Spring Data JPA

---

## Live Deployment

- **Railway Production URL**: [https://aureliapavilionwebsite-production.up.railway.app](https://aureliapavilionwebsite-production.up.railway.app)

### Deploying on Railway
1. Connect your GitHub repository to a Railway service (uses the included `Dockerfile` for Java 17 + Maven builds, or `package.json` with Node `>=22.12.0`).
2. Attach a **Railway MySQL** database service and link `MYSQLHOST`, `MYSQLPORT`, `MYSQLDATABASE`, `MYSQLUSER`, and `MYSQLPASSWORD` (or set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`). `application.properties` automatically binds `PORT` and Railway's MySQL variables.
3. On startup, `LegacySchemaRepairPostProcessor` and `DataInitializer` automatically verify the schema and seed the 4 heritage pavilions and sample reservations if empty.

---

## Results & Application Screenshots

### 1. Landing Hero & Instant Slot Availability Checker
Check venue, target date, and session slot (`FULL_DAY`, `MORNING`, `EVENING`) in real time before opening a reservation.

![Hero and Instant Slot Availability Checker](docs/screenshots/01-hero-and-availability-check.png)

### 2. Curated Pavilions Catalog
Four seeded banquet halls (`Royal Darbar Grand Ballroom`, `Emerald Courtyard Lawn`, `Pearl Glass Conservatory`, `Saffron Sky Terrace`) stored in the database with capacities, base tariffs, bridal suites, and parking bays.

![Curated Pavilions Catalog](docs/screenshots/02-curated-pavilions.png)

### 3. Interactive Monthly Availability Matrix
Live calendar showing locked `CONFIRMED` and `PENDING` slots across halls, with one-click booking on open future dates.

![Monthly Availability Matrix](docs/screenshots/03-monthly-availability-calendar.png)

### 4. Reservations & Report Console (KPIs, SQL Reports, & Audit Ledger)
Live financial KPIs, `URLSearchParams`-powered report triggers (`/reports/dates`, `/reports/capacity`, `/reports/status`), status filter tabs, search, CSV export, and CRUD actions.

![Reservations Ledger and Report Console](docs/screenshots/04-reservations-ledger-reports.png)

### 5. Reservation Form with Input Validations & Live GST Tariff Engine
Enforces strict client & server validations (customer name cannot start with spaces/`&` or contain dots/numbers/special characters other than `&`; 10-digit mobile number only; strictly future event date; capacity `> 50`; slot conflict guard) with live 18% GST calculation.

![New Pavilion Reservation Modal and Live Tariff Estimator](docs/screenshots/05-booking-modal-validation.png)

### 6. Printable Tax Invoice & Booking Receipt
Itemized GST receipt displaying venue rental, per-guest catering, decor package, advance received, and remaining balance due.

![Printable Tax Invoice and Booking Receipt](docs/screenshots/06-tax-invoice-receipt.png)

---

## Project Structure

```text
├── Dockerfile
├── pom.xml
├── docs/screenshots/
├── src/main/
│   ├── java/com/aurelia/hallbooking/
│   │   ├── MarriageHallApplication.java
│   │   ├── config/
│   │   │   ├── DataInitializer.java
│   │   │   └── LegacySchemaRepairPostProcessor.java
│   │   ├── controller/
│   │   │   ├── HallController.java
│   │   │   └── MarriageHallController.java
│   │   ├── dto/
│   │   │   ├── AnalyticsSummaryDTO.java
│   │   │   ├── ConflictCheckResponseDTO.java
│   │   │   ├── HallBookingDTO.java
│   │   │   ├── HallDTO.java
│   │   │   └── PaymentRequestDTO.java
│   │   ├── entity/
│   │   │   ├── Hall.java
│   │   │   └── MarriageHallBooking.java
│   │   ├── exception/
│   │   │   ├── BookingConflictException.java
│   │   │   ├── GlobalExceptionHandler.java
│   │   │   ├── ResourceNotFoundException.java
│   │   │   └── ValidationException.java
│   │   ├── repository/
│   │   │   ├── HallRepository.java
│   │   │   └── MarriageHallRepository.java
│   │   └── service/
│   │       ├── MarriageHallService.java
│   │       └── MarriageHallServiceImpl.java
│   └── resources/
│       ├── application.properties
│       ├── schema.sql
│       └── static/
│           ├── index.html
│           ├── css/style.css
│           ├── js/aurelia-app.js
│           └── images/
```

---

## Running Locally with Spring Boot & MySQL

1. **Prerequisites**: Java 17+, Maven 3.8+, and MySQL 8.x running on `localhost:3306`.
2. **Configure Database Credentials** (optional — defaults to `root` / `root`):
   ```bash
   export DB_URL="jdbc:mysql://localhost:3306/marriage_hall_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
   export DB_USERNAME="root"
   export DB_PASSWORD="your_mysql_password"
   ```
3. **Start the Spring Boot Application**:
   ```bash
   mvn spring-boot:run
   ```
4. Open `http://localhost:8080` in your browser. `DataInitializer` automatically seeds the 4 banquet halls and initial sample reservations on first run.

---

## REST API Endpoints (`/api/v1/hall-bookings`)

| Operation | HTTP | Path | Query / Body | Status Codes |
| :--- | :--- | :--- | :--- | :--- |
| HallBookAdd | `POST` | `/api/v1/hall-bookings` | Body: `HallBookingDTO` | `201` / `400` / `409` |
| HallBookDisplay | `GET` | `/api/v1/hall-bookings` | — | `200` |
| HallBookGetId | `GET` | `/api/v1/hall-bookings/{id}` | Path: `id` | `200` / `404` |
| HallBookUpdate | `PUT` | `/api/v1/hall-bookings/{id}` | Path: `id`, Body: `HallBookingDTO` | `200` / `400` / `404` / `409` |
| HallBookCancel | `DELETE` | `/api/v1/hall-bookings/{id}` | Path: `id` | `204` / `404` |
| Rep: Dates | `GET` | `/api/v1/hall-bookings/reports/dates` | `?start=YYYY-MM-DD&end=YYYY-MM-DD` | `200` / `400` |
| Rep: Capacity | `GET` | `/api/v1/hall-bookings/reports/capacity` | `?minCapacity=N` | `200` / `400` |
| Rep: Status | `GET` | `/api/v1/hall-bookings/reports/status` | `?status=CONFIRMED\|PENDING\|CANCELLED` | `200` / `400` |
| Check Conflict | `GET` | `/api/v1/hall-bookings/check-conflict` | `?hallName=&eventDate=&timeSlot=` | `200` / `400` |
| Monthly Schedule | `GET` | `/api/v1/hall-bookings/availability` | `?month=YYYY-MM&hallName=` | `200` / `400` |
| Record Payment | `PATCH` | `/api/v1/hall-bookings/{id}/payment` | `{ "amount": 50000 }` | `200` / `400` / `404` |
| Analytics Summary | `GET` | `/api/v1/hall-bookings/analytics/summary` | — | `200` |
| Venue Catalog | `GET` | `/api/v1/halls` | — | `200` |

## Implemented Validations & Business Rules
- **Client & Server Validation**: Enforces customer name rules (starts with a letter, no leading spaces or `&`, no dots, no numbers, no special characters except `&`), strictly 10-digit mobile number, valid email format, strictly future `eventDate`, `hallCapacity > 50` (and within venue cap), `expectedGuests >= 20` (`<= hallCapacity`), `rentAmount > 0`, and `advancePaid` within `[0, totalAmount]`.
- **Double-Booking Conflict Prevention**: Validates active reservations on the same hall and date for overlapping time slots (`FULL_DAY`, `MORNING`, `EVENING`) and returns HTTP `409 Conflict` with conflict details.
- **Pricing & GST Engine**: Automatically computes catering cost (`expectedGuests × perGuestRate`), decor tier cost, 18% GST, total payable, and remaining balance due.
