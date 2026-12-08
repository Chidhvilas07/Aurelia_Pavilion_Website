package com.aurelia.hallbooking.service;

import com.aurelia.hallbooking.dto.*;
import com.aurelia.hallbooking.dto.ConflictCheckResponseDTO.ConflictInfoDTO;
import com.aurelia.hallbooking.entity.Hall;
import com.aurelia.hallbooking.entity.MarriageHallBooking;
import com.aurelia.hallbooking.exception.BookingConflictException;
import com.aurelia.hallbooking.exception.ResourceNotFoundException;
import com.aurelia.hallbooking.exception.ValidationException;
import com.aurelia.hallbooking.repository.HallRepository;
import com.aurelia.hallbooking.repository.MarriageHallRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
@Transactional
public class MarriageHallServiceImpl implements MarriageHallService {

    private static final BigDecimal GST_RATE = new BigDecimal("0.18");
    private static final Set<String> VALID_STATUSES = Set.of("CONFIRMED", "PENDING", "CANCELLED");
    private static final Set<String> VALID_SLOTS = Set.of("FULL_DAY", "MORNING", "EVENING");
    private static final Map<String, Integer> CATERING_RATES = Map.of(
            "NONE", 0,
            "ROYAL_VEG", 950,
            "GRAND_FEAST", 1450,
            "BESPOKE_BANQUET", 2100
    );
    private static final Map<String, Integer> DECOR_COSTS = Map.of(
            "CLASSIC", 25000,
            "HERITAGE_MANDAP", 65000,
            "BESPOKE_ROYAL", 135000
    );

    private final MarriageHallRepository bookingRepository;
    private final HallRepository hallRepository;
    private final ObjectMapper objectMapper;

    public MarriageHallServiceImpl(
            MarriageHallRepository bookingRepository,
            HallRepository hallRepository,
            ObjectMapper objectMapper) {
        this.bookingRepository = bookingRepository;
        this.hallRepository = hallRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public List<HallDTO> getAllHalls() {
        return hallRepository.findAllByOrderByMaxCapacityDesc().stream()
                .map(this::toHallDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<HallBookingDTO> getAllBookings() {
        return bookingRepository.findAllByOrderByEventDateAscBookingIdDesc().stream()
                .map(this::toBookingDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public HallBookingDTO getBookingById(Integer bookingId) {
        MarriageHallBooking entity = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking #" + bookingId + " not found."));
        return toBookingDTO(entity);
    }

    @Override
    public HallBookingDTO createBooking(HallBookingDTO dto) {
        MarriageHallBooking entity = new MarriageHallBooking();
        validateAndPopulate(entity, dto, false);

        if (!"CANCELLED".equals(entity.getBookingStatus())) {
            ConflictInfoDTO conflict = findSlotConflict(
                    entity.getHallName(), entity.getEventDate(), entity.getTimeSlot(), null);
            if (conflict != null) {
                throw new BookingConflictException(
                        String.format("Double-booking conflict: \"%s\" already has %s (%s, %s) on %s.",
                                conflict.getHallName(), conflict.getBookingRef(),
                                conflict.getCustomerName(), conflict.getTimeSlot(), conflict.getEventDate()),
                        conflict);
            }
        }

        String nowIso = Instant.now().toString();
        entity.setCreatedAt(nowIso);
        entity.setUpdatedAt(nowIso);
        entity.setBookingRef("AUR-" + LocalDate.now().getYear() + "-" + (1000 + bookingRepository.count() + 1));

        MarriageHallBooking saved = bookingRepository.save(entity);
        saved.setBookingRef("AUR-" + LocalDate.now().getYear() + "-" + (1000 + saved.getBookingId()));
        saved = bookingRepository.save(saved);
        return toBookingDTO(saved);
    }

    @Override
    public HallBookingDTO updateBooking(Integer bookingId, HallBookingDTO dto) {
        MarriageHallBooking existing = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking #" + bookingId + " not found."));

        validateAndPopulate(existing, dto, true);

        if (!"CANCELLED".equals(existing.getBookingStatus())) {
            ConflictInfoDTO conflict = findSlotConflict(
                    existing.getHallName(), existing.getEventDate(), existing.getTimeSlot(), bookingId);
            if (conflict != null) {
                throw new BookingConflictException(
                        String.format("Double-booking conflict: \"%s\" already has %s (%s, %s) on %s.",
                                conflict.getHallName(), conflict.getBookingRef(),
                                conflict.getCustomerName(), conflict.getTimeSlot(), conflict.getEventDate()),
                        conflict);
            }
        }

        existing.setUpdatedAt(Instant.now().toString());
        return toBookingDTO(bookingRepository.save(existing));
    }

    @Override
    public void deleteBooking(Integer bookingId) {
        if (!bookingRepository.existsById(bookingId)) {
            throw new ResourceNotFoundException("Booking #" + bookingId + " not found.");
        }
        bookingRepository.deleteById(bookingId);
    }

    @Override
    public HallBookingDTO recordPayment(Integer bookingId, PaymentRequestDTO paymentRequest) {
        MarriageHallBooking existing = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking #" + bookingId + " not found."));

        if ("CANCELLED".equals(existing.getBookingStatus())) {
            throw new ValidationException("Cannot record payment for a cancelled booking.");
        }

        BigDecimal amount = paymentRequest.getAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Payment amount must be greater than 0.");
        }

        BigDecimal total = existing.getTotalAmount() != null ? existing.getTotalAmount()
                : (existing.getRentAmount() != null ? existing.getRentAmount() : BigDecimal.ZERO);
        BigDecimal currentAdvance = existing.getAdvancePaid() != null ? existing.getAdvancePaid() : BigDecimal.ZERO;
        BigDecimal currentBalance = existing.getBalanceDue() != null ? existing.getBalanceDue()
                : total.subtract(currentAdvance).max(BigDecimal.ZERO);

        if (amount.compareTo(currentBalance) > 0) {
            throw new ValidationException("Payment amount exceeds remaining balance due.");
        }

        BigDecimal newAdvance = currentAdvance.add(amount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal newBalance = total.subtract(newAdvance).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        existing.setTotalAmount(total.setScale(2, RoundingMode.HALF_UP));
        existing.setAdvancePaid(newAdvance);
        existing.setBalanceDue(newBalance);
        existing.setUpdatedAt(Instant.now().toString());
        return toBookingDTO(bookingRepository.save(existing));
    }

    @Override
    @Transactional(readOnly = true)
    public List<HallBookingDTO> getReportByDateRange(LocalDate start, LocalDate end) {
        if (start == null || end == null) {
            throw new ValidationException("Both start and end dates are required.");
        }
        if (start.isAfter(end)) {
            throw new ValidationException("Start date cannot be later than end date.");
        }
        return bookingRepository.findByEventDateBetween(start, end).stream()
                .map(this::toBookingDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<HallBookingDTO> getReportByMinCapacity(Integer minCapacity) {
        if (minCapacity == null || minCapacity < 1) {
            throw new ValidationException("minCapacity must be a positive integer.");
        }
        return bookingRepository.findByHallCapacityGreaterThanEqual(minCapacity).stream()
                .map(this::toBookingDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<HallBookingDTO> getReportByStatus(String status) {
        if (status == null || !VALID_STATUSES.contains(status.trim().toUpperCase())) {
            throw new ValidationException("Status must be CONFIRMED, PENDING, or CANCELLED.");
        }
        return bookingRepository.findByBookingStatusIgnoreCase(status.trim()).stream()
                .map(this::toBookingDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ConflictCheckResponseDTO checkConflict(String hallName, LocalDate eventDate, String timeSlot, Integer excludeId) {
        String normalizedSlot = normalizeSlot(timeSlot);
        ConflictInfoDTO conflict = findSlotConflict(hallName, eventDate, normalizedSlot, excludeId);
        return new ConflictCheckResponseDTO(conflict == null, conflict);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HallBookingDTO> getMonthlyAvailability(String month, String hallName) {
        YearMonth ym;
        try {
            ym = YearMonth.parse(month);
        } catch (Exception e) {
            throw new ValidationException("Query parameter 'month' must be in YYYY-MM format.");
        }
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        List<MarriageHallBooking> rows = (hallName != null && !hallName.isBlank() && !"ALL".equalsIgnoreCase(hallName.trim()))
                ? bookingRepository.findByEventDateBetweenAndHallNameIgnoreCaseAndBookingStatusNotOrderByEventDateAsc(
                        start, end, hallName.trim(), "CANCELLED")
                : bookingRepository.findByEventDateBetweenAndBookingStatusNotOrderByEventDateAsc(
                        start, end, "CANCELLED");

        return rows.stream().map(this::toBookingDTO).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public AnalyticsSummaryDTO getAnalyticsSummary() {
        List<MarriageHallBooking> all = bookingRepository.findAll();
        LocalDate today = LocalDate.now();
        LocalDate in30Days = today.plusDays(30);

        long confirmed = 0, pending = 0, cancelled = 0, upcoming = 0;
        BigDecimal confirmedRev = BigDecimal.ZERO;
        BigDecimal receivables = BigDecimal.ZERO;
        BigDecimal advances = BigDecimal.ZERO;
        long totalCap = 0;

        for (MarriageHallBooking b : all) {
            totalCap += (b.getHallCapacity() != null ? b.getHallCapacity() : 0);
            BigDecimal rowTotal = b.getTotalAmount() != null ? b.getTotalAmount()
                    : (b.getRentAmount() != null ? b.getRentAmount() : BigDecimal.ZERO);
            BigDecimal rowAdvance = b.getAdvancePaid() != null ? b.getAdvancePaid() : BigDecimal.ZERO;
            BigDecimal rowBalance = b.getBalanceDue() != null ? b.getBalanceDue()
                    : rowTotal.subtract(rowAdvance).max(BigDecimal.ZERO);

            if ("CONFIRMED".equalsIgnoreCase(b.getBookingStatus())) {
                confirmed++;
                confirmedRev = confirmedRev.add(rowTotal);
                receivables = receivables.add(rowBalance);
                advances = advances.add(rowAdvance);
            } else if ("PENDING".equalsIgnoreCase(b.getBookingStatus())) {
                pending++;
                receivables = receivables.add(rowBalance);
                advances = advances.add(rowAdvance);
            } else {
                cancelled++;
            }

            if (!"CANCELLED".equalsIgnoreCase(b.getBookingStatus())
                    && b.getEventDate() != null
                    && !b.getEventDate().isBefore(today)
                    && !b.getEventDate().isAfter(in30Days)) {
                upcoming++;
            }
        }

        AnalyticsSummaryDTO summary = new AnalyticsSummaryDTO();
        summary.setTotalBookings(all.size());
        summary.setConfirmedCount(confirmed);
        summary.setPendingCount(pending);
        summary.setCancelledCount(cancelled);
        summary.setConfirmedRevenue(confirmedRev);
        summary.setPendingReceivables(receivables);
        summary.setCollectedAdvances(advances);
        summary.setAverageCapacity(all.isEmpty() ? 0 : (int) Math.round((double) totalCap / all.size()));
        summary.setUpcomingWithin30Days(upcoming);
        return summary;
    }

    private void validateAndPopulate(MarriageHallBooking entity, HallBookingDTO dto, boolean allowPastForCancelled) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();

        String rawCustomerName = dto.getCustomerName() != null ? dto.getCustomerName() : "";
        String customerName = rawCustomerName.trim();
        if (customerName.isEmpty()) {
            fieldErrors.put("customerName", "Customer name is required.");
        } else if (Character.isWhitespace(rawCustomerName.charAt(0))) {
            fieldErrors.put("customerName", "Customer name cannot start with a space.");
        } else if (customerName.startsWith("&")) {
            fieldErrors.put("customerName", "Customer name cannot start with '&'.");
        } else if (customerName.length() < 2 || customerName.length() > 100) {
            fieldErrors.put("customerName", "Customer name must be between 2 and 100 characters.");
        } else if (customerName.contains(".")) {
            fieldErrors.put("customerName", "Customer name cannot contain dots (.).");
        } else if (customerName.chars().anyMatch(Character::isDigit)) {
            fieldErrors.put("customerName", "Customer name cannot contain numbers.");
        } else if (!isValidNameCharacters(customerName)) {
            fieldErrors.put("customerName", "Only letters, spaces, and '&' (not at start) are allowed.");
        }

        String customerPhone = dto.getCustomerPhone() != null ? dto.getCustomerPhone().trim() : "";
        if (!customerPhone.matches("^[0-9]{10}$")) {
            fieldErrors.put("customerPhone", "Enter a valid 10-digit mobile number (digits only).");
        }

        String hallName = dto.getHallName() != null ? dto.getHallName().trim() : "";
        if (hallName.length() < 2 || hallName.length() > 100) {
            fieldErrors.put("hallName", "Hall name must be between 2 and 100 characters.");
        }

        String status = dto.getBookingStatus() != null ? dto.getBookingStatus().trim().toUpperCase() : "CONFIRMED";
        if (!VALID_STATUSES.contains(status)) {
            fieldErrors.put("bookingStatus", "Booking status must be CONFIRMED, PENDING, or CANCELLED.");
        }

        LocalDate eventDate = dto.getEventDate();
        if (eventDate == null) {
            fieldErrors.put("eventDate", "Event date is required.");
        } else if (!(allowPastForCancelled && "CANCELLED".equals(status)) && !eventDate.isAfter(LocalDate.now())) {
            fieldErrors.put("eventDate", "Event date must be a future date after " + LocalDate.now() + ".");
        }

        Optional<Hall> matchedHall = hallName.isEmpty() ? Optional.empty() : hallRepository.findByNameIgnoreCase(hallName);
        Integer capacity = dto.getHallCapacity();
        if (capacity == null || capacity <= 50 || capacity > 5000) {
            fieldErrors.put("hallCapacity", "Hall capacity must be greater than 50.");
        } else if (matchedHall.isPresent() && capacity > matchedHall.get().getMaxCapacity()) {
            fieldErrors.put("hallCapacity", "Selected venue supports maximum " + matchedHall.get().getMaxCapacity() + " guests.");
        }

        Integer expectedGuests = dto.getExpectedGuests() != null ? dto.getExpectedGuests() : capacity;
        if (expectedGuests == null || expectedGuests < 20) {
            fieldErrors.put("expectedGuests", "Expected guests must be at least 20.");
        } else if (capacity != null && expectedGuests > capacity) {
            fieldErrors.put("expectedGuests", "Expected guests cannot exceed hall capacity.");
        }

        BigDecimal rent = dto.getRentAmount();
        if (rent == null || rent.compareTo(BigDecimal.ZERO) <= 0) {
            fieldErrors.put("rentAmount", "Rent amount must be greater than 0.");
        }

        String timeSlot = normalizeSlot(dto.getTimeSlot());
        String catering = dto.getCateringPackage() != null ? dto.getCateringPackage().trim().toUpperCase() : "NONE";
        if (!CATERING_RATES.containsKey(catering)) {
            fieldErrors.put("cateringPackage", "Invalid catering package.");
            catering = "NONE";
        }
        String decor = dto.getDecorTier() != null ? dto.getDecorTier().trim().toUpperCase() : "CLASSIC";
        if (!DECOR_COSTS.containsKey(decor)) {
            fieldErrors.put("decorTier", "Invalid decor tier.");
            decor = "CLASSIC";
        }

        BigDecimal safeRent = rent != null ? rent.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        int guestsForPricing = expectedGuests != null ? Math.max(0, expectedGuests) : 0;
        BigDecimal cateringCost = BigDecimal.valueOf((long) guestsForPricing * CATERING_RATES.get(catering)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal decorCost = BigDecimal.valueOf(DECOR_COSTS.get(decor)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal subtotal = safeRent.add(cateringCost).add(decorCost);
        BigDecimal gst = subtotal.multiply(GST_RATE).setScale(0, RoundingMode.HALF_UP).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(gst).setScale(0, RoundingMode.HALF_UP).setScale(2, RoundingMode.HALF_UP);

        BigDecimal advance = dto.getAdvancePaid() != null ? dto.getAdvancePaid().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        if (advance.compareTo(BigDecimal.ZERO) < 0) {
            fieldErrors.put("advancePaid", "Advance paid cannot be negative.");
        } else if (total.compareTo(BigDecimal.ZERO) > 0 && advance.compareTo(total) > 0) {
            fieldErrors.put("advancePaid", "Advance paid cannot exceed total amount (" + total + ").");
        }

        if (!fieldErrors.isEmpty()) {
            throw new ValidationException(fieldErrors.values().iterator().next(), fieldErrors);
        }

        entity.setCustomerName(customerName);
        entity.setCustomerPhone(customerPhone);
        entity.setCustomerEmail(dto.getCustomerEmail() != null && !dto.getCustomerEmail().isBlank()
                ? dto.getCustomerEmail().trim() : "bookings@aureliapavilions.com");
        entity.setHallName(hallName);
        entity.setEventType(dto.getEventType() != null && !dto.getEventType().isBlank()
                ? dto.getEventType().trim() : "Wedding");
        entity.setEventDate(eventDate);
        entity.setTimeSlot(timeSlot);
        entity.setHallCapacity(capacity);
        entity.setExpectedGuests(expectedGuests);
        entity.setRentAmount(safeRent);
        entity.setCateringPackage(catering);
        entity.setDecorTier(decor);
        entity.setCateringCost(cateringCost);
        entity.setDecorCost(decorCost);
        entity.setGstAmount(gst);
        entity.setTotalAmount(total);
        entity.setAdvancePaid(advance);
        entity.setBalanceDue(total.subtract(advance).max(BigDecimal.ZERO));
        entity.setBookingStatus(status);
        entity.setSpecialRequests(dto.getSpecialRequests() != null ? dto.getSpecialRequests().trim() : "");
    }

    private ConflictInfoDTO findSlotConflict(String hallName, LocalDate eventDate, String requestedSlot, Integer excludeId) {
        if (hallName == null || eventDate == null) return null;
        List<MarriageHallBooking> candidates = bookingRepository
                .findByHallNameIgnoreCaseAndEventDateAndBookingStatusNot(hallName.trim(), eventDate, "CANCELLED");

        for (MarriageHallBooking b : candidates) {
            if (excludeId != null && Objects.equals(b.getBookingId(), excludeId)) {
                continue;
            }
            if (slotsOverlap(requestedSlot, normalizeSlot(b.getTimeSlot()))) {
                ConflictInfoDTO info = new ConflictInfoDTO();
                info.setBookingId(b.getBookingId());
                info.setBookingRef(b.getBookingRef() != null ? b.getBookingRef() : "BK-" + b.getBookingId());
                info.setCustomerName(b.getCustomerName());
                info.setHallName(b.getHallName());
                info.setEventDate(b.getEventDate().toString());
                info.setTimeSlot(normalizeSlot(b.getTimeSlot()));
                info.setBookingStatus(b.getBookingStatus());
                return info;
            }
        }
        return null;
    }

    private boolean isValidNameCharacters(String name) {
        return name.codePoints().allMatch(cp ->
                Character.isLetter(cp) || cp == ' ' || cp == '&'
        );
    }

    private boolean slotsOverlap(String a, String b) {
        return "FULL_DAY".equals(a) || "FULL_DAY".equals(b) || a.equalsIgnoreCase(b);
    }

    private String normalizeSlot(String slot) {
        if (slot == null) return "FULL_DAY";
        String up = slot.trim().toUpperCase();
        return VALID_SLOTS.contains(up) ? up : "FULL_DAY";
    }

    private HallDTO toHallDTO(Hall h) {
        HallDTO dto = new HallDTO();
        dto.setId(h.getId());
        dto.setName(h.getName());
        dto.setSlug(h.getSlug());
        dto.setCategory(h.getCategory());
        dto.setMaxCapacity(h.getMaxCapacity());
        dto.setBaseRent(h.getBaseRent());
        dto.setLocation(h.getLocation());
        dto.setParkingSpaces(h.getParkingSpaces());
        dto.setBridalSuites(h.getBridalSuites());
        dto.setAirConditioned(h.getAirConditioned());
        dto.setImageUrl(h.getImageUrl());
        dto.setDescription(h.getDescription());
        try {
            dto.setAmenities(objectMapper.readValue(h.getAmenitiesJson(), new TypeReference<>() {}));
        } catch (Exception e) {
            dto.setAmenities(List.of());
        }
        return dto;
    }

    private HallBookingDTO toBookingDTO(MarriageHallBooking b) {
        BigDecimal rent = b.getRentAmount() != null ? b.getRentAmount() : BigDecimal.ZERO;
        BigDecimal catCost = b.getCateringCost() != null ? b.getCateringCost() : BigDecimal.ZERO;
        BigDecimal decCost = b.getDecorCost() != null ? b.getDecorCost() : BigDecimal.ZERO;
        BigDecimal gst = b.getGstAmount() != null ? b.getGstAmount() : BigDecimal.ZERO;
        BigDecimal total = b.getTotalAmount() != null ? b.getTotalAmount() : rent.add(catCost).add(decCost).add(gst);
        BigDecimal advance = b.getAdvancePaid() != null ? b.getAdvancePaid() : BigDecimal.ZERO;
        BigDecimal balance = b.getBalanceDue() != null ? b.getBalanceDue() : total.subtract(advance).max(BigDecimal.ZERO);

        HallBookingDTO dto = new HallBookingDTO();
        dto.setBookingId(b.getBookingId());
        dto.setBookingRef(b.getBookingRef() != null ? b.getBookingRef() : "AUR-" + b.getBookingId());
        dto.setCustomerName(b.getCustomerName());
        dto.setCustomerPhone(b.getCustomerPhone() != null ? b.getCustomerPhone() : "9800000000");
        dto.setCustomerEmail(b.getCustomerEmail() != null ? b.getCustomerEmail() : "bookings@aureliapavilions.com");
        dto.setHallName(b.getHallName());
        dto.setEventType(b.getEventType() != null ? b.getEventType() : "Wedding");
        dto.setEventDate(b.getEventDate());
        dto.setTimeSlot(normalizeSlot(b.getTimeSlot()));
        dto.setHallCapacity(b.getHallCapacity());
        dto.setExpectedGuests(b.getExpectedGuests() != null && b.getExpectedGuests() > 0 ? b.getExpectedGuests() : b.getHallCapacity());
        dto.setRentAmount(rent);
        dto.setCateringPackage(b.getCateringPackage() != null ? b.getCateringPackage() : "NONE");
        dto.setDecorTier(b.getDecorTier() != null ? b.getDecorTier() : "CLASSIC");
        dto.setCateringCost(catCost);
        dto.setDecorCost(decCost);
        dto.setGstAmount(gst);
        dto.setTotalAmount(total);
        dto.setAdvancePaid(advance);
        dto.setBalanceDue(balance);
        dto.setBookingStatus(b.getBookingStatus());
        dto.setSpecialRequests(b.getSpecialRequests() != null ? b.getSpecialRequests() : "");
        dto.setCreatedAt(b.getCreatedAt());
        dto.setUpdatedAt(b.getUpdatedAt());
        return dto;
    }
}
