package com.camppa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/*
 * SPRING BOOT BACKEND ENTRY POINT
 *
 * ไฟล์นี้คือจุดเริ่มต้นของฝั่ง Backend ทั้งหมด
 * เมื่อรันโปรเจกต์ Spring Boot จะเริ่มทำงานจาก main() ตรงนี้
 * แล้วสแกน package com.camppa เพื่อหา class ที่มี annotation เช่น:
 *
 * @RestController  -> รับ request จากหน้าเว็บ / JavaScript
 * @Service         -> ประมวลผล logic หลักของระบบ
 * @Repository      -> ติดต่อฐานข้อมูลผ่าน Spring Data JPA
 * @Entity          -> กำหนดโครงสร้างตารางในฐานข้อมูล
 * @Configuration   -> ตั้งค่า security, CORS และข้อมูลเริ่มต้น
 *
 * Flow หลักของระบบ:
 * Frontend HTML/JS
 *   -> Controller
 *   -> Service
 *   -> Repository
 *   -> Entity / Database
 *   -> ส่ง response กลับไปที่ Frontend
 */
@SpringBootApplication
public class BackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(BackendApplication.class, args);
    }
}
