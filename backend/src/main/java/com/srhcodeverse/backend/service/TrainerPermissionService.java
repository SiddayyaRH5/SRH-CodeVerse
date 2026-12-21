package com.srhcodeverse.backend.service;

import com.srhcodeverse.backend.entity.TrainerPermission;
import com.srhcodeverse.backend.entity.User;
import com.srhcodeverse.backend.repository.TrainerPermissionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class TrainerPermissionService {

    private final TrainerPermissionRepository repository;

    public TrainerPermissionService(TrainerPermissionRepository repository) {
        this.repository = repository;
    }

    public static boolean isAdminRole(User user) {
        String role = user == null || user.getRole() == null || user.getRole().getName() == null
                ? "" : user.getRole().getName().trim().toUpperCase(Locale.ROOT);
        return "ADMIN".equals(role) || "ORG_ADMIN".equals(role) || "SUPER_ADMIN".equals(role);
    }

    @Transactional(readOnly = true)
    public TrainerPermission effectivePermissions(User user) {
        if (isAdminRole(user)) {
            return TrainerPermission.builder()
                    .user(user)
                    .canCreateCourses(true)
                    .canPublishDirectly(true)
                    .canManageJobs(true)
                    .canManageAnnouncements(true)
                    .canManageCohorts(true)
                    .canExportStudents(true)
                    .build();
        }
        return repository.findByUser(user).orElseGet(() -> TrainerPermission.builder()
                .user(user)
                .canCreateCourses(true)
                .canPublishDirectly(true)
                .canManageJobs(false)
                .canManageAnnouncements(true)
                .canManageCohorts(true)
                .canExportStudents(true)
                .build());
    }

    public Map<String, Object> toMap(TrainerPermission p) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("canCreateCourses", p.isCanCreateCourses());
        out.put("canPublishDirectly", p.isCanPublishDirectly());
        out.put("canManageJobs", p.isCanManageJobs());
        out.put("canManageAnnouncements", p.isCanManageAnnouncements());
        out.put("canManageCohorts", p.isCanManageCohorts());
        out.put("canExportStudents", p.isCanExportStudents());
        out.put("updatedBy", p.getUpdatedBy());
        out.put("updatedAt", p.getUpdatedAt());
        return out;
    }
}
