-- ============================================================================
-- BIS 达梦 DM8 初始化：业务模式 + 应用运行账号 + 迁移账号
--
-- 用法：必须通过 deploy/init-db.sh 执行（由脚本注入 DEFINE 变量与口令）。
--       不要单独用 disql 直接跑本文件，否则 &变量 未定义。
--
-- 约束：
--   1. 本文件不包含任何口令；口令由 init-db.sh 通过 disql DEFINE 变量注入。
--   2. 幂等：对象已存在则跳过，不 DROP、不 TRUNCATE、不清空任何已有对象与数据。
--   3. 账号分离：应用运行账号仅 DML；迁移账号可 DDL 且为业务模式的属主；
--      不以 SYSDBA 运行业务。
--   4. 只使用达梦原生语法（实例 COMPATIBLE_MODE=0），不使用 MySQL 专有语法。
--   5. 全部 SQL 文本为 ASCII：达梦 disql 在 POSIX locale 下无法解析中文字面量，
--      中文提示由 init-db.sh 根据下方 ACTION= 输出统一打印。
--
-- 需要的 DEFINE 变量：
--   &BIS_DB_SCHEMA  &BIS_APP_USER  &BIS_APP_PASSWORD  &BIS_MIG_USER  &BIS_MIG_PASSWORD
--
-- 输出约定：每步输出一行 ACTION=<动作> OBJECT=<对象>，由 init-db.sh 转成中文提示。
--   ACTION=CREATED  对象新建成功
--   ACTION=EXISTS   对象已存在，已跳过
--   ACTION=GRANTED  已完成授权同步，COUNT= 为本次授权对象数
-- ============================================================================

SET LINESHOW OFF;
SET FEEDBACK OFF;
SET ECHO OFF;
SET VERIFY OFF;
SET SERVEROUTPUT ON;
SET DEFINE ON;

-- ----------------------------------------------------------------------------
-- 1) 迁移账号：可 DDL，并作为业务模式的属主
-- ----------------------------------------------------------------------------
DECLARE
  v_cnt INT;
BEGIN
  SELECT COUNT(*) INTO v_cnt FROM DBA_USERS WHERE USERNAME = '&BIS_MIG_USER';
  IF v_cnt = 0 THEN
    EXECUTE IMMEDIATE 'CREATE USER "&BIS_MIG_USER" IDENTIFIED BY "&BIS_MIG_PASSWORD"';
    DBMS_OUTPUT.PUT_LINE('ACTION=CREATED OBJECT=USER:&BIS_MIG_USER');
  ELSE
    DBMS_OUTPUT.PUT_LINE('ACTION=EXISTS OBJECT=USER:&BIS_MIG_USER');
  END IF;
END;
/

-- ----------------------------------------------------------------------------
-- 2) 应用运行账号：仅 DML
-- ----------------------------------------------------------------------------
DECLARE
  v_cnt INT;
BEGIN
  SELECT COUNT(*) INTO v_cnt FROM DBA_USERS WHERE USERNAME = '&BIS_APP_USER';
  IF v_cnt = 0 THEN
    EXECUTE IMMEDIATE 'CREATE USER "&BIS_APP_USER" IDENTIFIED BY "&BIS_APP_PASSWORD"';
    DBMS_OUTPUT.PUT_LINE('ACTION=CREATED OBJECT=USER:&BIS_APP_USER');
  ELSE
    DBMS_OUTPUT.PUT_LINE('ACTION=EXISTS OBJECT=USER:&BIS_APP_USER');
  END IF;
END;
/

-- ----------------------------------------------------------------------------
-- 3) 系统权限（重复授权不报错，幂等）
--    迁移账号：建对象所需的系统权限，用于在它拥有的业务模式内执行迁移脚本
--    应用账号：只给登录权限，对象级 DML 在第 5 步按对象授予
-- ----------------------------------------------------------------------------
-- 注意：达梦 DM8 不存在 CREATE FUNCTION / CREATE TYPE 系统权限（实测语法错误），
-- 存储函数由 CREATE PROCEDURE 权限覆盖；本项目不使用存储过程与自定义类型。
GRANT CREATE SESSION TO "&BIS_MIG_USER";
GRANT CREATE TABLE, CREATE VIEW, CREATE INDEX, CREATE SEQUENCE TO "&BIS_MIG_USER";
GRANT CREATE PROCEDURE, CREATE TRIGGER TO "&BIS_MIG_USER";
GRANT CREATE SESSION TO "&BIS_APP_USER";

-- ----------------------------------------------------------------------------
-- 4) 业务模式：不存在则创建并把属主设为迁移账号
--    说明：达梦不允许非属主用户在其他模式内建对象（实例 GRANT_SCHEMA=0 时
--    也无法用 ON SCHEMA 授权），因此业务模式必须由迁移账号拥有，
--    迁移脚本才能在其中建表。模式已存在时不做任何属主变更。
-- ----------------------------------------------------------------------------
DECLARE
  v_cnt INT;
BEGIN
  SELECT COUNT(*) INTO v_cnt
    FROM DBA_OBJECTS
   WHERE OBJECT_TYPE = 'SCH'
     AND OBJECT_NAME = '&BIS_DB_SCHEMA';
  IF v_cnt = 0 THEN
    EXECUTE IMMEDIATE 'CREATE SCHEMA "&BIS_DB_SCHEMA" AUTHORIZATION "&BIS_MIG_USER"';
    DBMS_OUTPUT.PUT_LINE('ACTION=CREATED OBJECT=SCHEMA:&BIS_DB_SCHEMA');
  ELSE
    DBMS_OUTPUT.PUT_LINE('ACTION=EXISTS OBJECT=SCHEMA:&BIS_DB_SCHEMA');
  END IF;
END;
/

-- ----------------------------------------------------------------------------
-- 5) 授权同步：把业务模式下已有对象的 DML 权限授予应用账号
--    表：SELECT / INSERT / UPDATE / DELETE
--    视图：SELECT
--    序列：SELECT
--    重复执行只会重新授予，不会撤销或改动任何数据。
--    迁移账号新建对象后，重新执行本脚本即可补齐应用账号权限。
-- ----------------------------------------------------------------------------
DECLARE
  v_sql VARCHAR(4000);
  v_cnt INT := 0;
BEGIN
  FOR r IN (SELECT TABLE_NAME FROM DBA_TABLES WHERE OWNER = '&BIS_DB_SCHEMA') LOOP
    v_sql := 'GRANT SELECT, INSERT, UPDATE, DELETE ON "&BIS_DB_SCHEMA"."'
             || r.TABLE_NAME || '" TO "&BIS_APP_USER"';
    EXECUTE IMMEDIATE v_sql;
    v_cnt := v_cnt + 1;
  END LOOP;

  FOR r IN (SELECT VIEW_NAME FROM DBA_VIEWS WHERE OWNER = '&BIS_DB_SCHEMA') LOOP
    v_sql := 'GRANT SELECT ON "&BIS_DB_SCHEMA"."'
             || r.VIEW_NAME || '" TO "&BIS_APP_USER"';
    EXECUTE IMMEDIATE v_sql;
    v_cnt := v_cnt + 1;
  END LOOP;

  FOR r IN (SELECT SEQUENCE_NAME FROM DBA_SEQUENCES WHERE SEQUENCE_OWNER = '&BIS_DB_SCHEMA') LOOP
    v_sql := 'GRANT SELECT ON "&BIS_DB_SCHEMA"."'
             || r.SEQUENCE_NAME || '" TO "&BIS_APP_USER"';
    EXECUTE IMMEDIATE v_sql;
    v_cnt := v_cnt + 1;
  END LOOP;

  DBMS_OUTPUT.PUT_LINE('ACTION=GRANTED OBJECT=SCHEMA:&BIS_DB_SCHEMA COUNT=' || v_cnt);
END;
/
