package com.aurelia.hallbooking.config;

import com.aurelia.hallbooking.dto.HallBookingDTO;
import com.aurelia.hallbooking.entity.Hall;
import com.aurelia.hallbooking.entity.MarriageHallBooking;
import com.aurelia.hallbooking.repository.HallRepository;
import com.aurelia.hallbooking.repository.MarriageHallRepository;
import com.aurelia.hallbooking.service.MarriageHallService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private final HallRepository hallRepository;
    private final MarriageHallRepository bookingRepository;
    private final MarriageHallService marriageHallService;

    public DataInitializer(
            HallRepository hallRepository,
            MarriageHallRepository bookingRepository,
            MarriageHallService marriageHallService) {
        this.hallRepository = hallRepository;
        this.bookingRepository = bookingRepository;
        this.marriageHallService = marriageHallService;
    }

    @Override
    public void run(String... args) {
        if (hallRepository.count() == 0) {
            hallRepository.saveAll(List.of(
                    buildHall(
                            "Royal Darbar Grand Ballroom", "royal-darbar", "Heritage Ballroom",
                            850, new BigDecimal("285000.00"), "East Heritage Wing", 220, 4, true,
                            "/images/hall_royal_darbar_1796103473274.jpg",
                            "Pillarless sandstone ballroom with soaring 32-foot chandelier vaults, acoustic concert rigging, and dedicated pre-function foyer.",
                            "[\"Central Chilled Air Conditioning\",\"4 Private Bridal Suites\",\"220 Valet Parking Bays\",\"Dedicated Catering Prep Kitchen\",\"Dual Backup Generators\"]"
                    ),
                    buildHall(
                            "Emerald Courtyard Lawn", "emerald-courtyard", "Garden Courtyard",
                            600, new BigDecimal("215000.00"), "South Colonnade Gardens", 160, 2, false,
                            "/images/hall_emerald_courtyard_1796103474064.jpg",
                            "Manicured open-air wedding lawn framed by travertine colonnades, engineered weather-ready canopy anchors, and twilight garden lighting.",
                            "[\"Open-Air Colonnade Pavilion\",\"Rain-Ready Canopy Anchors\",\"2 Changing Pavilions\",\"160 Valet Parking Bays\",\"Outdoor Sound Permit Ready\"]"
                    ),
                    buildHall(
                            "Pearl Glass Conservatory", "pearl-conservatory", "Glass Conservatory",
                            320, new BigDecimal("165000.00"), "Botanical Atrium Wing", 110, 2, true,
                            "/images/hall_pearl_conservatory_1796103474398.jpg",
                            "Sunlit bronze-and-glass botanical hall surrounded by mature olive trees, ideal for daytime muhurthams, engagements, and intimate receptions.",
                            "[\"Climate-Controlled Glass Atrium\",\"Natural Daylight Architecture\",\"2 Executive Green Rooms\",\"Acoustic Glass Insulation\",\"Direct Garden Terrace Access\"]"
                    ),
                    buildHall(
                            "Saffron Sky Terrace", "saffron-terrace", "Rooftop Terrace",
                            180, new BigDecimal("115000.00"), "Penthouse Level 09", 85, 1, false,
                            "/images/hall_saffron_terrace_1796103475311.jpg",
                            "Elevated travertine rooftop deck overlooking the city horizon, built for sangeet evenings, cocktail receptions, and sunset vows.",
                            "[\"Panoramic Horizon Deck\",\"Architectural Pergola Lighting\",\"1 VIP Lounge Suite\",\"Dedicated Cocktail Service Bar\",\"Private Express Elevator\"]"
                    )
            ));
        }

        if (bookingRepository.count() == 0) {
            LocalDate today = LocalDate.now();
            List<HallBookingDTO> seeds = List.of(
                    buildSeed("Aarav & Meera Deshmukh", "9845022190", "aarav.deshmukh@example.com",
                            "Royal Darbar Grand Ballroom", "Wedding", today.plusDays(14), "FULL_DAY",
                            800, 720, "285000", "GRAND_FEAST", "HERITAGE_MANDAP", "750000", "CONFIRMED",
                            "Traditional South Indian brass lamp entrance & separate Jain dining counter."),
                    buildSeed("Kavya & Siddharth Rao", "9901244812", "kavya.rao@example.com",
                            "Emerald Courtyard Lawn", "Reception", today.plusDays(21), "EVENING",
                            550, 480, "215000", "ROYAL_VEG", "BESPOKE_ROYAL", "420000", "CONFIRMED",
                            "Live acoustic sitar quartet setup near colonnade arches."),
                    buildSeed("Rohan & Ananya Kulkarni", "9741188320", "rohan.k@example.com",
                            "Pearl Glass Conservatory", "Engagement", today.plusDays(26), "MORNING",
                            280, 240, "165000", "ROYAL_VEG", "CLASSIC", "150000", "PENDING",
                            "Ivory floral aisle runner and morning filter coffee bar."),
                    buildSeed("Nikhil & Shreya Shetty", "9880471209", "shreya.shetty@example.com",
                            "Saffron Sky Terrace", "Sangeet", today.plusDays(33), "EVENING",
                            160, 145, "115000", "BESPOKE_BANQUET", "HERITAGE_MANDAP", "250000", "CONFIRMED",
                            "LED-free warm lantern perimeter & raised wooden dance stage."),
                    buildSeed("Vikramaditya & Tara Nair", "9611530944", "vikram.nair@example.com",
                            "Royal Darbar Grand Ballroom", "Reception", today.plusDays(45), "FULL_DAY",
                            850, 810, "285000", "BESPOKE_BANQUET", "BESPOKE_ROYAL", "1000000", "CONFIRMED",
                            "Full VIP valet escort and silver-service head table."),
                    buildSeed("Pranav & Diya Menon", "9448065123", "diya.menon@example.com",
                            "Emerald Courtyard Lawn", "Wedding", today.plusDays(52), "FULL_DAY",
                            500, 420, "215000", "NONE", "CLASSIC", "0", "CANCELLED",
                            "Date rescheduled by family."),
                    buildSeed("Arjun & Sneha Hegde", "9986011904", "arjun.hegde@example.com",
                            "Pearl Glass Conservatory", "Anniversary", today.plusDays(18), "EVENING",
                            220, 180, "165000", "GRAND_FEAST", "CLASSIC", "200000", "PENDING",
                            "25th anniversary family photo gallery easement in foyer.")
            );
            seeds.forEach(marriageHallService::createBooking);
        } else {
            backfillLegacyBookings();
        }
    }

    private void backfillLegacyBookings() {
        List<MarriageHallBooking> all = bookingRepository.findAll();
        String nowIso = Instant.now().toString();
        for (MarriageHallBooking b : all) {
            boolean dirty = false;
            if (b.getBookingRef() == null || b.getBookingRef().isBlank()) {
                b.setBookingRef("AUR-" + LocalDate.now().getYear() + "-" + (1000 + b.getBookingId()));
                dirty = true;
            }
            if (b.getCustomerPhone() == null || b.getCustomerPhone().isBlank()) {
                b.setCustomerPhone("9800000000");
                dirty = true;
            } else {
                String digits = b.getCustomerPhone().replaceAll("\\D", "");
                if (digits.length() > 10) {
                    b.setCustomerPhone(digits.substring(digits.length() - 10));
                    dirty = true;
                } else if (digits.length() == 10 && !digits.equals(b.getCustomerPhone())) {
                    b.setCustomerPhone(digits);
                    dirty = true;
                }
            }
            if (b.getCustomerEmail() == null || b.getCustomerEmail().isBlank()) {
                b.setCustomerEmail("bookings@aureliapavilions.com");
                dirty = true;
            }
            if (b.getEventType() == null || b.getEventType().isBlank()) {
                b.setEventType("Wedding");
                dirty = true;
            }
            if (b.getTimeSlot() == null || b.getTimeSlot().isBlank()) {
                b.setTimeSlot("FULL_DAY");
                dirty = true;
            }
            if (b.getExpectedGuests() == null || b.getExpectedGuests() <= 0) {
                int cap = b.getHallCapacity() != null && b.getHallCapacity() > 0 ? b.getHallCapacity() : 100;
                b.setExpectedGuests(cap);
                dirty = true;
            }
            if (b.getCateringPackage() == null || b.getCateringPackage().isBlank()) {
                b.setCateringPackage("NONE");
                dirty = true;
            }
            if (b.getDecorTier() == null || b.getDecorTier().isBlank()) {
                b.setDecorTier("CLASSIC");
                dirty = true;
            }
            if (b.getCateringCost() == null) {
                b.setCateringCost(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                dirty = true;
            }
            if (b.getDecorCost() == null) {
                b.setDecorCost(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                dirty = true;
            }
            if (b.getGstAmount() == null) {
                b.setGstAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                dirty = true;
            }
            if (b.getTotalAmount() == null || b.getTotalAmount().compareTo(BigDecimal.ZERO) <= 0) {
                BigDecimal rent = b.getRentAmount() != null ? b.getRentAmount() : BigDecimal.ZERO;
                BigDecimal total = rent.add(b.getCateringCost()).add(b.getDecorCost()).add(b.getGstAmount())
                        .setScale(2, RoundingMode.HALF_UP);
                b.setTotalAmount(total);
                dirty = true;
            }
            if (b.getAdvancePaid() == null) {
                b.setAdvancePaid(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
                dirty = true;
            }
            if (b.getBalanceDue() == null) {
                b.setBalanceDue(b.getTotalAmount().subtract(b.getAdvancePaid()).max(BigDecimal.ZERO)
                        .setScale(2, RoundingMode.HALF_UP));
                dirty = true;
            }
            if (b.getSpecialRequests() == null) {
                b.setSpecialRequests("");
                dirty = true;
            }
            if (b.getCreatedAt() == null || b.getCreatedAt().isBlank()) {
                b.setCreatedAt(nowIso);
                dirty = true;
            }
            if (b.getUpdatedAt() == null || b.getUpdatedAt().isBlank()) {
                b.setUpdatedAt(nowIso);
                dirty = true;
            }
            if (dirty) {
                bookingRepository.save(b);
            }
        }
    }

    private Hall buildHall(String name, String slug, String category, int maxCap, BigDecimal baseRent,
                           String location, int parking, int suites, boolean ac, String img,
                           String desc, String amenitiesJson) {
        Hall h = new Hall();
        h.setName(name);
        h.setSlug(slug);
        h.setCategory(category);
        h.setMaxCapacity(maxCap);
        h.setBaseRent(baseRent);
        h.setLocation(location);
        h.setParkingSpaces(parking);
        h.setBridalSuites(suites);
        h.setAirConditioned(ac);
        h.setImageUrl(img);
        h.setDescription(desc);
        h.setAmenitiesJson(amenitiesJson);
        return h;
    }

    private HallBookingDTO buildSeed(String customer, String phone, String email, String hall,
                                     String eventType, LocalDate date, String slot, int cap, int guests,
                                     String rent, String catering, String decor, String advance,
                                     String status, String requests) {
        HallBookingDTO dto = new HallBookingDTO();
        dto.setCustomerName(customer);
        dto.setCustomerPhone(phone);
        dto.setCustomerEmail(email);
        dto.setHallName(hall);
        dto.setEventType(eventType);
        dto.setEventDate(date);
        dto.setTimeSlot(slot);
        dto.setHallCapacity(cap);
        dto.setExpectedGuests(guests);
        dto.setRentAmount(new BigDecimal(rent));
        dto.setCateringPackage(catering);
        dto.setDecorTier(decor);
        dto.setAdvancePaid(new BigDecimal(advance));
        dto.setBookingStatus(status);
        dto.setSpecialRequests(requests);
        return dto;
    }
}
