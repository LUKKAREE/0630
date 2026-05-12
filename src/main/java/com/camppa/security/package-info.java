/*
 * SECURITY SUPPORT
 *
 * โฟลเดอร์นี้เก็บ logic ที่เกี่ยวกับ role และ permission ของผู้ใช้
 * Service หรือ Controller สามารถใช้ข้อมูลส่วนนี้เพื่อตรวจว่าผู้ใช้ทำ action นั้นได้ไหม
 *
 * ตัวอย่าง:
 * UserRole.ADMIN ใช้กับ permission สำหรับผู้ดูแลระบบ
 * UserRole.USER  ใช้กับ permission สำหรับสมาชิกทั่วไป
 */
package com.camppa.security;
