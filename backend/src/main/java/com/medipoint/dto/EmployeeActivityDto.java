package com.medipoint.dto;

import com.medipoint.model.EmployeeActivity;
import java.time.LocalDateTime;

public class EmployeeActivityDto {
    private Long id;
    private Long userId;
    private String userName;
    private String userEmail;
    private String userRole;
    private String action;
    private String module;
    private String description;
    private String referenceId;
    private LocalDateTime createdAt;

    public EmployeeActivityDto() {}

    public static EmployeeActivityDto fromEntity(EmployeeActivity a) {
        if (a == null) return null;
        EmployeeActivityDto dto = new EmployeeActivityDto();
        dto.setId(a.getId());
        dto.setUserId(a.getUser() != null ? a.getUser().getId() : null);
        dto.setUserName(a.getUserName());
        dto.setUserEmail(a.getUserEmail());
        dto.setUserRole(a.getUserRole());
        dto.setAction(a.getAction());
        dto.setModule(a.getModule());
        dto.setDescription(a.getDescription());
        dto.setReferenceId(a.getReferenceId());
        dto.setCreatedAt(a.getCreatedAt());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String getUserRole() { return userRole; }
    public void setUserRole(String userRole) { this.userRole = userRole; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getModule() { return module; }
    public void setModule(String module) { this.module = module; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
