package com.unicare.domain.repository;

import com.unicare.domain.entity.Handbook;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HandbookRepository extends JpaRepository<Handbook, Long> {

    /**
     * Tìm kiếm danh sách cẩm nang sức khỏe tinh thần kèm thông tin người đăng (tránh N+1 query).
     * Truyền chuỗi rỗng "" cho các bộ lọc không sử dụng để tương thích tốt với PostgreSQL.
     */
    @Query("SELECT h FROM Handbook h " +
           "JOIN FETCH h.publisher p " +
           "JOIN FETCH p.user u " +
           "WHERE (:keyword = '' OR " +
           "LOWER(h.title) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(h.content) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "AND (:topic = '' OR UPPER(h.topic) = UPPER(:topic)) " +
           "AND (:status = '' OR UPPER(h.status) = UPPER(:status)) " +
           "ORDER BY h.publishedAt DESC, h.id DESC")
    List<Handbook> searchHandbooks(
            @Param("keyword") String keyword,
            @Param("topic") String topic,
            @Param("status") String status
    );

    @Query("SELECT h FROM Handbook h " +
           "JOIN FETCH h.publisher p " +
           "JOIN FETCH p.user u " +
           "WHERE h.id = :id")
    Optional<Handbook> findByIdWithPublisher(@Param("id") Long id);
}
