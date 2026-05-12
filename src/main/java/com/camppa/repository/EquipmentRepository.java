package com.camppa.repository;
import com.camppa.entity.Equipment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EquipmentRepository extends JpaRepository<Equipment, Long> {
    List<Equipment> findByNameContainingIgnoreCase(String keyword);
    List<Equipment> findByCategoryIgnoreCase(String category);
    List<Equipment> findByFeaturedTrue();
}
