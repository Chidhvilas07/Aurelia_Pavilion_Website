package com.aurelia.hallbooking.repository;

import com.aurelia.hallbooking.entity.MarriageHallBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface MarriageHallRepository extends JpaRepository<MarriageHallBooking, Integer> {

    List<MarriageHallBooking> findAllByOrderByEventDateAscBookingIdDesc();

    List<MarriageHallBooking> findByEventDateBetween(LocalDate start, LocalDate end);

    List<MarriageHallBooking> findByHallCapacityGreaterThanEqual(Integer capacity);

    List<MarriageHallBooking> findByBookingStatusIgnoreCase(String status);

    List<MarriageHallBooking> findByHallNameIgnoreCaseAndEventDateAndBookingStatusNot(
            String hallName, LocalDate eventDate, String bookingStatus);

    List<MarriageHallBooking> findByEventDateBetweenAndBookingStatusNotOrderByEventDateAsc(
            LocalDate start, LocalDate end, String bookingStatus);

    List<MarriageHallBooking> findByEventDateBetweenAndHallNameIgnoreCaseAndBookingStatusNotOrderByEventDateAsc(
            LocalDate start, LocalDate end, String hallName, String bookingStatus);
}
