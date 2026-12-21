package com.unicare.domain.repository;

import com.unicare.domain.entity.Appointment;
import com.unicare.domain.entity.MedicalCheckup;
import com.unicare.domain.entity.Shift;
import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.ServiceType;
import com.unicare.domain.enums.ShiftStatus;
import com.unicare.domain.enums.UserStatus;
import com.unicare.infrastructure.security.CustomUserDetailsService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomRepositoryQueryImplTest {

    @Mock
    private EntityManager entityManager;

    @Mock
    private TypedQuery<Appointment> appointmentQuery;

    @Mock
    private TypedQuery<Shift> shiftQuery;

    @Mock
    private TypedQuery<MedicalCheckup> checkupQuery;

    @Mock
    private UserRepository userRepository;

    @Test
    @DisplayName("AppointmentRepositoryCustomImpl: ghép JPQL động đầy đủ bộ lọc và khi bỏ trống bộ lọc")
    void appointmentRepositoryCustom_AllAndEmptyFilters() {
        AppointmentRepositoryCustomImpl impl = new AppointmentRepositoryCustomImpl();
        ReflectionTestUtils.setField(impl, "entityManager", entityManager);

        Appointment sample = new Appointment();
        when(entityManager.createQuery(anyString(), eq(Appointment.class))).thenReturn(appointmentQuery);
        when(appointmentQuery.setParameter(anyString(), any())).thenReturn(appointmentQuery);
        when(appointmentQuery.getResultList()).thenReturn(List.of(sample));

        LocalDate today = LocalDate.of(2026, 12, 21);
        LocalTime time = LocalTime.of(8, 0);

        assertThat(impl.searchByStaffIdWithDetails(10L, today, ServiceType.TU_VAN_TAM_LY, "CONFIRMED")).hasSize(1);
        assertThat(impl.searchByStaffIdWithDetails(10L, null, null, null)).hasSize(1);
        assertThat(impl.searchByStaffIdWithDetails(10L, null, null, "   ")).hasSize(1);

        assertThat(impl.searchForAdminWithDetails("LH26", 10L, 1, today, time, "CONFIRMED")).hasSize(1);
        assertThat(impl.searchForAdminWithDetails(null, null, null, null, null, null)).hasSize(1);
        assertThat(impl.searchForAdminWithDetails("   ", null, null, null, null, "   ")).hasSize(1);
    }

    @Test
    @DisplayName("ShiftRepositoryCustomImpl: ghép JPQL động đầy đủ bộ lọc và khi bỏ trống bộ lọc")
    void shiftRepositoryCustom_AllAndEmptyFilters() {
        ShiftRepositoryCustomImpl impl = new ShiftRepositoryCustomImpl();
        ReflectionTestUtils.setField(impl, "entityManager", entityManager);

        Shift sample = new Shift();
        when(entityManager.createQuery(anyString(), eq(Shift.class))).thenReturn(shiftQuery);
        when(shiftQuery.setParameter(anyString(), any())).thenReturn(shiftQuery);
        when(shiftQuery.getResultList()).thenReturn(List.of(sample));

        LocalDate today = LocalDate.of(2026, 12, 21);

        assertThat(impl.searchShiftsWithDoctor(
                today, today.minusDays(1), today.plusDays(1), 10L, ServiceType.TU_VAN_TAM_LY, ShiftStatus.OPEN, "P.102"
        )).hasSize(1);
        assertThat(impl.searchShiftsWithDoctor(null, null, null, null, null, null, null)).hasSize(1);
        assertThat(impl.searchShiftsWithDoctor(null, null, null, null, null, null, "   ")).hasSize(1);
    }

    @Test
    @DisplayName("MedicalCheckupRepositoryCustomImpl: ghép JPQL động theo verified và priorityLevel")
    void medicalCheckupRepositoryCustom_AllBranches() {
        MedicalCheckupRepositoryCustomImpl impl = new MedicalCheckupRepositoryCustomImpl();
        ReflectionTestUtils.setField(impl, "entityManager", entityManager);

        MedicalCheckup sample = new MedicalCheckup();
        when(entityManager.createQuery(anyString(), eq(MedicalCheckup.class))).thenReturn(checkupQuery);
        when(checkupQuery.setParameter(anyString(), any())).thenReturn(checkupQuery);
        when(checkupQuery.getResultList()).thenReturn(List.of(sample));

        assertThat(impl.searchCompletedForCtsvWithDetails(true, "HIGH")).hasSize(1);
        assertThat(impl.searchCompletedForCtsvWithDetails(false, "")).hasSize(1);
        assertThat(impl.searchCompletedForCtsvWithDetails(null, null)).hasSize(1);
    }

    @Test
    @DisplayName("CustomUserDetailsService: tải thông tin xác thực qua findAuthUserByUsername")
    void customUserDetailsService_LoadsAuthUser() {
        CustomUserDetailsService service = new CustomUserDetailsService(userRepository);
        User authUser = new User(1L, "sv01", "pwd", "Sinh Viên", Role.SINH_VIEN, UserStatus.ACTIVE);
        when(userRepository.findAuthUserByUsername("sv01")).thenReturn(Optional.of(authUser));
        when(userRepository.findAuthUserByUsername("missing")).thenReturn(Optional.empty());

        UserDetails details = service.loadUserByUsername("sv01");
        assertThat(details.getUsername()).isEqualTo("sv01");

        assertThatThrownBy(() -> service.loadUserByUsername("missing"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
