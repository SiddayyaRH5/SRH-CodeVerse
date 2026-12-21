package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.username = :username")
    Optional<User> findByUsernameForUpdate(@Param("username") String username);
    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
    long countByRole(Role role);
    boolean existsByRole(Role role);
    List<User> findByRole_NameIn(Collection<String> roleNames);

    @Query("""
            select u from User u
            where upper(u.role.name) in :roles
              and (:status = '' or upper(coalesce(u.accountStatus, 'ACTIVE')) = upper(:status))
              and (:q = '' or lower(u.username) like lower(concat('%', :q, '%'))
                           or lower(u.email) like lower(concat('%', :q, '%'))
                           or lower(coalesce(u.fullName, '')) like lower(concat('%', :q, '%')))
            order by u.createdAt desc, u.id desc
            """)
    Page<User> searchByRoles(@Param("roles") Collection<String> roles,
                             @Param("status") String status,
                             @Param("q") String q,
                             Pageable pageable);
}