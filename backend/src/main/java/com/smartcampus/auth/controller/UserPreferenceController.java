package com.smartcampus.auth.controller;

import com.smartcampus.auth.persistence.entity.UserPreferenceEntity;
import com.smartcampus.auth.persistence.repository.UserPreferenceJpaRepository;
import com.smartcampus.common.api.ApiError;
import com.smartcampus.common.api.ApiResponse;
import com.smartcampus.security.SmartCampusUserDetails;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated user appearance preference persistence (7 palettes + Light/Dark/System).
 */
@RestController
@RequestMapping("/api/v1/preferences")
public class UserPreferenceController {

    private static final Set<String> ALLOWED_PALETTES = Set.of(
            "deep-teal", "arctic-glass", "sunset-glass", "obsidian-champagne",
            "forest-bloom", "ink-coral", "jet-cherry"
    );
    private static final Set<String> ALLOWED_THEMES = Set.of("light", "dark", "system");

    private final UserPreferenceJpaRepository preferenceRepository;
    private final Clock clock;

    public UserPreferenceController(UserPreferenceJpaRepository preferenceRepository, Clock clock) {
        this.preferenceRepository = preferenceRepository;
        this.clock = clock;
    }

    public record PreferencePayload(
            @NotBlank String palette,
            @NotBlank String themeMode
    ) {}

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<PreferencePayload>> getMyPreferences(
            @AuthenticationPrincipal SmartCampusUserDetails principal
    ) {
        UserPreferenceEntity prefs = preferenceRepository.findById(principal.getUserId())
                .orElse(new UserPreferenceEntity(principal.getUserId(), "deep-teal", "light", clock.instant()));
        return ResponseEntity.ok(ApiResponse.ok(
                new PreferencePayload(prefs.getPalette(), prefs.getThemeMode()),
                clock.instant()
        ));
    }

    @PutMapping("/me")
    public ResponseEntity<?> updateMyPreferences(
            @AuthenticationPrincipal SmartCampusUserDetails principal,
            @Valid @RequestBody PreferencePayload request
    ) {
        if (!ALLOWED_PALETTES.contains(request.palette()) || !ALLOWED_THEMES.contains(request.themeMode())) {
            return ResponseEntity.badRequest().body(ApiError.of(
                    "INVALID_PREFERENCE",
                    "Unsupported palette or theme mode",
                    List.of(),
                    clock.instant()
            ));
        }

        UserPreferenceEntity entity = preferenceRepository.findById(principal.getUserId())
                .orElseGet(() -> new UserPreferenceEntity(principal.getUserId(), request.palette(), request.themeMode(), clock.instant()));
        entity.update(request.palette(), request.themeMode(), clock.instant());
        preferenceRepository.save(entity);

        return ResponseEntity.ok(ApiResponse.ok(
                new PreferencePayload(entity.getPalette(), entity.getThemeMode()),
                clock.instant()
        ));
    }
}
