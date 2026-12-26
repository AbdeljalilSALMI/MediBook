package com.medibook.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.medibook.enums.*;

public final class Api {
    private Api() {}
    public record Register(@NotBlank @Size(max=100) String firstName,
                           @NotBlank @Size(max=100) String lastName,
                           @NotBlank @Email @Size(max=255) String email,
                           @NotBlank @Pattern(regexp="(?=.*[0-9])[+0-9 ()-]{6,30}") String phone,
                           @NotBlank @Size(min=8,max=72) String password) {}
    public record DoctorRegister(@NotBlank @Size(max=100) String firstName,
                                 @NotBlank @Size(max=100) String lastName,
                                 @NotBlank @Email @Size(max=255) String email,
                                 @NotBlank @Pattern(regexp="(?=.*[0-9])[+0-9 ()-]{6,30}") String phone,
                                 @NotBlank @Size(min=8,max=72) String password,
                                 @NotNull @Positive Long specialtyId,
                                 @NotBlank @Size(max=50) String licenseNumber,
                                 @NotBlank @Size(max=255) String professionalAddress,
                                 @NotBlank @Size(max=100) String city,
                                 @NotNull @PositiveOrZero @Digits(integer=8,fraction=2) BigDecimal consultationPrice,
                                 @NotNull @Min(0) @Max(70) Integer yearsOfExperience,
                                 @Size(max=2000) String biography) {}
    public record DoctorAccountView(Long id, String firstName, String lastName, String email, String phone,
                                    String specialty, String licenseNumber, String professionalAddress, String city,
                                    BigDecimal consultationPrice, Integer yearsOfExperience, String biography,
                                    ApprovalStatus status, boolean enabled, Instant createdAt) {}
    public record DoctorAccounts(List<DoctorAccountView> content, int totalPages, long totalElements) {}
    public record PatientView(Long id, String firstName, String lastName, String email, String phone,
                              String city, boolean enabled, Instant createdAt) {}
    public record Patients(List<PatientView> content, int totalPages, long totalElements) {}
    public record AdminStats(long pendingDoctors, long activeDoctors, long patients) {}
    public record Login(@NotBlank @Email @Size(max=255) String email, @NotBlank @Size(max=72) String password) {}
    public record Account(Long id, String firstName, String lastName, String email, Set<Role> roles) {}
    public record Token(String token, Set<Role> roles) {}
    public record SpecialtyView(Long id, String name) {}
    public record Card(Long id, String name, String specialty, String city, String profileImage,
                       Integer yearsOfExperience, BigDecimal consultationPrice) {}
    public record Profile(Card doctor, String biography, String professionalAddress) {}
    public record Results(List<Card> content, int totalPages, long totalElements) {}
    public record AppointmentView(Long id, Instant start, Instant end, AppointmentStatus status,
                                  BigDecimal consultationPrice, Card doctor, String cancellationReason) {}
    public record Appointments(List<AppointmentView> content, int totalPages, long totalElements) {}
    public record AvailabilityView(Long id, Integer dayOfWeek, String startTime, String endTime,
                                   Integer slotDurationMinutes, LocalDate validFrom, LocalDate validUntil) {}
    public record AvailabilityForm(@NotNull @Min(1) @Max(7) Integer dayOfWeek,
                                   @NotBlank @Pattern(regexp="([01][0-9]|2[0-3]):[0-5][0-9]") String startTime,
                                   @NotBlank @Pattern(regexp="([01][0-9]|2[0-3]):[0-5][0-9]") String endTime,
                                   @NotNull @Min(5) @Max(240) Integer slotDurationMinutes,
                                   LocalDate validFrom, LocalDate validUntil) {}
    public record BlockedPeriodView(Long id, Instant start, Instant end, String reason) {}
    public record BlockedPeriodForm(@NotBlank String start, @NotBlank String end,
                                    @Size(max=255) String reason) {}
    public record AvailabilityBoard(List<AvailabilityView> availabilities, List<BlockedPeriodView> blockedPeriods) {}
    public record SlotView(Instant start, Instant end) {}
    public record SlotDay(LocalDate date, List<SlotView> slots) {}
    public record DoctorSlots(Long doctorId, String zone, List<SlotDay> days) {}
    public record SpecialtyAdminView(Long id, String name, String description, boolean active, long doctors) {}
    public record SpecialtyForm(@NotBlank @Size(max=150) String name,
                                @Size(max=2000) String description, Boolean active) {}
    public record PatientChoice(Long id, String firstName, String lastName, String email) {}
    public record SecretaryAppointmentForm(@NotNull @Positive Long doctorId,
                                           @NotNull @Positive Long patientId,
                                           @NotBlank @Size(max=40) String start) {}
    public record Problem(int status, String message, Map<String,String> errors) {}
}
