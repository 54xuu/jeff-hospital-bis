package com.jeff.bis.system.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 会话级当前院区：登录页选择的院区写入此处，作为本次会话的默认医院。
 *
 * <p>会话中保存的安全上下文每个请求都会被刷新（见 {@link RefreshLoginUserFilter}），
 * 因此选择的院区放在独立的会话属性里，由过滤器在重建登录用户时覆盖默认医院。
 */
public final class ActiveHospitalSession {

    /** 会话属性名：当前会话选定的院区 ID。 */
    public static final String ATTRIBUTE = "BIS_ACTIVE_HOSPITAL_ID";

    private ActiveHospitalSession() {
    }

    /**
     * 写入当前会话的院区；会话不存在时先创建。
     */
    public static void set(HttpServletRequest request, Long hospitalId) {
        if (hospitalId == null) {
            clear(request);
            return;
        }
        request.getSession(true).setAttribute(ATTRIBUTE, hospitalId);
    }

    /**
     * 读取当前会话的院区；没有会话或未选择时返回 {@code null}。
     */
    public static Long get(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object value = session.getAttribute(ATTRIBUTE);
        return value instanceof Long hospitalId ? hospitalId : null;
    }

    /**
     * 移除当前会话的院区选择。
     */
    public static void clear(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(ATTRIBUTE);
        }
    }
}
