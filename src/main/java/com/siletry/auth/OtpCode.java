package com.siletry.auth;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** A one-time code sent by email and/or WhatsApp for login, signup or a password reset. Only the hash is stored. */
@Entity
@Table(name = "otp_code", indexes = @Index(name = "idx_otp_phone", columnList = "phone,created_at"))
@Getter
@Setter
public class OtpCode {

    public enum Purpose { LOGIN, SIGNUP, RESET_PASSWORD }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Random public id the client sends back with the code. */
    @Column(nullable = false, unique = true, length = 40)
    private String ticket;

    /** Mobile (digits) the code is for, or "email:<address>" for logins with no mobile. Also the rate-limit key. */
    @Column(nullable = false)
    private String phone;

    /** Email the code was sent to, if any. */
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Purpose purpose;

    @Column(name = "code_hash", nullable = false)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(name = "consumed_at")
    private LocalDateTime consumedAt;

    /** LOGIN / RESET_PASSWORD: the user id. SIGNUP: JSON with the signup form (password already hashed). */
    @Column(columnDefinition = "text")
    private String payload;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
