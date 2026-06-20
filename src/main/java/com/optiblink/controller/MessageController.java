package com.optiblink.controller;

import com.optiblink.entity.Message;
import com.optiblink.repository.MessageRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for inspecting and managing received messages.
 *
 * GET    /api/messages       -> full history, most recent first
 * DELETE /api/messages/{id}  -> delete a single message
 * DELETE /api/messages       -> clear all message history
 */
@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageRepository messageRepository;

    public MessageController(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    @GetMapping
    public List<Message> getAllMessages() {
        List<Message> messages = messageRepository.findAll();
        messages.sort((a, b) -> b.getReceivedAt().compareTo(a.getReceivedAt()));
        return messages;
    }

    /**
     * Deletes a single message by ID.
     * Returns 204 No Content on success, 404 if the ID doesn't exist.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMessage(@PathVariable Long id) {
        if (!messageRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        messageRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Clears the entire message history.
     * Returns 204 No Content on success.
     */
    @DeleteMapping
    public ResponseEntity<Void> clearAllMessages() {
        messageRepository.deleteAll();
        return ResponseEntity.noContent().build();
    }

}