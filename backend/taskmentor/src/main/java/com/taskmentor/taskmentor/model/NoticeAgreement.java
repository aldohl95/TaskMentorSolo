package com.taskmentor.taskmentor.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "notice_agreements")
public class NoticeAgreement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "agreement_id")
    private Long agreementId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "notice_version", nullable = false)
    private int noticeVersion;

    @Column(name = "agreed_at", nullable = false)
    private Instant agreedAt;

    protected NoticeAgreement() {
    }

    public NoticeAgreement(Long userId, int noticeVersion, Instant agreedAt) {
        this.userId = userId;
        this.noticeVersion = noticeVersion;
        this.agreedAt = agreedAt;
    }
}
