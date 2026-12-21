package com.srhcodeverse.backend.repository;

import com.srhcodeverse.backend.entity.PlatformSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlatformSettingRepository extends JpaRepository<PlatformSetting, Long> {
    Optional<PlatformSetting> findBySettingKey(String settingKey);
    List<PlatformSetting> findAllByOrderByCategoryAscSettingKeyAsc();
}
