package com.smartcampus.notification.service;

import com.smartcampus.notification.domain.NotificationCategory;
import com.smartcampus.notification.domain.NotificationChannel;
import com.smartcampus.notification.dto.NotificationDtos.NotificationPreferenceItemDto;
import com.smartcampus.notification.dto.NotificationDtos.UpdatePreferenceItemRequest;
import com.smartcampus.notification.dto.NotificationDtos.UpdatePreferencesRequest;
import com.smartcampus.notification.persistence.entity.NotificationPreferenceEntity;
import com.smartcampus.notification.persistence.repository.NotificationPreferenceJpaRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationPreferenceService {

    private final NotificationPreferenceJpaRepository preferenceRepository;
    private final Clock clock;

    public NotificationPreferenceService(NotificationPreferenceJpaRepository preferenceRepository, Clock clock) {
        this.preferenceRepository = preferenceRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<NotificationPreferenceItemDto> getUserPreferences(UUID userId) {
        Map<String, Boolean> stored = new HashMap<>();
        for (NotificationPreferenceEntity pref : preferenceRepository.findByUserId(userId)) {
            stored.put(pref.getChannel().name() + ":" + pref.getEventCategory().name(), pref.isEnabled());
        }

        List<NotificationPreferenceItemDto> out = new ArrayList<>();
        for (NotificationCategory cat : NotificationCategory.values()) {
            boolean mandatory = (cat == NotificationCategory.SECURITY);
            for (NotificationChannel ch : NotificationChannel.values()) {
                boolean enabled = mandatory || stored.getOrDefault(ch.name() + ":" + cat.name(), true);
                out.add(new NotificationPreferenceItemDto(ch, cat, enabled, mandatory));
            }
        }
        return out;
    }

    @Transactional
    public List<NotificationPreferenceItemDto> updatePreferences(UUID userId, UpdatePreferencesRequest req) {
        for (UpdatePreferenceItemRequest item : req.preferences()) {
            if (item.category() == NotificationCategory.SECURITY) {
                continue; // Mandatory security communications cannot be disabled
            }
            NotificationPreferenceEntity entity = preferenceRepository
                    .findByUserIdAndChannelAndEventCategory(userId, item.channel(), item.category())
                    .orElseGet(() -> new NotificationPreferenceEntity(
                            UUID.randomUUID(), userId, item.channel(), item.category(), item.enabled(), clock.instant()));
            entity.setEnabled(item.enabled(), clock.instant());
            preferenceRepository.save(entity);
        }
        return getUserPreferences(userId);
    }

    @Transactional(readOnly = true)
    public boolean isChannelEnabled(UUID userId, NotificationChannel channel, NotificationCategory category) {
        if (category == NotificationCategory.SECURITY) {
            return true;
        }
        return preferenceRepository.findByUserIdAndChannelAndEventCategory(userId, channel, category)
                .map(NotificationPreferenceEntity::isEnabled)
                .orElse(true);
    }
}
