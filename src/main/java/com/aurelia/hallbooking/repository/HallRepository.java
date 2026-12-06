package com.aurelia.hallbooking.repository;

import com.aurelia.hallbooking.entity.Hall;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HallRepository extends JpaRepository<Hall, Integer> {
    List<Hall> findAllByOrderByMaxCapacityDesc();
    Optional<Hall> findByNameIgnoreCase(String name);
}
