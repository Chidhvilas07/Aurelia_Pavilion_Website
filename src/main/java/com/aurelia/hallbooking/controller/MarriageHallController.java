package com.aurelia.hallbooking.controller;

import com.aurelia.hallbooking.dto.*;
import com.aurelia.hallbooking.service.MarriageHallService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/hall-bookings")
public class MarriageHallController {

    private final MarriageHallService marriageHallService;

    public MarriageHallController(MarriageHallService marriageHallService) {
        this.marriageHallService = marriageHallService;
    }

    @PostMapping
    public ResponseEntity<HallBookingDTO> createBooking(@Valid @RequestBody HallBookingDTO bookingDTO) {
        HallBookingDTO created = marriageHallService.createBooking(bookingDTO);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<HallBookingDTO>> getAllBookings() {
        return ResponseEntity.ok(marriageHallService.getAllBookings());
    }

    @GetMapping("/{id}")
    public ResponseEntity<HallBookingDTO> getBookingById(@PathVariable Integer id) {
        return ResponseEntity.ok(marriageHallService.getBookingById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<HallBookingDTO> updateBooking(
            @PathVariable Integer id,
            @Valid @RequestBody HallBookingDTO bookingDTO) {
        return ResponseEntity.ok(marriageHallService.updateBooking(id, bookingDTO));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBooking(@PathVariable Integer id) {
        marriageHallService.deleteBooking(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/payment")
    public ResponseEntity<HallBookingDTO> recordPayment(
            @PathVariable Integer id,
            @Valid @RequestBody PaymentRequestDTO paymentRequest) {
        return ResponseEntity.ok(marriageHallService.recordPayment(id, paymentRequest));
    }

    @GetMapping("/reports/dates")
    public ResponseEntity<List<HallBookingDTO>> reportByDates(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return ResponseEntity.ok(marriageHallService.getReportByDateRange(start, end));
    }

    @GetMapping("/reports/capacity")
    public ResponseEntity<List<HallBookingDTO>> reportByCapacity(@RequestParam Integer minCapacity) {
        return ResponseEntity.ok(marriageHallService.getReportByMinCapacity(minCapacity));
    }

    @GetMapping("/reports/status")
    public ResponseEntity<List<HallBookingDTO>> reportByStatus(@RequestParam String status) {
        return ResponseEntity.ok(marriageHallService.getReportByStatus(status));
    }

    @GetMapping("/check-conflict")
    public ResponseEntity<ConflictCheckResponseDTO> checkConflict(
            @RequestParam String hallName,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate eventDate,
            @RequestParam(defaultValue = "FULL_DAY") String timeSlot,
            @RequestParam(required = false) Integer excludeId) {
        return ResponseEntity.ok(marriageHallService.checkConflict(hallName, eventDate, timeSlot, excludeId));
    }

    @GetMapping("/availability")
    public ResponseEntity<List<HallBookingDTO>> getMonthlyAvailability(
            @RequestParam String month,
            @RequestParam(required = false) String hallName) {
        return ResponseEntity.ok(marriageHallService.getMonthlyAvailability(month, hallName));
    }

    @GetMapping("/analytics/summary")
    public ResponseEntity<AnalyticsSummaryDTO> getAnalyticsSummary() {
        return ResponseEntity.ok(marriageHallService.getAnalyticsSummary());
    }
}
