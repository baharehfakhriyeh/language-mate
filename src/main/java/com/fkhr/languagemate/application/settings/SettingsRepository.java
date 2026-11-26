package com.fkhr.languagemate.application.settings;

import com.fkhr.languagemate.application.settings.model.Setting;

import java.util.List;
import java.util.Optional;

public interface SettingsRepository {

    Optional<Setting> findByKey(String key);

    List<Setting> findAll();

    Setting save(Setting setting);
}
