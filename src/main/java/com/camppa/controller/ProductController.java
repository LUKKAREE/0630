package com.camppa.controller;

import com.camppa.entity.Equipment;
import com.camppa.service.EquipmentService;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/*
 * PRODUCT / EQUIPMENT API
 *
 * เชื่อมต่อกับ:
 * Frontend product list/search -> ProductController -> EquipmentService -> EquipmentRepository -> equipment table
 *
 * หน้าที่หลัก:
 * - GET /api/equipments ดึงรายการอุปกรณ์ทั้งหมดหรือแยกตามหมวดหมู่
 * - GET /api/products/featured ดึงอุปกรณ์แนะนำ
 * - GET /api/search ค้นหาอุปกรณ์จาก keyword
 */
@RestController
@RequestMapping("/api")
public class ProductController {
    private final EquipmentService equipmentService;

    public ProductController(EquipmentService equipmentService) {
        this.equipmentService = equipmentService;
    }

    @GetMapping("/equipments")
    public List<Equipment> getEquipments(@RequestParam(value = "category", required = false) String category) {
        return equipmentService.findByCategory(category);
    }

    @GetMapping("/products/featured")
    public List<Equipment> getFeaturedProducts() {
        return equipmentService.getFeaturedEquipments();
    }

    @GetMapping("/search")
    public List<Equipment> search(@RequestParam(value = "q", required = false) String keyword) {
        return equipmentService.search(keyword);
    }
}
