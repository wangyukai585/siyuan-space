package com.siyuan.config;

import com.siyuan.domain.entity.Setting;
import com.siyuan.repository.SettingRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 可调系统时钟（依赖倒置与可测试性设计）。
 *
 * <p>整个系统获取“当前时间”都必须注入并调用 AppClock.now()，禁止直接写 LocalDateTime.now()。
 * 这样做同时解决两个问题：
 *   1. 现场演示：管理员可以把系统时间拨快 N 分钟（偏移量存数据库 Setting 表），
 *      不用真的等 15 分钟就能演示“未签到自动释放”“候补 10 分钟超时顺延”；
 *   2. 自动化测试：测试里调用 fixAt(...) 固定时间，可以精确验证“恰好提前 2 小时”“晚 1 秒”等边界条件。
 */
@Component
public class AppClock {

    private static final String OFFSET_KEY = "clock_offset_minutes";

    private final SettingRepository settingRepository;

    /** 仅测试使用的固定时间；为空时按“真实时间 + 数据库偏移量”计算。 */
    private volatile LocalDateTime fixedTime;

    public AppClock(SettingRepository settingRepository) {
        this.settingRepository = settingRepository;
    }

    /** 获取当前系统时间（去掉纳秒，方便比较和显示）。 */
    public LocalDateTime now() {
        if (fixedTime != null) {
            return fixedTime.withNano(0);
        }
        return LocalDateTime.now().withNano(0).plusMinutes(offsetMinutes());
    }

    /** 读取当前偏移分钟数；未调整过时返回 0。 */
    public long offsetMinutes() {
        return settingRepository.findById(OFFSET_KEY)
                .map(s -> Long.parseLong(s.getValue()))
                .orElse(0L);
    }

    /** 把演示时钟拨快 minutes 分钟（累加）。 */
    @Transactional
    public void advance(long minutes) {
        if (fixedTime != null) {
            fixedTime = fixedTime.plusMinutes(minutes);
            return;
        }
        saveOffset(offsetMinutes() + minutes);
    }

    /** 恢复为真实时间。 */
    @Transactional
    public void reset() {
        fixedTime = null;
        saveOffset(0L);
    }

    /** 测试专用：把时钟固定在某个精确时刻。 */
    public void fixAt(LocalDateTime time) {
        this.fixedTime = time.withNano(0);
    }

    /** 测试专用：解除固定时间，恢复正常模式。 */
    public void unfix() {
        this.fixedTime = null;
    }

    private void saveOffset(long totalMinutes) {
        Setting setting = settingRepository.findById(OFFSET_KEY)
                .orElse(new Setting(OFFSET_KEY, "0"));
        setting.setValue(String.valueOf(totalMinutes));
        settingRepository.save(setting);
    }
}
