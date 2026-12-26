package com.medibook.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.time.*;
import java.math.BigDecimal;
import com.medibook.enums.ApprovalStatus;

@Entity
@Table(name = "doctors")
public class Doctor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialty_id")
    private Specialty specialty;

    @Column(name = "biography", columnDefinition = "text")
    private String biography;

    @NotBlank
    @Column(name = "professional_address", nullable = false, length = 255)
    private String professionalAddress;

    @NotBlank
    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @PositiveOrZero
    @Column(name = "consultation_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal consultationPrice;

    @PositiveOrZero
    @Column(name = "years_of_experience", nullable = false)
    private Integer yearsOfExperience;

    @Column(name = "profile_image", length = 500)
    private String profileImage;

    @Positive
    @Column(name = "consultation_duration_minutes", nullable = false)
    private Integer consultationDurationMinutes = 30;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_status", nullable = false, length = 20)
    private ApprovalStatus approvalStatus = ApprovalStatus.APPROVED;

    @Column(name = "license_number", length = 50)
    private String licenseNumber;

    @org.hibernate.annotations.CreationTimestamp
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @org.hibernate.annotations.UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User value) { this.user = value; }
    public Specialty getSpecialty() { return specialty; }
    public void setSpecialty(Specialty value) { this.specialty = value; }
    public String getBiography() { return biography; }
    public void setBiography(String value) { this.biography = value; }
    public String getProfessionalAddress() { return professionalAddress; }
    public void setProfessionalAddress(String value) { this.professionalAddress = value; }
    public String getCity() { return city; }
    public void setCity(String value) { this.city = value; }
    public BigDecimal getConsultationPrice() { return consultationPrice; }
    public void setConsultationPrice(BigDecimal value) { this.consultationPrice = value; }
    public Integer getYearsOfExperience() { return yearsOfExperience; }
    public void setYearsOfExperience(Integer value) { this.yearsOfExperience = value; }
    public String getProfileImage() { return profileImage; }
    public void setProfileImage(String value) { this.profileImage = value; }
    public Integer getConsultationDurationMinutes() { return consultationDurationMinutes; }
    public void setConsultationDurationMinutes(Integer value) { this.consultationDurationMinutes = value; }
    public boolean getActive() { return active; }
    public void setActive(boolean value) { this.active = value; }
    public ApprovalStatus getApprovalStatus() { return approvalStatus; }
    public void setApprovalStatus(ApprovalStatus value) { this.approvalStatus = value; }
    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String value) { this.licenseNumber = value; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
