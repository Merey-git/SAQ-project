package kz.narxoz.saq.repository;

import kz.narxoz.saq.entity.Role;
import kz.narxoz.saq.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByRole(Role role);

    /** Поиск для админ-панели: по почте или имени (q = "" — без фильтра), с необязательным фильтром по роли. */
    @Query("""
            select u from User u
            where (lower(u.email) like concat('%', :q, '%') or lower(u.fullName) like concat('%', :q, '%'))
              and (:role is null or u.role = :role)""")
    Page<User> search(@Param("q") String q, @Param("role") Role role, Pageable pageable);
}
