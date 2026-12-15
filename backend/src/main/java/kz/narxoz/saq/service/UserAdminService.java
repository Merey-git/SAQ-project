package kz.narxoz.saq.service;

import kz.narxoz.saq.dto.AdminDtos.UserUpdateRequest;
import kz.narxoz.saq.dto.AuthDtos.UserResponse;
import kz.narxoz.saq.dto.PageResponse;
import kz.narxoz.saq.entity.Role;
import kz.narxoz.saq.entity.User;
import kz.narxoz.saq.exception.ApiException;
import kz.narxoz.saq.repository.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Управление пользователями (только ADMIN). Администратор не может понизить, заблокировать
 * или удалить сам себя — иначе система может остаться без администратора.
 */
@Service
public class UserAdminService {

    private final UserRepository users;

    public UserAdminService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(String q, Role role, Pageable pageable) {
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return PageResponse.of(users.search(query, role, pageable), AuthService::toResponse);
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return AuthService.toResponse(load(id));
    }

    @Transactional
    public UserResponse update(Long id, UserUpdateRequest request, Long currentAdminId) {
        if (request.role() == null && request.enabled() == null) {
            throw ApiException.badRequest("Передайте role или enabled");
        }
        User user = load(id);
        if (user.getId().equals(currentAdminId)) {
            throw ApiException.conflict("Нельзя менять роль или блокировать свою учётную запись");
        }
        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.enabled() != null) {
            user.setEnabled(request.enabled());
        }
        return AuthService.toResponse(user);
    }

    @Transactional
    public void delete(Long id, Long currentAdminId) {
        User user = load(id);
        if (user.getId().equals(currentAdminId)) {
            throw ApiException.conflict("Нельзя удалить свою учётную запись");
        }
        // жалобы пользователя удаляются каскадно (ON DELETE CASCADE), проверки остаются без автора
        users.delete(user);
    }

    private User load(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("Пользователь"));
    }
}
