# Aurelia Pavilions — Marriage Hall Booking Management System

Full-stack **Marriage Hall Booking Management System** built strictly to the mini-project specification:

- **Frontend**: Semantic **HTML5**, **Bootstrap 5.3** (CSS/JS), and **Vanilla JavaScript (`fetch()` + `URLSearchParams`)** inside `src/main/resources/static/` (`index.html`, `css/style.css`, `js/aurelia-app.js`, `images/*`)
- **Backend**: **Java 17 + Spring Boot 3.4** 4-layer REST architecture:
  1. **Presentation Layer (`@RestController`, `@RestControllerAdvice`)**: `MarriageHallController`, `HallController`, `GlobalExceptionHandler`
  2. **Business Logic Layer (`@Service`)**: `MarriageHallService`, `MarriageHallServiceImpl`
  3. **Persistence Layer (`@Repository` / `@Entity`)**: `MarriageHallRepository extends JpaRepository<MarriageHallBooking, Integer>`, `HallRepository`, `MarriageHallBooking`, `Hall`
  4. **Database Layer (MySQL)**: `MarriageHallBookings` & `Halls` tables via `schema.sql` and Spring Data JPA

---

## Project Structure

```text
├── pom.xml
├── src/main/
│   ├── java/com/aurelia/hallbooking/
│   │   ├── MarriageHallApplication.java
│   │   ├── config/DataInitializer.java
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
- **Client & Server Validation**: Enforces non-blank `customerName` and `hallName`, valid phone/email format, strictly future `eventDate`, `hallCapacity > 50` (and within venue cap), `expectedGuests >= 20` (`<= hallCapacity`), `rentAmount > 0`, and `advancePaid` within `[0, totalAmount]`.
- **Double-Booking Conflict Prevention**: Validates active reservations on the same hall and date for overlapping time slots (`FULL_DAY`, `MORNING`, `EVENING`) and returns HTTP `409 Conflict` with conflict details.
- **Pricing & GST Engine**: Automatically computes catering cost (`expectedGuests × perGuestRate`), decor tier cost, 18% GST, total payable, and remaining balance due.
