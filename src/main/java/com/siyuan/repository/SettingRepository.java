package com.siyuan.repository;

import com.siyuan.domain.entity.Setting;
import org.springframework.data.jpa.repository.JpaRepository;

/** 系统设置数据访问接口。 */
public interface SettingRepository extends JpaRepository<Setting, String> {
}
