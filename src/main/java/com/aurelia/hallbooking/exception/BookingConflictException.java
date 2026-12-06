package com.aurelia.hallbooking.exception;

import com.aurelia.hallbooking.dto.ConflictCheckResponseDTO.ConflictInfoDTO;

public class BookingConflictException extends RuntimeException {
    private final ConflictInfoDTO conflict;

    public BookingConflictException(String message, ConflictInfoDTO conflict) {
        super(message);
        this.conflict = conflict;
    }

    public ConflictInfoDTO getConflict() {
        return conflict;
    }
}
