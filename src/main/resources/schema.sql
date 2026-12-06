CREATE DATABASE IF NOT EXISTS marriage_hall_db;
USE marriage_hall_db;

CREATE TABLE IF NOT EXISTS halls (
    id INT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    slug VARCHAR(60) NOT NULL UNIQUE,
    category VARCHAR(60) NOT NULL,
    max_capacity INT NOT NULL,
    base_rent DECIMAL(10, 2) NOT NULL,
    location VARCHAR(100) NOT NULL,
    parking_spaces INT NOT NULL,
    bridal_suites INT NOT NULL,
    air_conditioned BOOLEAN NOT NULL DEFAULT TRUE,
    image_url VARCHAR(512) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    amenities_json TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS marriage_hall_bookings (
    bookingid INT AUTO_INCREMENT PRIMARY KEY,
    booking_ref VARCHAR(32) UNIQUE,
    customer_name VARCHAR(100) NOT NULL,
    customer_phone VARCHAR(20),
    customer_email VARCHAR(120),
    hall_name VARCHAR(100) NOT NULL,
    event_type VARCHAR(40) DEFAULT 'Wedding',
    event_date DATE NOT NULL,
    time_slot VARCHAR(20) DEFAULT 'FULL_DAY',
    hall_capacity INT NOT NULL,
    expected_guests INT DEFAULT 100,
    rent_amount DECIMAL(10, 2) NOT NULL,
    catering_package VARCHAR(30) DEFAULT 'NONE',
    decor_tier VARCHAR(30) DEFAULT 'CLASSIC',
    catering_cost DECIMAL(10, 2) DEFAULT 0.00,
    decor_cost DECIMAL(10, 2) DEFAULT 0.00,
    gst_amount DECIMAL(10, 2) DEFAULT 0.00,
    total_amount DECIMAL(10, 2) DEFAULT 0.00,
    advance_paid DECIMAL(10, 2) DEFAULT 0.00,
    balance_due DECIMAL(10, 2) DEFAULT 0.00,
    booking_status VARCHAR(20) NOT NULL,
    special_requests VARCHAR(500) DEFAULT '',
    created_at VARCHAR(40),
    updated_at VARCHAR(40),
    INDEX idx_hall_date (hall_name, event_date),
    INDEX idx_booking_status (booking_status),
    INDEX idx_event_date (event_date)
);
