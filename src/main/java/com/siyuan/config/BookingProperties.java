package com.siyuan.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 业务规则集中配置（绑定 application.yml 中的 siyuan.booking.*）。
 *
 * <p>所有“数字型”业务规则全部集中在此，业务代码只读取这里的属性，不写魔法数字。
 * 好处：答辩时老师问“取消怎么扣分”“候补确认期多久”，打开这一个文件即可一目了然；
 * 以后规则调整也只需改配置文件，无需改业务代码。
 * 括号中的 BR-xx 对应《软件需求规约》中的业务规则编号。
 */
@Component
@ConfigurationProperties(prefix = "siyuan.booking")
public class BookingProperties {

    /** 时间粒度（分钟）：开始与结束时间必须落在整点或半点（BR-02）。 */
    private int slotMinutes = 30;
    /** 单次预约最短时长（分钟，BR-02）。 */
    private int minDurationMinutes = 30;
    /** 单次预约最长时长（分钟，4 小时，BR-02）。 */
    private int maxDurationMinutes = 240;
    /** 最多可提前预约的天数（BR-02）。 */
    private int maxAdvanceDays = 7;

    /** 每名学生最多同时持有的未结束有效预约数（BR-03）。 */
    private int maxActiveReservations = 3;

    /** 距开始至少多少小时取消不扣分（BR-05）。 */
    private int freeCancelHours = 2;
    /** 不足 2 小时取消记分（BR-05）。 */
    private int lateCancelPoints = 1;
    /** 未签到记分（BR-06）。 */
    private int noShowPoints = 2;

    /** 最早可在开始前多少分钟签到（BR-06）。 */
    private int checkinBeforeMinutes = 10;
    /** 最晚可在开始后多少分钟签到，超时算未签到（BR-06）。 */
    private int checkinAfterMinutes = 15;

    /** 候补机会确认期（分钟，BR-07）。 */
    private int offerMinutes = 10;

    /** 违约分滚动统计窗口（天，BR-08）。 */
    private int penaltyWindowDays = 30;
    /** 触发暂停的违约分阈值（BR-08）。 */
    private int suspendThreshold = 4;
    /** 暂停预约资格天数（BR-08）。 */
    private int suspendDays = 7;

    public int getSlotMinutes() { return slotMinutes; }
    public void setSlotMinutes(int slotMinutes) { this.slotMinutes = slotMinutes; }
    public int getMinDurationMinutes() { return minDurationMinutes; }
    public void setMinDurationMinutes(int minDurationMinutes) { this.minDurationMinutes = minDurationMinutes; }
    public int getMaxDurationMinutes() { return maxDurationMinutes; }
    public void setMaxDurationMinutes(int maxDurationMinutes) { this.maxDurationMinutes = maxDurationMinutes; }
    public int getMaxAdvanceDays() { return maxAdvanceDays; }
    public void setMaxAdvanceDays(int maxAdvanceDays) { this.maxAdvanceDays = maxAdvanceDays; }
    public int getMaxActiveReservations() { return maxActiveReservations; }
    public void setMaxActiveReservations(int maxActiveReservations) { this.maxActiveReservations = maxActiveReservations; }
    public int getFreeCancelHours() { return freeCancelHours; }
    public void setFreeCancelHours(int freeCancelHours) { this.freeCancelHours = freeCancelHours; }
    public int getLateCancelPoints() { return lateCancelPoints; }
    public void setLateCancelPoints(int lateCancelPoints) { this.lateCancelPoints = lateCancelPoints; }
    public int getNoShowPoints() { return noShowPoints; }
    public void setNoShowPoints(int noShowPoints) { this.noShowPoints = noShowPoints; }
    public int getCheckinBeforeMinutes() { return checkinBeforeMinutes; }
    public void setCheckinBeforeMinutes(int checkinBeforeMinutes) { this.checkinBeforeMinutes = checkinBeforeMinutes; }
    public int getCheckinAfterMinutes() { return checkinAfterMinutes; }
    public void setCheckinAfterMinutes(int checkinAfterMinutes) { this.checkinAfterMinutes = checkinAfterMinutes; }
    public int getOfferMinutes() { return offerMinutes; }
    public void setOfferMinutes(int offerMinutes) { this.offerMinutes = offerMinutes; }
    public int getPenaltyWindowDays() { return penaltyWindowDays; }
    public void setPenaltyWindowDays(int penaltyWindowDays) { this.penaltyWindowDays = penaltyWindowDays; }
    public int getSuspendThreshold() { return suspendThreshold; }
    public void setSuspendThreshold(int suspendThreshold) { this.suspendThreshold = suspendThreshold; }
    public int getSuspendDays() { return suspendDays; }
    public void setSuspendDays(int suspendDays) { this.suspendDays = suspendDays; }
}
