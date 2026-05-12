# CAMP PA Frontend Structure

ไฟล์ static เดิมยังคงอยู่ที่ root เพื่อให้ URL เดิม เช่น `Home.html`, `rental.html`, `Booking.html`, `Admin.html` ใช้งานต่อได้
แต่มีการจัดสำเนาตามโครงสร้างใหม่ไว้สำหรับพัฒนาต่อดังนี้

- `pages/customer/` หน้าของลูกค้า เช่น Home, rental, Booking, login, Register
- `pages/admin/` หน้าของ Admin
- `assets/js/` JavaScript แยกตามหน้าที่ เช่น `site-actions.js`, `script.js`, `admin.js`
- `assets/css/` CSS ของ dashboard/admin
- `icon/` เก็บรูปที่หน้าเว็บใช้งานจริง เช่น QR, KBANK, SCB, logo และรูปสินค้า
- `components/` พื้นที่สำหรับแยก navbar, footer, product-card เมื่อเปลี่ยนไปใช้ template/component จริง

Backend ใช้โครงสร้างเดียวภายใต้ `com.camppa`:

- `controller/` REST routes ของ Customer/Admin/Auth/Booking/Product
- `service/` business logic และ session/profile/search logic
- `entity/` models/entities ที่เชื่อมฐานข้อมูลเดียวกัน
- `repository/` database access layer
- `config/` security, CORS, bootstrap admin user

Role separation ทำผ่าน `UserRole` และ token เดียวกัน โดย endpoint `/api/admin/**` ตรวจสิทธิ์ ADMIN ส่วน customer ใช้ `/api/bookings`, `/api/equipments`, `/api/users/{id}/profile`
