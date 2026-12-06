package com.aurelia.hallbooking.dto;

public class ConflictCheckResponseDTO {
    private boolean available;
    private ConflictInfoDTO conflict;

    public ConflictCheckResponseDTO(boolean available, ConflictInfoDTO conflict) {
        this.available = available;
        this.conflict = conflict;
    }

    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }

    public ConflictInfoDTO getConflict() { return conflict; }
    public void setConflict(ConflictInfoDTO conflict) { this.conflict = conflict; }

    public static class ConflictInfoDTO {
        private Integer bookingId;
        private String bookingRef;
        private String customerName;
        private String hallName;
        private String eventDate;
        private String timeSlot;
        private String bookingStatus;

        public Integer getBookingId() { return bookingId; }
        public void setBookingId(Integer bookingId) { this.bookingId = bookingId; }

        public String getBookingRef() { return bookingRef; }
        public void setBookingRef(String bookingRef) { this.bookingRef = bookingRef; }

        public String getCustomerName() { return customerName; }
        public void setCustomerName(String customerName) { this.customerName = customerName; }

        public String getHallName() { return hallName; }
        public void setHallName(String hallName) { this.hallName = hallName; }

        public String getEventDate() { return eventDate; }
        public void setEventDate(String eventDate) { this.eventDate = eventDate; }

        public String getTimeSlot() { return timeSlot; }
        public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }

        public String getBookingStatus() { return bookingStatus; }
        public void setBookingStatus(String bookingStatus) { this.bookingStatus = bookingStatus; }
    }
}
