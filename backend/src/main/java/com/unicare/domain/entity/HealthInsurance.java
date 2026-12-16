package com.unicare.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/**
 * Entity đại diện cho bảng health_insurances (Thẻ Bảo hiểm Y tế của sinh viên)
 */
@Entity
@Table(name = "health_insurances")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HealthInsurance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "card_number", nullable = false, unique = true, length = 15)
    private String cardNumber;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", referencedColumnName = "user_id", nullable = false, unique = true)
    private Student student;

    @Column(name = "effective_date", nullable = false)
    private LocalDate effectiveDate;

    @Column(name = "expiration_date", nullable = false)
    private LocalDate expirationDate;

    @Column(name = "initial_hospital", nullable = false, length = 150)
    private String initialHospital;

    @Column(name = "issue_at", length = 150)
    private String issueAt;

    @Column(name = "card_image_url", length = 500)
    private String cardImageUrl;

    public HealthInsurance(String cardNumber, Student student, LocalDate effectiveDate, LocalDate expirationDate,
            String initialHospital, String issueAt) {
        this.cardNumber = cardNumber;
        this.student = student;
        this.effectiveDate = effectiveDate;
        this.expirationDate = expirationDate;
        this.initialHospital = initialHospital;
        this.issueAt = issueAt;
    }
}
