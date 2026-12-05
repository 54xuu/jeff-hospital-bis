-- V6 修复「逻辑删除 + 唯一索引」冲突：把唯一约束改为只对未删除记录生效。
-- 背景：V2~V5 的唯一索引形如 (业务编码, DELETED)，第二条同编码的已删除记录会与第一条已删除记录
--       在 (编码, 1) 上冲突，导致「新增→删除→再新增→再删除」的第二次删除撞唯一索引。
-- 达梦 DM8（COMPATIBLE_MODE=0）实测结论（均在本机 bis-dm8 上验证）：
--   1) DM8 唯一索引把 NULL 视为相同值：条件索引 (CASE WHEN DELETED = 0 THEN 编码 ELSE NULL END)
--      仍会让两条已删除记录冲突，不可用；
--   2) DM8 支持函数索引（表达式列）：末列取 CASE WHEN DELETED = 0 THEN 0 ELSE ID END，
--      未删除记录以 0 参与唯一性判断（保持「同一业务编码只允许一条未删除记录」），
--      已删除记录以主键 ID 参与（ID 全局唯一，任意多条已删除记录互不冲突）；
--   3) BIS_PATIENT.ID_NO 可空，而 DM8 唯一索引对多行 NULL 判冲突，故该列用
--      COALESCE(ID_NO, '#' || CAST(ID AS VARCHAR(32))) 兜底，允许任意多条未填写证件号的未删除患者；
--   4) DM8 不支持 COMMENT ON INDEX（实测语法错误），索引语义以本脚本注释为准。
-- 幂等：每个索引先 DROP INDEX IF EXISTS 再 CREATE UNIQUE INDEX，可重复执行；
--       脚本不修改任何业务数据，旧索引的约束比新索引更严格，因此历史数据必然满足新索引。
-- 语义保持：唯一性只在未删除记录之间生效；逻辑删除记录全部保留，审计日志（SYS_AUDIT_LOG）不受影响。

-- 医院：编码全局唯一
DROP INDEX IF EXISTS UK_BIS_HOSPITAL_CODE;
CREATE UNIQUE INDEX UK_BIS_HOSPITAL_CODE ON BIS_HOSPITAL (CODE, CASE WHEN DELETED = 0 THEN 0 ELSE ID END);

-- 科室：医院内编码唯一
DROP INDEX IF EXISTS UK_BIS_DEPT_CODE;
CREATE UNIQUE INDEX UK_BIS_DEPT_CODE ON BIS_DEPT (HOSPITAL_ID, CODE, CASE WHEN DELETED = 0 THEN 0 ELSE ID END);

-- 患者：医院内患者编号唯一
DROP INDEX IF EXISTS UK_BIS_PATIENT_NO;
CREATE UNIQUE INDEX UK_BIS_PATIENT_NO ON BIS_PATIENT (HOSPITAL_ID, PATIENT_NO, CASE WHEN DELETED = 0 THEN 0 ELSE ID END);

-- 患者：医院内证件号唯一（证件号可空，空值按主键区分）
DROP INDEX IF EXISTS UK_BIS_PATIENT_ID_NO;
CREATE UNIQUE INDEX UK_BIS_PATIENT_ID_NO ON BIS_PATIENT (HOSPITAL_ID, COALESCE(ID_NO, '#' || CAST(ID AS VARCHAR(32))), CASE WHEN DELETED = 0 THEN 0 ELSE ID END);

-- 用户：登录用户名唯一
DROP INDEX IF EXISTS UK_SYS_USER_USERNAME;
CREATE UNIQUE INDEX UK_SYS_USER_USERNAME ON SYS_USER (USERNAME, CASE WHEN DELETED = 0 THEN 0 ELSE ID END);

-- 角色：角色编码唯一
DROP INDEX IF EXISTS UK_SYS_ROLE_CODE;
CREATE UNIQUE INDEX UK_SYS_ROLE_CODE ON SYS_ROLE (CODE, CASE WHEN DELETED = 0 THEN 0 ELSE ID END);
