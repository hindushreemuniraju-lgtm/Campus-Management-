package com.smartcampus.timetable.persistence.repository;

import com.smartcampus.timetable.domain.RoomType;
import com.smartcampus.timetable.persistence.entity.ClassroomEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClassroomJpaRepository extends JpaRepository<ClassroomEntity, UUID> {

    Optional<ClassroomEntity> findByRoomCodeIgnoreCase(String roomCode);

    boolean existsByRoomCodeIgnoreCase(String roomCode);

    long countByActiveTrue();

    List<ClassroomEntity> findByActiveTrueOrderByRoomCodeAsc();

    @Query("""
            SELECT c FROM ClassroomEntity c
            WHERE (:roomType IS NULL OR c.roomType = :roomType)
              AND (:active IS NULL OR c.active = :active)
              AND (:search IS NULL OR :search = ''
                   OR LOWER(c.roomCode) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.roomName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.building) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<ClassroomEntity> search(
            @Param("search") String search,
            @Param("roomType") RoomType roomType,
            @Param("active") Boolean active,
            Pageable pageable
    );
}
