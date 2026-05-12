package com.camppa.service;

import com.camppa.entity.Equipment;
import com.camppa.repository.EquipmentRepository;
import org.springframework.stereotype.Service;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/*
 * EQUIPMENT SERVICE
 *
 * เชื่อมต่อกับ:
 * ProductController / BookingController -> EquipmentService -> EquipmentRepository -> equipment table
 *
 * หน้าที่หลัก:
 * - ดึงรายการอุปกรณ์ทั้งหมด
 * - ดึงสินค้าแนะนำ
 * - ค้นหาอุปกรณ์ด้วย keyword
 * - กรองตามหมวดหมู่
 * - สร้างข้อมูลอุปกรณ์เริ่มต้นเมื่อฐานข้อมูลยังว่าง
 */
@Service
public class EquipmentService {
    private final EquipmentRepository equipmentRepository;

    public EquipmentService(EquipmentRepository equipmentRepository) {
        this.equipmentRepository = equipmentRepository;
    }

    public List<Equipment> getAllEquipments() {
        seedDefaultEquipments();
        return uniqueByName(equipmentRepository.findAll());
    }

    public List<Equipment> getFeaturedEquipments() {
        seedDefaultEquipments();
        List<Equipment> featured = uniqueByName(equipmentRepository.findByFeaturedTrue());
        List<Equipment> source = featured.isEmpty() ? uniqueByName(equipmentRepository.findAll()) : featured;
        return source.stream().limit(3).toList();
    }

    public List<Equipment> search(String keyword) {
        seedDefaultEquipments();
        if (keyword == null || keyword.trim().isEmpty()) {
            return equipmentRepository.findAll();
        }

        String query = normalize(keyword);
        List<Equipment> direct = equipmentRepository.findByNameContainingIgnoreCase(keyword.trim());
        if (!direct.isEmpty()) return direct;

        return equipmentRepository.findAll().stream()
            .filter(equipment -> fuzzyMatch(query, equipment))
            .sorted(Comparator.comparingInt(equipment -> distance(query, searchableText(equipment))))
            .toList();
    }

    public List<Equipment> findByCategory(String category) {
        seedDefaultEquipments();
        if (category == null || category.isBlank() || "all".equalsIgnoreCase(category)) {
            return uniqueByName(equipmentRepository.findAll());
        }
        return uniqueByName(equipmentRepository.findByCategoryIgnoreCase(category));
    }

    private List<Equipment> uniqueByName(List<Equipment> equipments) {
        Map<String, Equipment> unique = new LinkedHashMap<>();
        for (Equipment equipment : equipments) {
            String key = normalize(equipment.getName());
            if (key.isBlank()) key = String.valueOf(equipment.getId());
            unique.putIfAbsent(key, equipment);
        }
        return List.copyOf(unique.values());
    }

    private boolean fuzzyMatch(String query, Equipment equipment) {
        String text = searchableText(equipment);
        if (text.contains(query)) return true;
        return text.split("\\s+").length > 0 && List.of(text.split("\\s+")).stream()
            .anyMatch(token -> token.length() > 2 && distance(query, token) <= Math.max(1, query.length() / 3));
    }

    private String searchableText(Equipment equipment) {
        return normalize(String.join(" ",
            equipment.getName() == null ? "" : equipment.getName(),
            equipment.getCategory() == null ? "" : equipment.getCategory(),
            equipment.getDescription() == null ? "" : equipment.getDescription()
        ));
    }

    private String normalize(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{IsAlphabetic}\\p{IsDigit}\\s]", " ")
            .replaceAll("\\s+", " ")
            .trim();
    }

    private int distance(String a, String b) {
        if (a.isBlank()) return 0;
        if (b.contains(a)) return 0;
        int n = a.length();
        int m = Math.min(b.length(), Math.max(a.length() + 4, a.length()));
        b = b.substring(0, m);
        int[] prev = new int[m + 1];
        int[] curr = new int[m + 1];
        for (int j = 0; j <= m; j++) prev[j] = j;
        for (int i = 1; i <= n; i++) {
            curr[0] = i;
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] temp = prev;
            prev = curr;
            curr = temp;
        }
        return prev[m];
    }

    private void seedDefaultEquipments() {
        List<Equipment> defaults = List.of(
            item("MODOFOเต็นท์ออโต้ (พักได้ 4-6 คน)", 750, 1, "tent", "icon/TENT.jpg", "เต็นท์ออโต้สำหรับครอบครัว กางง่าย กันน้ำ และระบายอากาศดี", true),
            item("เต็นท์ออโต้ Forest Green (กันน้ำ & กางไวใน 3 วินาที)", 450, 3, "tent", "icon/TENT2.png", "เต็นท์กางไวสำหรับ 3-4 คน พร้อมหน้าต่างรอบทิศทาง", true),
            item("เต็นท์โดมเขียวมรกต (รุ่นเฉลียงกว้าง & กันลมแรง)", 300, 5, "tent", "icon/TENT1.png", "เต็นท์โดมขนาดกะทัดรัด เหมาะกับทริปสั้นและมือใหม่", false),
            item("เต็นท์กระโจมมองโกเลียรุ่นใหญ่ (Bell Tent Luxury)", 820, 3, "tent", "icon/TENT4.jpg", "เต็นท์กระโจมพื้นที่กว้างสำหรับกลุ่มใหญ่และครอบครัว", false),
            item("เต็นท์กระโจมสีครีม (ทรง Tipi Minimal & Space)", 550, 2, "tent", "icon/TENT3.jpg", "เต็นท์ทรง Tipi ดีไซน์มินิมอล โปร่งสบาย", false),
            item("ถุงนอน SANSU รุ่น Ultra Light", 70, 8, "sleeping", "icon/SLEEP1.png", "ถุงนอนน้ำหนักเบา พกพาง่าย เหมาะกับอากาศทั่วไป", true),
            item("ถุงนอน Vivid Orange (รุ่นหนานุ่ม)", 150, 6, "sleeping", "icon/SLEEP2.jpg", "ถุงนอนหนานุ่ม ให้ความอบอุ่นสำหรับคืนอากาศเย็น", true),
            item("ถุงนอน SANSU Eco-Light (รุ่นใยขนเป็ดนุ่มพิเศษ)", 100, 5, "sleeping", "icon/SLEEP3.jpg", "ถุงนอนใยสังเคราะห์นุ่มพิเศษ น้ำหนักเบา", false),
            item("ถุงนอนลายพราง Tactical Cotton (รุ่นหนานุ่มพิเศษ)", 120, 9, "sleeping", "icon/SLEEP4.jpg", "ถุงนอนลายพรางบุ Cotton ให้ความอบอุ่นดี", false),
            item("แผ่นรองนอนเป่าลมระบบ Self-Inflating", 220, 5, "sleeping", "icon/SLEEP5.jpg", "แผ่นรองนอนเป่าลมอัตโนมัติ ลดแรงกดจากพื้น", false),
            item("ตะเกียงแคมป์ปิ้ง LED วินเทจ (รุ่นชาร์จไฟได้)", 160, 2, "power", "icon/LED1.png", "ตะเกียง LED ชาร์จไฟได้ ให้แสงอบอุ่น", true),
            item("ชุดไฟสนาม LED เสาสูง 9500LM (รุ่นยืดหดได้)", 120, 3, "power", "icon/LED2.jpg", "ไฟสนามเสาสูง ปรับระดับได้ เหมาะกับลานกางเต็นท์", false),
            item("แบตเตอรี่สำรองพกพาอเนกประสงค์ 17000mAh", 200, 5, "power", "icon/LED3.jpg", "พาวเวอร์แบงก์สำหรับชาร์จมือถือและอุปกรณ์ไฟฟ้า", false),
            item("ไฟแคมป์ปิ้งพกพา 2-in-1 (รุ่นตะขอแขวน)", 70, 8, "power", "icon/LED4.jpg", "ไฟพกพาพร้อมตะขอแขวน ใช้งานได้หลายตำแหน่ง", false),
            item("พัดลมไอน้ำแคมป์ปิ้ง 3-in-1", 150, 9, "power", "icon/LED5.jpg", "พัดลมพกพาพร้อมไฟและละอองน้ำสำหรับอากาศร้อน", true),
            item("เตาแก๊สพกพา YumuQ (รุ่น Slim Design)", 85, 5, "kitchen", "icon/gas1.jpg", "เตาแก๊สพกพาทรงบาง เหมาะกับครัวแคมป์", true),
            item("ชุดหม้อสนาม Non-Stick 8 ชิ้น", 120, 4, "kitchen", "icon/gas2.jpg", "ชุดหม้อสนามเคลือบ Non-Stick ครบสำหรับทำอาหาร", false),
            item("ชุดเตาสนาม Mini & หม้อเดินป่าอเนกประสงค์", 900, 3, "kitchen", "icon/gas3.jpg", "ชุดเตาและหม้อเดินป่าครบเซตสำหรับสายจริงจัง", false),
            item("ชุดอุปกรณ์ทำครัวสแตนเลส 10 ชิ้น", 70, 12, "kitchen", "icon/gas4.jpg", "อุปกรณ์ครัวสแตนเลสพร้อมกระเป๋าจัดเก็บ", true),
            item("เตาแก๊สสนาม Windproof Modern", 130, 7, "kitchen", "icon/gas5.jpg", "เตาแก๊สดีไซน์กันลม ให้ความร้อนเสถียร", false),
            item("ไฟแขวนเต็นท์ Compact Lantern", 110, 6, "power", "icon/LED.jpg", "ไฟแขวนเต็นท์ขนาดเล็ก ใช้งานง่าย", false),
            item("ชุดครัวแคมป์ปิ้ง Compact Cook Set", 95, 6, "kitchen", "icon/COOK.jpg", "ชุดครัวขนาดกะทัดรัดสำหรับทริปสั้น", false),
            item("เต็นท์กันแดดอเนกประสงค์", 380, 4, "tent", "icon/TENT.jpg", "อุปกรณ์กำบังแดดสำหรับลานพัก", false),
            item("หมอนเป่าลมเดินป่า", 60, 10, "sleeping", "icon/SLEEP1.png", "หมอนเป่าลมเล็ก เบา และประหยัดพื้นที่", false)
        );

        Set<String> existingNames = equipmentRepository.findAll().stream()
            .map(equipment -> normalize(equipment.getName()))
            .collect(java.util.stream.Collectors.toSet());
        List<Equipment> missing = defaults.stream()
            .filter(equipment -> !existingNames.contains(normalize(equipment.getName())))
            .toList();
        if (!missing.isEmpty()) equipmentRepository.saveAll(missing);
    }

    private Equipment item(String name, double price, int stock, String category, String imageUrl, String description, boolean featured) {
        return new Equipment(null, name, price, stock, category, imageUrl, description, featured);
    }
}
