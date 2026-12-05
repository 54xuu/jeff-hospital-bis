package com.jeff.bis.system.service;

import com.jeff.bis.framework.audit.AuditRecord;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.system.vo.AuditLogPageQuery;
import com.jeff.bis.system.vo.AuditLogVO;

/**
 * 审计日志：写入（只追加）与查询。不提供修改与删除。
 */
public interface AuditLogService {

    /**
     * 写入一条审计记录。写入失败只记录应用日志，不影响业务流程。
     */
    void record(AuditRecord record);

    /**
     * 写入一条审计记录。
     *
     * @param operator   操作者用户名
     * @param action     动作标识
     * @param targetType 对象类型
     * @param targetId   对象标识
     * @param result     结果
     * @param detail     补充说明（禁止写入口令、令牌与患者敏感信息）
     */
    void record(String operator, String action, String targetType, String targetId,
                AuditRecord.AuditResult result, String detail);

    /**
     * 审计日志分页查询。
     */
    PageResult<AuditLogVO> page(AuditLogPageQuery query);
}
