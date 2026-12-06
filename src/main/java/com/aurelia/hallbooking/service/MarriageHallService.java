package com.aurelia.hallbooking.service;

import com.aurelia.hallbooking.dto.*;
import java.time.LocalDate;
import java.util.List;

public interface MarriageHallService {

    List<HallDTO> getAllHalls();

    List<HallBookingDTO> getAllBookings();

    HallBookingDTO getBookingById(Integer bookingId);

    HallBookingDTO createBooking(HallBookingDTO dto);

    HallBookingDTO updateBooking(Integer bookingId, HallBookingDTO dto);

    void deleteBooking(Integer bookingId);

    HallBookingDTO recordPayment(Integer bookingId, PaymentRequestDTO paymentRequest);

    List<HallBookingDTO> getReportByDateRange(LocalDate start, LocalDate end);

    List<HallBookingDTO> getReportByMinCapacity(Integer minCapacity);

    List<HallBookingDTO> getReportByStatus(String status);

    ConflictCheckResponseDTO checkConflict(String hallName, LocalDate eventDate, String timeSlot, Integer excludeId);

    List<HallBookingDTO> getMonthlyAvailability(String month, String hallName);

    AnalyticsSummaryDTO getAnalyticsSummary();
}
