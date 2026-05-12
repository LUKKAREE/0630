/*
 * REPOSITORY LAYER
 *
 * โฟลเดอร์นี้เป็นส่วนที่ Spring Data JPA ใช้เชื่อมกับฐานข้อมูล
 * Service จะเรียก Repository เพื่อค้นหา เพิ่ม แก้ไข หรือลบข้อมูล
 *
 * Repository เชื่อมกับ Entity โดยตรง เช่น:
 * UserRepository        -> User table
 * EquipmentRepository   -> Equipment table
 * BookingRepository     -> Booking table
 * ReviewRepository      -> Review table
 * ActivityLogRepository -> ActivityLog table
 *
 * Spring Boot จะสร้างคำสั่ง SQL พื้นฐานให้อัตโนมัติจาก JpaRepository
 */
package com.camppa.repository;
