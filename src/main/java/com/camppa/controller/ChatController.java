package com.camppa.controller;

import com.camppa.entity.ChatMessage;
import com.camppa.entity.ChatRoom;
import com.camppa.entity.User;
import com.camppa.entity.UserRole;
import com.camppa.repository.ChatMessageRepository;
import com.camppa.repository.ChatRoomRepository;
import com.camppa.repository.UserRepository;
import com.camppa.service.UserService;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatRoomRepository roomRepository;
    private final ChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final UserService userService;

    public ChatController(ChatRoomRepository roomRepository, ChatMessageRepository messageRepository, UserRepository userRepository, UserService userService) {
        this.roomRepository = roomRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @GetMapping("/my-room")
    public ResponseEntity<?> myRoom(@RequestHeader(value = "Authorization", required = false) String authorization) {
        User user = userService.validateToken(authorization).orElse(null);
        if (user == null) return unauthorized();
        if (isStaffOrAdmin(user)) return ResponseEntity.ok(roomRepository.findAll().stream().map(room -> toRoom(room, user)).toList());

        ChatRoom room = roomRepository.findFirstByCustomerId(user.getId()).orElseGet(() -> {
            ChatRoom created = new ChatRoom();
            created.setCustomer(userRepository.findById(user.getId()).orElse(user));
            return roomRepository.save(created);
        });
        return ResponseEntity.ok(toRoom(room, user));
    }

    @GetMapping("/rooms")
    public ResponseEntity<?> rooms(@RequestHeader(value = "Authorization", required = false) String authorization) {
        User user = userService.validateToken(authorization).orElse(null);
        if (!isStaffOrAdmin(user)) return forbidden();
        return ResponseEntity.ok(roomRepository.findAll().stream()
                .sorted(Comparator.comparing(ChatRoom::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(room -> toRoom(room, user))
                .toList());
    }

    @GetMapping("/rooms/{roomId}/messages")
    public ResponseEntity<?> messages(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable Long roomId) {
        User user = userService.validateToken(authorization).orElse(null);
        ChatRoom room = roomRepository.findById(roomId).orElse(null);
        if (!canAccess(user, room)) return forbidden();
        return ResponseEntity.ok(messageRepository.findByRoomIdOrderByCreatedAtAsc(roomId).stream().map(this::toMessage).toList());
    }

    @PostMapping("/rooms/{roomId}/messages")
    public ResponseEntity<?> send(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable Long roomId, @RequestBody Map<String, Object> body) {
        User user = userService.validateToken(authorization).orElse(null);
        ChatRoom room = roomRepository.findById(roomId).orElse(null);
        if (!canAccess(user, room)) return forbidden();

        String messageText = body.get("message") == null ? "" : body.get("message").toString().trim();
        if (messageText.isBlank()) return ResponseEntity.badRequest().body(Map.of("message", "กรุณาพิมพ์ข้อความ"));

        ChatMessage message = new ChatMessage();
        message.setRoom(room);
        message.setSender(user);
        message.setMessage(messageText);
        ChatMessage saved = messageRepository.save(message);

        room.setUpdatedAt(LocalDateTime.now());
        if (isStaffOrAdmin(user) && room.getAssignedStaff() == null) room.setAssignedStaff(user);
        roomRepository.save(room);

        return ResponseEntity.status(HttpStatus.CREATED).body(toMessage(saved));
    }

    @PostMapping("/rooms/{roomId}/read")
    public ResponseEntity<?> markRead(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable Long roomId) {
        User user = userService.validateToken(authorization).orElse(null);
        ChatRoom room = roomRepository.findById(roomId).orElse(null);
        if (!canAccess(user, room)) return forbidden();
        List<ChatMessage> unread = messageRepository.findByRoomIdOrderByCreatedAtAsc(roomId).stream()
                .filter(message -> message.getReadAt() == null && !message.getSender().getId().equals(user.getId()))
                .toList();
        unread.forEach(message -> message.setReadAt(LocalDateTime.now()));
        messageRepository.saveAll(unread);
        return ResponseEntity.ok(Map.of("message", "อ่านแล้ว"));
    }

    private boolean canAccess(User user, ChatRoom room) {
        if (user == null || room == null) return false;
        return isStaffOrAdmin(user) || (room.getCustomer() != null && room.getCustomer().getId().equals(user.getId()));
    }

    private boolean isStaffOrAdmin(User user) {
        return user != null && (user.getRole() == UserRole.STAFF || user.getRole() == UserRole.ADMIN);
    }

    private Map<String, Object> toRoom(ChatRoom room, User viewer) {
        Map<String, Object> map = new LinkedHashMap<>();
        User customer = room.getCustomer();
        map.put("id", room.getId());
        map.put("customerId", customer == null ? 0 : customer.getId());
        map.put("customerName", customer == null ? "" : customer.getUsername());
        map.put("assignedStaffId", room.getAssignedStaff() == null ? 0 : room.getAssignedStaff().getId());
        map.put("updatedAt", room.getUpdatedAt());
        map.put("unreadCount", viewer == null ? 0 : messageRepository.countByRoomIdAndSenderIdNotAndReadAtIsNull(room.getId(), viewer.getId()));
        return map;
    }

    private Map<String, Object> toMessage(ChatMessage message) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", message.getId());
        map.put("roomId", message.getRoom() == null ? 0 : message.getRoom().getId());
        map.put("senderId", message.getSender() == null ? 0 : message.getSender().getId());
        map.put("senderName", message.getSender() == null ? "" : message.getSender().getUsername());
        map.put("senderRole", message.getSender() == null || message.getSender().getRole() == null ? "USER" : message.getSender().getRole().name());
        map.put("message", message.getMessage());
        map.put("createdAt", message.getCreatedAt());
        map.put("read", message.getReadAt() != null);
        map.put("readAt", message.getReadAt() == null ? "" : message.getReadAt());
        return map;
    }

    private ResponseEntity<Map<String, String>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "กรุณาเข้าสู่ระบบก่อน"));
    }

    private ResponseEntity<Map<String, String>> forbidden() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "ไม่มีสิทธิ์เข้าถึงแชทนี้"));
    }
}
