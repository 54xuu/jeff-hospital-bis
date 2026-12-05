package com.jeff.bis.system.spi;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.system.entity.SysUserHospitalDO;
import com.jeff.bis.system.mapper.SysUserHospitalMapper;
import org.springframework.stereotype.Component;

/**
 * 用户授权医院引用检查：仍有用户绑定该医院时不允许删除，避免留下指向已删除医院的授权。
 */
@Component
public class UserHospitalReferenceChecker implements HospitalReferenceChecker {

    private final SysUserHospitalMapper userHospitalMapper;

    public UserHospitalReferenceChecker(SysUserHospitalMapper userHospitalMapper) {
        this.userHospitalMapper = userHospitalMapper;
    }

    @Override
    public long countReferences(Long hospitalId) {
        Long count = userHospitalMapper.selectCount(new LambdaQueryWrapper<SysUserHospitalDO>()
                .eq(SysUserHospitalDO::getHospitalId, hospitalId));
        return count == null ? 0 : count;
    }

    @Override
    public String referenceName() {
        return "授权用户";
    }
}
