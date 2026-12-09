package com.example.assistant.execution;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestExecutionRepository extends JpaRepository<TestExecution, Long> {

    @Query("""
            select execution from TestExecution execution
            join fetch execution.testCase testCase
            where testCase.project.id = :projectId
            order by execution.id asc
            """)
    List<TestExecution> findAllForProject(@Param("projectId") Long projectId);
}
