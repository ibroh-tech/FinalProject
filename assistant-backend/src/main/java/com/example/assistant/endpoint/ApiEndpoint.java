package com.example.assistant.endpoint;

import com.example.assistant.project.Project;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
        name = "api_endpoints",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_api_endpoints_project_method_path",
                columnNames = {"project_id", "method", "path"}),
        indexes = @Index(name = "idx_api_endpoints_project", columnList = "project_id"))
public class ApiEndpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false, length = 10)
    private String method;

    @Column(nullable = false, length = 1000)
    private String path;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String parametersJson;

    @Column(columnDefinition = "TEXT")
    private String requestSchemaJson;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String requiredFieldsJson;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String responseStatusesJson;

    protected ApiEndpoint() {
    }

    public ApiEndpoint(Project project, String method, String path, String parametersJson,
                       String requestSchemaJson, String requiredFieldsJson, String responseStatusesJson) {
        this.project = project;
        this.method = method;
        this.path = path;
        this.parametersJson = parametersJson;
        this.requestSchemaJson = requestSchemaJson;
        this.requiredFieldsJson = requiredFieldsJson;
        this.responseStatusesJson = responseStatusesJson;
    }

    public Long getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public String getParametersJson() {
        return parametersJson;
    }

    public String getRequestSchemaJson() {
        return requestSchemaJson;
    }

    public String getRequiredFieldsJson() {
        return requiredFieldsJson;
    }

    public String getResponseStatusesJson() {
        return responseStatusesJson;
    }
}
