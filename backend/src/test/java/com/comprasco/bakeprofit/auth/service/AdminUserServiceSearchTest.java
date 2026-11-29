package com.comprasco.bakeprofit.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PagedModel;

import com.comprasco.bakeprofit.auth.dto.AdminUserResponse;
import com.comprasco.bakeprofit.auth.dto.AdminUserSearchCriteria;
import com.comprasco.bakeprofit.auth.entity.AuthProvider;
import com.comprasco.bakeprofit.auth.entity.Plan;
import com.comprasco.bakeprofit.auth.entity.Role;
import com.comprasco.bakeprofit.auth.entity.User;
import com.comprasco.bakeprofit.auth.exception.ForbiddenActionException;
import com.comprasco.bakeprofit.auth.exception.UserNotFoundException;
import com.comprasco.bakeprofit.auth.repository.UserRepository;

/** Listado y consulta de clientes (HU-44, decisión 3). */
@ExtendWith(MockitoExtension.class)
class AdminUserServiceSearchTest {

    private static final Long USER_ID = 5L;

    @Mock
    private UserRepository userRepository;
    @Mock
    private AdminAuditService auditService;

    private AdminUserService service;

    @BeforeEach
    void setUp() {
        service = new AdminUserService(userRepository, auditService);
    }

    private User account(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setName("Ana Pérez");
        user.setEmail("ana@correo.com");
        user.setRole(role);
        user.setActive(true);
        user.setPlan(Plan.FREE);
        user.setAuthProvider(AuthProvider.LOCAL);
        user.setRegistrationDate(LocalDateTime.of(2026, 11, 1, 9, 0));
        return user;
    }

    private Pageable searchWith(int page, int size) {
        when(userRepository.findAll(ArgumentMatchers.<Specification<User>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.search(AdminUserSearchCriteria.of(null, null, null), page, size);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(userRepository).findAll(ArgumentMatchers.<Specification<User>>any(), captor.capture());
        return captor.getValue();
    }

    @Test
    void elTamanoDePaginaNoPasaDelMaximo() {
        Pageable pageable = searchWith(0, 500);

        assertThat(pageable.getPageSize()).isEqualTo(AdminUserService.MAX_PAGE_SIZE);
    }

    @Test
    void unaPaginaOUnTamanoInvalidosSeAjustan() {
        Pageable pageable = searchWith(-3, 0);

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(1);
    }

    @Test
    void ordenaPorLosMasRecientesYDesempataPorId() {
        Pageable pageable = searchWith(0, 20);

        assertThat(pageable.getSort().getOrderFor("registrationDate").isDescending()).isTrue();
        assertThat(pageable.getSort().getOrderFor("id").isDescending()).isTrue();
    }

    @Test
    void devuelveLosDatosDelClienteSinContrasena() {
        when(userRepository.findAll(ArgumentMatchers.<Specification<User>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(account(USER_ID, Role.USER))));

        PagedModel<AdminUserResponse> result =
                service.search(AdminUserSearchCriteria.of("ana", true, Plan.FREE), 0, 20);

        assertThat(result.getContent()).hasSize(1);
        AdminUserResponse row = result.getContent().get(0);
        assertThat(row.id()).isEqualTo(USER_ID);
        assertThat(row.name()).isEqualTo("Ana Pérez");
        assertThat(row.email()).isEqualTo("ana@correo.com");
        assertThat(row.active()).isTrue();
        assertThat(row.plan()).isEqualTo(Plan.FREE);
    }

    @Test
    void consultaUnCliente() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(account(USER_ID, Role.USER)));

        AdminUserResponse response = service.findById(USER_ID);

        assertThat(response.id()).isEqualTo(USER_ID);
        assertThat(response.email()).isEqualTo("ana@correo.com");
    }

    @Test
    void consultarUnaCuentaInexistenteOEliminadaResponde404() {
        User deleted = account(USER_ID, Role.USER);
        deleted.setDeletedAt(OffsetDateTime.parse("2026-11-23T10:00:00Z"));
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(deleted));
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(USER_ID)).isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.findById(99L)).isInstanceOf(UserNotFoundException.class);
    }

    @Test
    void consultarUnaCuentaQueNoEsDeConsumidorResponde403() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(account(2L, Role.ADMIN)));

        assertThatThrownBy(() -> service.findById(2L)).isInstanceOf(ForbiddenActionException.class);
    }
}