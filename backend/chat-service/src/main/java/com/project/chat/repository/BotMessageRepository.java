
package com.project.chat.repository;

import com.project.chat.model.BotMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BotMessageRepository
        extends JpaRepository<BotMessage, UUID> {

    // Lấy toàn bộ tin nhắn của một cuộc hội thoại theo thời gian tăng dần
    List<BotMessage> findByConversation_IdOrderByCreatedAtAsc(
            UUID conversationId);

    // Lấy tin nhắn có phân trang
    Page<BotMessage> findByConversation_IdOrderByCreatedAtAsc(
            UUID conversationId,
            Pageable pageable);

    // Đếm số lượng tin nhắn trong một cuộc hội thoại
    long countByConversation_Id(UUID conversationId);
}
