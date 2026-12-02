package com.example.assistant.endpoint;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApiEndpointRepository extends JpaRepository<ApiEndpoint, Long> {

    @Modifying
    @Query("delete from ApiEndpoint endpoint where endpoint.project.id = :projectId")
    void deleteByProjectId(@Param("projectId") Long projectId);

    List<ApiEndpoint> findByProjectIdOrderByPathAscMethodAsc(Long projectId);
}
