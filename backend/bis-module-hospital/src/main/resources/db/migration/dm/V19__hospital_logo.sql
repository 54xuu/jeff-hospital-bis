-- 医院 Logo：用于登录页展示医院自己的横向标志。
-- 取值：外部图片 URL（http/https）或站内上传后的 /api/public/hospital-logo/{id}。
-- 幂等：列已存在则跳过。

DECLARE
    v_cnt INT;
BEGIN
    SELECT COUNT(*) INTO v_cnt FROM ALL_TAB_COLUMNS
     WHERE OWNER = SYS_CONTEXT('USERENV', 'CURRENT_SCHEMA')
       AND TABLE_NAME = 'HOSPITAL'
       AND COLUMN_NAME = 'LOGO_URL';
    IF v_cnt = 0 THEN
        EXECUTE IMMEDIATE 'ALTER TABLE HOSPITAL ADD LOGO_URL VARCHAR(512)';
    END IF;
END;
/

COMMENT ON COLUMN HOSPITAL.LOGO_URL IS '医院 Logo：外部图片 URL 或站内 /api/public/hospital-logo/{id}';
