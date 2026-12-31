package com.mosaic.backend.appointment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    Optional<Appointment> findByIdAndCompanyId(Long id, Long companyId);

    List<Appointment> findByCompanyIdAndStartsAtGreaterThanEqualAndStartsAtLessThanOrderByStartsAtAsc(
            Long companyId, LocalDateTime from, LocalDateTime to);

    List<Appointment> findByCompanyIdAndAssignedUserIdAndStatusAndStartsAtGreaterThanEqualAndStartsAtLessThan(
            Long companyId, Long assignedUserId, AppointmentStatus status, LocalDateTime from, LocalDateTime to);
}