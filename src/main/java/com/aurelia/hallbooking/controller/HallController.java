package com.aurelia.hallbooking.controller;

import com.aurelia.hallbooking.dto.HallDTO;
import com.aurelia.hallbooking.service.MarriageHallService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/halls")
public class HallController {

    private final MarriageHallService marriageHallService;

    public HallController(MarriageHallService marriageHallService) {
        this.marriageHallService = marriageHallService;
    }

    @GetMapping
    public ResponseEntity<List<HallDTO>> getAllHalls() {
        return ResponseEntity.ok(marriageHallService.getAllHalls());
    }
}
