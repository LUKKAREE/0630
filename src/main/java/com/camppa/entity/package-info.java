/*
 * ENTITY LAYER
 *
 * โฟลเดอร์นี้กำหนด model ของข้อมูลที่ใช้สร้างตารางในฐานข้อมูล
 * แต่ละ class ที่มี @Entity จะถูก Hibernate / JPA แปลงเป็น table
 *
 * ตัวอย่าง:
 * User        -> ตาราง users เก็บข้อมูลสมาชิก
 * Equipment   -> ตาราง equipment เก็บข้อมูลอุปกรณ์แคมป์ปิ้ง
 * Booking     -> ตาราง booking เก็บข้อมูลการจอง
 * Review      -> ตาราง review เก็บรีวิวจากผู้ใช้
 * ActivityLog -> ตาราง activity_log เก็บประวัติการกระทำในระบบ
 *
 * Flow การใช้งาน:
 * Repository อ่าน/เขียน Entity เหล่านี้ แล้ว JPA จัดการฐานข้อมูลให้
 */
package com.camppa.entity;
