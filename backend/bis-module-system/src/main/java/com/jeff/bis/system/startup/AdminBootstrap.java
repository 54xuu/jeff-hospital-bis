package com.jeff.bis.system.startup;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.system.config.SystemAdminProperties;
import com.jeff.bis.system.constant.SystemPermissions;
import com.jeff.bis.system.entity.SysRoleDO;
import com.jeff.bis.system.entity.SysRolePermissionDO;
import com.jeff.bis.system.entity.SysUserDO;
import com.jeff.bis.system.entity.SysUserRoleDO;
import com.jeff.bis.system.mapper.SysRoleMapper;
import com.jeff.bis.system.mapper.SysRolePermissionMapper;
import com.jeff.bis.system.mapper.SysUserMapper;
import com.jeff.bis.system.mapper.SysUserRoleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * 初始化管理员：首次启动时按环境变量创建管理员账号并授予超级管理员角色。
 *
 * <p>安全约定：仓库不提供任何默认口令；账号已存在时不覆盖、不改口令；
 * 内置超级管理员角色与全权限码只做「缺失时补建」，不修改已有数据。
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_.-]{3,32}$");
    private static final int PASSWORD_MIN_LENGTH = 8;
    private static final int STATUS_ENABLED = 1;
    private static final String SYSTEM_OPERATOR = "system";
    private static final String SUPER_ADMIN_ROLE_NAME = "超级管理员";

    private final SystemAdminProperties properties;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(SystemAdminProperties properties,
                          SysUserMapper userMapper,
                          SysRoleMapper roleMapper,
                          SysRolePermissionMapper rolePermissionMapper,
                          SysUserRoleMapper userRoleMapper,
                          PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.userRoleMapper = userRoleMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String username = StringUtils.hasText(properties.getUsername()) ? properties.getUsername().trim() : null;
        String password = properties.getPassword();
        if (username == null || !StringUtils.hasText(password)) {
            log.warn("未配置初始化管理员环境变量 BIS_ADMIN_USERNAME / BIS_ADMIN_PASSWORD，跳过管理员初始化");
            return;
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<SysUserDO>()
                .eq(SysUserDO::getUsername, username)) > 0) {
            log.info("初始化管理员账号 {} 已存在，跳过初始化（不覆盖、不改口令）", username);
            return;
        }
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalStateException("初始化管理员用户名不合法（需为 3~32 位字母、数字、下划线、点或中划线）：" + username);
        }
        if (password.length() < PASSWORD_MIN_LENGTH) {
            throw new IllegalStateException("初始化管理员口令长度不能少于 " + PASSWORD_MIN_LENGTH
                    + " 位，请修改环境变量 BIS_ADMIN_PASSWORD 后重启");
        }
        SysRoleDO superAdminRole = ensureSuperAdminRole();
        LocalDateTime now = LocalDateTime.now();
        SysUserDO admin = new SysUserDO();
        admin.setUsername(username);
        admin.setPasswordHash(passwordEncoder.encode(password));
        // 初始化管理员不强制改密：密码是本次部署时设置的
        admin.setPasswordUpdatedAt(now);
        admin.setMustChangePassword(0);
        admin.setDisplayName(SUPER_ADMIN_ROLE_NAME);
        admin.setStatus(STATUS_ENABLED);
        admin.setRemark("系统初始化管理员");
        admin.setDeleted(0);
        admin.setCreateBy(SYSTEM_OPERATOR);
        admin.setCreateTime(now);
        admin.setUpdateBy(SYSTEM_OPERATOR);
        admin.setUpdateTime(now);
        userMapper.insert(admin);

        SysUserRoleDO relation = new SysUserRoleDO();
        relation.setUserId(admin.getId());
        relation.setRoleId(superAdminRole.getId());
        relation.setCreateTime(now);
        userRoleMapper.insert(relation);
        log.info("已创建初始化管理员账号 {} 并授予超级管理员角色", username);
    }

    /**
     * 确保内置超级管理员角色与全权限码存在（缺失时补建，不修改已有数据）。
     */
    private SysRoleDO ensureSuperAdminRole() {
        LocalDateTime now = LocalDateTime.now();
        SysRoleDO role = roleMapper.selectOne(new LambdaQueryWrapper<SysRoleDO>()
                .eq(SysRoleDO::getCode, SystemPermissions.SUPER_ADMIN_ROLE));
        if (role == null) {
            role = new SysRoleDO();
            role.setCode(SystemPermissions.SUPER_ADMIN_ROLE);
            role.setName(SUPER_ADMIN_ROLE_NAME);
            role.setStatus(STATUS_ENABLED);
            role.setRemark("系统内置角色，拥有全部权限");
            role.setDeleted(0);
            role.setCreateBy(SYSTEM_OPERATOR);
            role.setCreateTime(now);
            role.setUpdateBy(SYSTEM_OPERATOR);
            role.setUpdateTime(now);
            roleMapper.insert(role);
            log.info("内置超级管理员角色缺失，已补建");
        }
        boolean granted = rolePermissionMapper.selectCount(new LambdaQueryWrapper<SysRolePermissionDO>()
                .eq(SysRolePermissionDO::getRoleId, role.getId())
                .eq(SysRolePermissionDO::getPermissionCode, SystemPermissions.ALL)) > 0;
        if (!granted) {
            SysRolePermissionDO relation = new SysRolePermissionDO();
            relation.setRoleId(role.getId());
            relation.setPermissionCode(SystemPermissions.ALL);
            relation.setCreateTime(now);
            rolePermissionMapper.insert(relation);
            log.info("已为超级管理员角色补授全权限码 {}", SystemPermissions.ALL);
        }
        return role;
    }
}
