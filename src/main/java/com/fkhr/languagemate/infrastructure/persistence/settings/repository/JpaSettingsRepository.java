package com.fkhr.languagemate.infrastructure.persistence.settings.repository;

import com.fkhr.languagemate.infrastructure.persistence.entity.SettingEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JpaSettingsRepository extends JpaRepository<SettingEntity, String> {

    List<SettingEntity> findAllByOrderByKeyAsc();
}
