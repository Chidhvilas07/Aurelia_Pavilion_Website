package com.aurelia.hallbooking.dto;

import java.math.BigDecimal;
import java.util.List;

public class HallDTO {
    private Integer id;
    private String name;
    private String slug;
    private String category;
    private Integer maxCapacity;
    private BigDecimal baseRent;
    private String location;
    private Integer parkingSpaces;
    private Integer bridalSuites;
    private Boolean airConditioned;
    private String imageUrl;
    private String description;
    private List<String> amenities;

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSlug() { return slug; }
    public void setSlug(String slug) { this.slug = slug; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public Integer getMaxCapacity() { return maxCapacity; }
    public void setMaxCapacity(Integer maxCapacity) { this.maxCapacity = maxCapacity; }

    public BigDecimal getBaseRent() { return baseRent; }
    public void setBaseRent(BigDecimal baseRent) { this.baseRent = baseRent; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public Integer getParkingSpaces() { return parkingSpaces; }
    public void setParkingSpaces(Integer parkingSpaces) { this.parkingSpaces = parkingSpaces; }

    public Integer getBridalSuites() { return bridalSuites; }
    public void setBridalSuites(Integer bridalSuites) { this.bridalSuites = bridalSuites; }

    public Boolean getAirConditioned() { return airConditioned; }
    public void setAirConditioned(Boolean airConditioned) { this.airConditioned = airConditioned; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public List<String> getAmenities() { return amenities; }
    public void setAmenities(List<String> amenities) { this.amenities = amenities; }
}
