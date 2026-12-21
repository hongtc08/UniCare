package com.unicare.domain.repository;

import com.unicare.domain.entity.User;
import com.unicare.domain.enums.Role;
import com.unicare.domain.enums.UserStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    @Query("SELECT new com.unicare.domain.entity.User(u.id, u.username, u.password, u.fullName, u.role, u.status) " +
           "FROM User u WHERE u.username = :username")
    Optional<User> findAuthUserByUsername(@Param("username") String username);

    boolean existsByUsername(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    List<User> findByRoleAndStatus(Role role, UserStatus status);

    @Query("SELECT DISTINCT u FROM User u " +
           "JOIN u.student s " +
           "JOIN s.academicClass ac " +
           "JOIN ac.faculty f " +
           "WHERE u.role = :role " +
           "AND u.status = :status " +
           "AND f.id IN :facultyIds")
    List<User> findStudentsByRoleAndStatusAndFacultyIds(@Param("role") Role role,
                                                        @Param("status") UserStatus status,
                                                        @Param("facultyIds") Collection<Integer> facultyIds);

    @Query("SELECT u FROM User u " +
       "LEFT JOIN FETCH u.student s " +
       "LEFT JOIN FETCH s.academicClass ac " +
       "LEFT JOIN FETCH ac.faculty f " +
       "LEFT JOIN FETCH u.medicalStaff ms " +
       "LEFT JOIN FETCH u.managementStaff mgs " +
       "WHERE (:search = '' OR " +
       "LOWER(u.username) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
       "LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))) AND " +
       "(:role IS NULL OR u.role = :role) AND " +
       "(:status IS NULL OR u.status = :status) " +
       "ORDER BY u.id DESC")
    List<User> searchUsers(@Param("search") String search,
                           @Param("role") Role role,
                           @Param("status") UserStatus status);
}
