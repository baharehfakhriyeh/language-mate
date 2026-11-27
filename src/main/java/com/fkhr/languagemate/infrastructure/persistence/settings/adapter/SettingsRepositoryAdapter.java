package com.fkhr.languagemate.infrastructure.persistence.settings.adapter;

import com.fkhr.languagemate.application.settings.SettingsRepository;
import com.fkhr.languagemate.application.settings.model.Setting;
import com.fkhr.languagemate.infrastructure.persistence.entity.SettingEntity;
import com.fkhr.languagemate.infrastructure.persistence.settings.repository.JpaSettingsRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
@Transactional(readOnly = true)
public class SettingsRepositoryAdapter implements SettingsRepository {

    private final JpaSettingsRepository settingsRepository;

    public SettingsRepositoryAdapter(JpaSettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    @Override
    public Optional<Setting> findByKey(String key) {
        return settingsRepository.findById(key).map(this::toModel);
    }

    @Override
    public List<Setting> findAll() {
        return settingsRepository.findAllByOrderByKeyAsc().stream().map(this::toModel).toList();
    }

    @Override
    @Transactional
    public Setting save(Setting setting) {
        SettingEntity entity = new SettingEntity(setting.key(), setting.value(), Instant.now());
        return toModel(settingsRepository.save(entity));
    }

    private Setting toModel(SettingEntity entity) {
        return new Setting(entity.getKey(), entity.getValue(), entity.getUpdatedAt());
    }
}
