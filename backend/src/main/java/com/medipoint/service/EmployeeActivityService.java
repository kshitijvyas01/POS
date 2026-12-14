package com.medipoint.service;

import com.medipoint.dto.EmployeeActivityDto;
import com.medipoint.model.EmployeeActivity;
import com.medipoint.model.User;
import com.medipoint.repository.EmployeeActivityRepository;
import com.medipoint.repository.UserRepository;
import com.medipoint.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmployeeActivityService {

    private static final Logger logger = LoggerFactory.getLogger(EmployeeActivityService.class);

    private final EmployeeActivityRepository activityRepository;
    private final UserRepository userRepository;

    public EmployeeActivityService(EmployeeActivityRepository activityRepository,
                                   UserRepository userRepository) {
        this.activityRepository = activityRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void log(User user, String action, String module, String description, String referenceId) {
        try {
            EmployeeActivity activity = new EmployeeActivity(
                    user,
                    user != null ? user.getFullName() : "System",
                    user != null ? user.getEmail() : "system@medipoint.com",
                    user != null && user.getRole() != null ? user.getRole().name() : "SYSTEM",
                    action,
                    module,
                    description,
                    referenceId
            );
            activityRepository.save(activity);
        } catch (Exception ex) {
            logger.warn("Unable to record employee activity [{}]: {}", action, ex.getMessage());
        }
    }

    @Transactional
    public void log(UserPrincipal principal, String action, String module, String description, String referenceId) {
        User user = null;
        if (principal != null && principal.getId() != null) {
            user = userRepository.findById(principal.getId()).orElse(null);
        }
        if (user != null) {
            log(user, action, module, description, referenceId);
        } else {
            try {
                EmployeeActivity activity = new EmployeeActivity(
                        null,
                        principal != null ? principal.getFullName() : "System",
                        principal != null ? principal.getUsername() : "system",
                        principal != null && principal.getRole() != null ? principal.getRole().name() : "SYSTEM",
                        action,
                        module,
                        description,
                        referenceId
                );
                activityRepository.save(activity);
            } catch (Exception ex) {
                logger.warn("Unable to record employee activity [{}]: {}", action, ex.getMessage());
            }
        }
    }

    @Transactional
    public void logByUsername(String username, String action, String module, String description, String referenceId) {
        User user = null;
        if (username != null && !username.isBlank()) {
            user = userRepository.findByEmailIgnoreCase(username.trim()).orElse(null);
        }
        if (user != null) {
            log(user, action, module, description, referenceId);
        } else {
            try {
                EmployeeActivity activity = new EmployeeActivity(
                        null,
                        username != null ? username : "System",
                        username,
                        "SYSTEM",
                        action,
                        module,
                        description,
                        referenceId
                );
                activityRepository.save(activity);
            } catch (Exception ex) {
                logger.warn("Unable to record employee activity [{}]: {}", action, ex.getMessage());
            }
        }
    }

    @Transactional(readOnly = true)
    public Page<EmployeeActivityDto> getActivities(Long userId, String module, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        String cleanModule = (module != null && !module.isBlank()) ? module.trim() : null;
        return activityRepository.findFiltered(userId, cleanModule, pageable)
                .map(EmployeeActivityDto::fromEntity);
    }
}
