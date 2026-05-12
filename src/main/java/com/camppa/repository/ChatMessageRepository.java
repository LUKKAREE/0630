package com.camppa.repository;

import com.camppa.entity.ChatMessage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByRoomIdOrderByCreatedAtAsc(Long roomId);
    long countByRoomIdAndSenderIdNotAndReadAtIsNull(Long roomId, Long senderId);
}
