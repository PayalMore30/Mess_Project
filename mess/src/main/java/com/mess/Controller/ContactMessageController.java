package com.mess.Controller;

import com.mess.Entity.ContactMessage;
import com.mess.Repository.ContactMessageRepository;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/contact")
public class ContactMessageController {

    private final ContactMessageRepository contactMessageRepository;

    public ContactMessageController(
            ContactMessageRepository contactMessageRepository) {
        this.contactMessageRepository = contactMessageRepository;
    }

    @PostMapping
    public ResponseEntity<String> saveContactMessage(
            @RequestBody ContactMessage contactMessage) {

        if (isBlank(contactMessage.getFullName())
                || isBlank(contactMessage.getEmail())
                || isBlank(contactMessage.getPhone())
                || isBlank(contactMessage.getSubject())
                || isBlank(contactMessage.getMessage())) {

            return ResponseEntity.badRequest()
                    .body("Please fill in all fields.");
        }

        if (!contactMessage.getEmail().matches(
                "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")) {
            return ResponseEntity.badRequest()
                    .body("Please enter a valid email address.");
        }

        if (!contactMessage.getPhone().matches("\\d{10}")) {
            return ResponseEntity.badRequest()
                    .body("Please enter a valid 10-digit mobile number.");
        }

        contactMessage.setFullName(contactMessage.getFullName().trim());
        contactMessage.setEmail(contactMessage.getEmail().trim());
        contactMessage.setPhone(contactMessage.getPhone().trim());
        contactMessage.setSubject(contactMessage.getSubject().trim());
        contactMessage.setMessage(contactMessage.getMessage().trim());

        contactMessageRepository.save(contactMessage);

        return ResponseEntity.ok("Your message has been sent successfully.");
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}