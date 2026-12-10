
package com.project.chat.repository;

import com.project.chat.model.BotConversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BotConversationRepository
        extends JpaRepository<BotConversation, UUID> {

    // Tìm cuộc hội thoại theo Dialogflow session ID
    Optional<BotConversation> findBySessionId(String sessionId);

    // Tìm cuộc hội thoại theo user và session
    Optional<BotConversation> findByUserIdAndSessionId(
            UUID userId,
            String sessionId);

    // Lấy danh sách hội thoại của một user
    List<BotConversation> findAllByUserIdOrderByUpdatedAtDesc(
            UUID userId);

    // Lấy hội thoại mới nhất của một user
    Optional<BotConversation> findFirstByUserIdOrderByUpdatedAtDesc(
            UUID userId);
}
