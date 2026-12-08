package com.aurelia.hallbooking.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public class HallBookingDTO {

    private Integer bookingId;
    private String bookingRef;

    @NotBlank(message = "Customer name is required.")
    @Size(min = 2, max = 100, message = "Customer name must be between 2 and 100 characters.")
    @Pattern(regexp = "^\\p{L}[\\p{L} &]*$", message = "Customer name must start with a letter and can only contain letters, spaces, and '&'.")
    private String customerName;

    @NotBlank(message = "10-digit mobile number is required.")
    @Pattern(regexp = "^[0-9]{10}$", message = "Enter a valid 10-digit mobile number.")
    private String customerPhone;

    @Email(message = "Enter a valid email address.")
    private String customerEmail;

    @NotBlank(message = "Hall name is required.")
    @Size(min = 2, max = 100, message = "Hall name must be between 2 and 100 characters.")
    private String hallName;

    private String eventType;

    @NotNull(message = "Event date is required.")
    private LocalDate eventDate;

    private String timeSlot;

    @NotNull(message = "Hall capacity is required.")
    @Min(value = 51, message = "Hall capacity must be greater than 50.")
    @Max(value = 5000, message = "Hall capacity cannot exceed 5000.")
    private Integer hallCapacity;

    @Min(value = 20, message = "Expected guests must be at least 20.")
    private Integer expectedGuests;

    @NotNull(message = "Rent amount is required.")
    @DecimalMin(value = "0.01", message = "Rent amount must be greater than 0.")
    private BigDecimal rentAmount;

    private String cateringPackage;
    private String decorTier;
    private BigDecimal cateringCost;
    private BigDecimal decorCost;
    private BigDecimal gstAmount;
    private BigDecimal totalAmount;

    @DecimalMin(value = "0.00", message = "Advance paid must be 0 or greater.")
    private BigDecimal advancePaid;

    private BigDecimal balanceDue;

    @NotBlank(message = "Booking status is required.")
    @Pattern(regexp = "CONFIRMED|PENDING|CANCELLED", message = "Booking status must be CONFIRMED, PENDING, or CANCELLED.")
    private String bookingStatus;

    @Size(max = 500)
    private String specialRequests;

    private String createdAt;
    private String updatedAt;

    public Integer getBookingId() { return bookingId; }
    public void setBookingId(Integer bookingId) { this.bookingId = bookingId; }

    public String getBookingRef() { return bookingRef; }
    public void setBookingRef(String bookingRef) { this.bookingRef = bookingRef; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getCustomerPhone() { return customerPhone; }
    public void setCustomerPhone(String customerPhone) { this.customerPhone = customerPhone; }

    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }

    public String getHallName() { return hallName; }
    public void setHallName(String hallName) { this.hallName = hallName; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }

    public String getTimeSlot() { return timeSlot; }
    public void setTimeSlot(String timeSlot) { this.timeSlot = timeSlot; }

    public Integer getHallCapacity() { return hallCapacity; }
    public void setHallCapacity(Integer hallCapacity) { this.hallCapacity = hallCapacity; }

    public Integer getExpectedGuests() { return expectedGuests; }
    public void setExpectedGuests(Integer expectedGuests) { this.expectedGuests = expectedGuests; }

    public BigDecimal getRentAmount() { return rentAmount; }
    public void setRentAmount(BigDecimal rentAmount) { this.rentAmount = rentAmount; }

    public String getCateringPackage() { return cateringPackage; }
    public void setCateringPackage(String cateringPackage) { this.cateringPackage = cateringPackage; }

    public String getDecorTier() { return decorTier; }
    public void setDecorTier(String decorTier) { this.decorTier = decorTier; }

    public BigDecimal getCateringCost() { return cateringCost; }
    public void setCateringCost(BigDecimal cateringCost) { this.cateringCost = cateringCost; }

    public BigDecimal getDecorCost() { return decorCost; }
    public void setDecorCost(BigDecimal decorCost) { this.decorCost = decorCost; }

    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public BigDecimal getAdvancePaid() { return advancePaid; }
    public void setAdvancePaid(BigDecimal advancePaid) { this.advancePaid = advancePaid; }

    public BigDecimal getBalanceDue() { return balanceDue; }
    public void setBalanceDue(BigDecimal balanceDue) { this.balanceDue = balanceDue; }

    public String getBookingStatus() { return bookingStatus; }
    public void setBookingStatus(String bookingStatus) { this.bookingStatus = bookingStatus; }

    public String getSpecialRequests() { return specialRequests; }
    public void setSpecialRequests(String specialRequests) { this.specialRequests = specialRequests; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }
}
