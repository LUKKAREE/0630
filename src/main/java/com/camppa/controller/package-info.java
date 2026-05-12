/*
 * CONTROLLER LAYER
 *
 * โฟลเดอร์นี้เป็นส่วนที่เชื่อม Frontend กับ Backend
 * หน้าเว็บหรือ JavaScript จะเรียก API มาที่ Controller ก่อน เช่น /api/users, /api/bookings
 *
 * Controller ทำหน้าที่:
 * 1. รับ request จากผู้ใช้
 * 2. ตรวจข้อมูลเบื้องต้น
 * 3. เรียก Service ที่เกี่ยวข้องเพื่อทำงานจริง
 * 4. ส่ง response กลับไปให้หน้าเว็บ
 *
 * ตัวอย่างการเชื่อม:
 * AuthController    -> UserService
 * UserController    -> UserService, ActivityLogService
 * BookingController -> BookingService
 * ProductController -> EquipmentService
 * AdminController   -> หลาย Service สำหรับหน้าผู้ดูแลระบบ
 */
package com.camppa.controller;
