package com.siyuan.exception;

/**
 * 业务规则异常。
 *
 * <p>凡是“用户操作不符合业务规则”的情况（时段冲突、配额已满、不在签到窗口、权限不足等），
 * 服务层都抛出这个异常，并携带一句面向用户的中文提示。
 * 控制器捕获后把提示放到 Flash 消息里展示给页面。
 * 这样“判断业务规则”与“页面提示展示”彻底分离，服务层完全不依赖 Web 层。
 */
public class BizException extends RuntimeException {

    public BizException(String message) {
        super(message);
    }
}
