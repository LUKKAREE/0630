package com.camppa.service;

import com.camppa.entity.ActivityLog;
import com.camppa.entity.User;
import com.camppa.repository.ActivityLogRepository;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ActivityLogService {
    private final ActivityLogRepository activityLogRepository;

    public ActivityLogService(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    public void record(User actor, String action, String targetType, Long targetId, String detail) {
        activityLogRepository.save(new ActivityLog(actor, action, targetType, targetId, detail));
    }

    public List<Map<String, Object>> recent() {
        return activityLogRepository.findTop100ByOrderByCreatedAtDesc().stream().map(log -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", log.getId());
            map.put("actorId", log.getActor() == null ? 0 : log.getActor().getId());
            map.put("actorName", log.getActor() == null ? "system" : log.getActor().getUsername());
            map.put("action", log.getAction());
            map.put("targetType", log.getTargetType());
            map.put("targetId", log.getTargetId());
            map.put("detail", log.getDetail());
            map.put("createdAt", log.getCreatedAt());
            return map;
        }).toList();
    }
}
