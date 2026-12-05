-- 存量账号补记密码更新时间。
-- 背景：密码有效期策略（默认 90 天）以 PASSWORD_UPDATED_AT 判断是否过期，为空即视为过期。
-- 升级后若不补记，所有存量账号（含初始化管理员）都会被要求立即改密，属于对既有用户的误伤。
-- 这里只在脚本首次执行时把空值补成当前时间：既有密码从升级时刻重新计时，
-- 之后按策略正常过期。

UPDATE SYS_USER SET PASSWORD_UPDATED_AT = CURRENT_TIMESTAMP WHERE PASSWORD_UPDATED_AT IS NULL;
