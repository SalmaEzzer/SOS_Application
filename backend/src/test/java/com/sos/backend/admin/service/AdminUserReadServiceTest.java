package com.sos.backend.admin.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.sos.backend.admin.dto.AdminUserResponse;
import com.sos.backend.common.PageResponse;
import com.sos.backend.exception.ApiException;
import com.sos.backend.user.entity.User;
import com.sos.backend.user.entity.UserStatus;
import com.sos.backend.user.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.mockito.ArgumentMatchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;

class AdminUserReadServiceTest {
    private UserRepository users;
    private AdminUserReadService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        service = new AdminUserReadService(users);
    }

    @Test
    void returnsPagedUsersWithMetadata() {
        User user = new User("one@example.test", "hash", "One", "fr-MA");
        when(users.findAll(ArgumentMatchers.<Specification<User>>any(), ArgumentMatchers.<Pageable>any()))
                .thenReturn(new PageImpl<>(List.of(user), PageRequest.of(0, 20), 21));

        PageResponse<AdminUserResponse> result = service.list(null, null, 0, 20, null);

        assertEquals(1, result.content().size());
        assertEquals(21, result.page().totalElements());
        assertEquals(2, result.page().totalPages());
        assertTrue(result.page().hasNext());
        verify(users).findAll(ArgumentMatchers.<Specification<User>>any(), ArgumentMatchers.<Pageable>argThat(pageable -> pageable.getPageNumber() == 0
                && pageable.getPageSize() == 20 && pageable.getSort().getOrderFor("createdAt").isDescending()));
    }

    @Test
    void passesStatusAndSearchSpecificationAndRequestedPaginationAndSort() {
        when(users.findAll(ArgumentMatchers.<Specification<User>>any(), ArgumentMatchers.<Pageable>any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(2, 10), 0));

        service.list(UserStatus.SUSPENDED, " alice ", 2, 10, "status,asc");

        verify(users).findAll(ArgumentMatchers.<Specification<User>>any(), ArgumentMatchers.<Pageable>argThat(pageable -> pageable.getPageNumber() == 2
                && pageable.getPageSize() == 10 && pageable.getSort().getOrderFor("status").isAscending()));
    }

    @Test
    void returnsEmptyPageWithoutInventingRows() {
        when(users.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));
        PageResponse<AdminUserResponse> result = service.list(null, "absent", 0, 20, "createdAt,desc");
        assertTrue(result.content().isEmpty());
        assertEquals(0, result.page().totalElements());
        verify(users).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void rejectsUnknownSortFieldOrDirection() {
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.list(null, null, 0, 20, "passwordHash,desc")).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class,
                () -> service.list(null, null, 0, 20, "createdAt,sideways")).getStatus());
        verifyNoInteractions(users);
    }

    @Test
    void getsUserOrReturnsNotFound() {
        UUID id = UUID.randomUUID();
        User user = new User("one@example.test", "hash", "One", "fr-MA");
        when(users.findById(id)).thenReturn(Optional.of(user));
        assertEquals("one@example.test", service.get(id).email());

        when(users.findById(id)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> service.get(id)).getStatus());
    }
}
