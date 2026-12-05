package com.jeff.bis.system.vo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统用户返回结构（不含口令哈希）。
 *
 * @param id          用户 ID（雪花 ID，JSON 中为字符串）
 * @param username    用户名
 * @param displayName 显示名
 * @param phone       联系电话
 * @param status      状态：1 启用 / 0 停用
 * @param remark      备注
 * @param roleCodes   角色编码集合
 * @param hospitalIds 授权医院 ID 集合
 * @param createTime  创建时间
 */
public record SysUserVO(
        Long id,
        String username,
        String displayName,
        String phone,
        Integer status,
        String remark,
        List<String> roleCodes,
        List<Long> hospitalIds,
        LocalDateTime createTime) {
}
