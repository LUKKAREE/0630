/*
 * CONFIGURATION LAYER
 *
 * โฟลเดอร์นี้เป็นส่วนตั้งค่าของ Spring Boot Backend
 * ใช้กำหนดพฤติกรรมกลางของระบบก่อน Controller/Service จะทำงาน
 *
 * ตัวอย่าง:
 * SecurityConfig  -> ตั้งค่า endpoint ที่อนุญาตให้เข้าได้ และ password encoder
 * CorsConfig      -> อนุญาตให้ Frontend เรียก API จาก origin ที่กำหนด
 * AdminBootstrap  -> สร้างข้อมูล admin เริ่มต้นเมื่อระบบเริ่มทำงาน
 */
package com.camppa.config;
