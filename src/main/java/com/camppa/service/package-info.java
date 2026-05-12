/*
 * SERVICE LAYER
 *
 * โฟลเดอร์นี้เป็นส่วน logic หลักของ Backend
 * Controller จะเรียก Service เพื่อให้จัดการงานจริง เช่น login, จองสินค้า,
 * ตรวจสิทธิ์ผู้ใช้, บันทึกข้อมูล หรือคำนวณราคารวม
 *
 * Service ทำหน้าที่:
 * 1. จัดการกฎของระบบ
 * 2. ตรวจสอบเงื่อนไขก่อนบันทึกข้อมูล
 * 3. เรียก Repository เพื่ออ่าน/เขียนฐานข้อมูล
 *
 * ตัวอย่างการเชื่อม:
 * UserService      -> UserRepository
 * BookingService   -> BookingRepository, EquipmentRepository, UserRepository
 * EquipmentService -> EquipmentRepository
 * ActivityLogService -> ActivityLogRepository
 */
package com.camppa.service;
