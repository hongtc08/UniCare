package com.unicare.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * Entity đại diện cho bảng medical_checkups (Phiếu tư vấn tâm lý gắn với lịch hẹn).
 */
@Entity
@Table(name = "medical_checkups")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MedicalCheckup {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "checkup_code", nullable = false, unique = true, length = 12)
    private String checkupCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", referencedColumnName = "user_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "staff_id", referencedColumnName = "user_id", nullable = false)
    private MedicalStaff staff;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id", nullable = false, unique = true)
    private Appointment appointment;

    @Column(name = "checkup_type", nullable = false, length = 30)
    @Builder.Default
    private String checkupType = "PSYCHOLOGICAL";

    @Column(name = "symptoms", columnDefinition = "TEXT")
    private String symptoms;

    @Column(name = "diagnosis_notes", columnDefinition = "TEXT")
    private String diagnosisNotes;

    @Column(name = "treatment_suggestions", columnDefinition = "TEXT")
    private String treatmentSuggestions;

    @Column(name = "priority_level", length = 20)
    private String priorityLevel;

    @Column(name = "school_support_suggestion", columnDefinition = "TEXT")
    private String schoolSupportSuggestion;

    @Column(name = "ctsv_verified_at")
    private OffsetDateTime ctsvVerifiedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ctsv_verified_by", referencedColumnName = "user_id")
    private User ctsvVerifiedBy;

    @Column(name = "ctsv_note", columnDefinition = "TEXT")
    private String ctsvNote;

    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private String status = "DRAFT";

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private OffsetDateTime createdAt = OffsetDateTime.now(VIETNAM_ZONE);

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @OneToOne(mappedBy = "medicalCheckup", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private TransferRecord transferRecord;

    public boolean isCompleted() {
        return "COMPLETED".equalsIgnoreCase(this.status);
    }

    public boolean isEditable() {
        return !isCompleted();
    }

    public void markCompleted(OffsetDateTime completedTime) {
        this.status = "COMPLETED";
        this.completedAt = completedTime != null ? completedTime : OffsetDateTime.now(VIETNAM_ZONE);
    }

    public boolean isCtsvVerified() {
        return this.ctsvVerifiedAt != null;
    }

    public void markCtsvVerified(User verifier, String note, OffsetDateTime verifiedTime) {
        this.ctsvVerifiedBy = verifier;
        this.ctsvNote = note;
        this.ctsvVerifiedAt = verifiedTime != null ? verifiedTime : OffsetDateTime.now(VIETNAM_ZONE);
    }

    @PrePersist
    public void prePersist() {
        if (this.createdAt == null) {
            this.createdAt = OffsetDateTime.now(VIETNAM_ZONE);
        }
        if (this.status == null || this.status.isBlank()) {
            this.status = "DRAFT";
        }
        if (this.checkupType == null || this.checkupType.isBlank()) {
            this.checkupType = "PSYCHOLOGICAL";
        }
    }
}
