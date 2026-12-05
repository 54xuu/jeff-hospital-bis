package com.jeff.bis.staff.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.staff.entity.StaffDO;
import com.jeff.bis.staff.mapper.StaffMapper;
import com.jeff.bis.staff.service.StaffService;
import com.jeff.bis.staff.vo.StaffPageQuery;
import com.jeff.bis.staff.vo.StaffSaveRequest;
import com.jeff.bis.staff.vo.StaffVO;
import com.jeff.bis.system.service.UserHospitalService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工档案实现。
 *
 * <p>员工与患者一样按医院隔离：查询自动只返回授权医院的数据（G8 的自动隔离），
 * 写入前显式校验医院是否可用，作为兜底与友好报错。
 */
@Service
public class StaffServiceImpl implements StaffService {

    private static final int STATUS_ENABLED = 1;
    private static final int OPTION_LIMIT = 200;

    private final StaffMapper staffMapper;
    private final UserHospitalService userHospitalService;

    public StaffServiceImpl(StaffMapper staffMapper, UserHospitalService userHospitalService) {
        this.staffMapper = staffMapper;
        this.userHospitalService = userHospitalService;
    }

    @Override
    public PageResult<StaffVO> page(StaffPageQuery query) {
        LambdaQueryWrapper<StaffDO> wrapper = new LambdaQueryWrapper<>();
        if (query.getHospitalId() != null) {
            userHospitalService.assertHospitalAccess(query.getHospitalId());
            wrapper.eq(StaffDO::getHospitalId, query.getHospitalId());
        }
        if (query.getDeptId() != null) {
            wrapper.eq(StaffDO::getDeptId, query.getDeptId());
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(condition -> condition
                    .like(StaffDO::getName, keyword)
                    .or().like(StaffDO::getStaffNo, keyword)
                    .or().like(StaffDO::getPinyinCode, keyword.toUpperCase()));
        }
        if (query.getStatus() != null) {
            wrapper.eq(StaffDO::getStatus, query.getStatus());
        }
        wrapper.orderByDesc(StaffDO::getCreateTime).orderByDesc(StaffDO::getId);
        IPage<StaffDO> page = staffMapper.selectPage(query.toPage(), wrapper);
        return PageResult.of(page.getRecords().stream().map(StaffServiceImpl::toVO).toList(), page.getTotal());
    }

    @Override
    public List<StaffVO> options(Long hospitalId) {
        userHospitalService.assertHospitalAccess(hospitalId);
        return staffMapper.selectList(new LambdaQueryWrapper<StaffDO>()
                        .eq(StaffDO::getHospitalId, hospitalId)
                        .eq(StaffDO::getStatus, STATUS_ENABLED)
                        .orderByAsc(StaffDO::getPinyinCode)
                        .orderByAsc(StaffDO::getStaffNo)
                        .last("FETCH FIRST " + OPTION_LIMIT + " ROWS ONLY"))
                .stream().map(StaffServiceImpl::toVO).toList();
    }

    @Override
    @BisAudit(action = "staff:create", targetType = "staff")
    @Transactional
    public StaffVO create(StaffSaveRequest request) {
        Long hospitalId = request.hospitalId();
        userHospitalService.requireActiveHospital(hospitalId);
        String staffNo = request.staffNo().trim();
        ensureStaffNoAvailable(hospitalId, staffNo, null);
        StaffDO entity = new StaffDO();
        entity.setHospitalId(hospitalId);
        entity.setStaffNo(staffNo);
        entity.setName(request.name().trim());
        entity.setPinyinCode(com.jeff.bis.framework.common.PinyinCodes.of(request.name()));
        entity.setGender(trimToNull(request.gender()));
        entity.setDeptId(request.deptId());
        entity.setTitle(trimToNull(request.title()));
        entity.setPosition(trimToNull(request.position()));
        entity.setJobCategory(trimToNull(request.jobCategory()));
        entity.setQualification(trimToNull(request.qualification()));
        entity.setPhone(trimToNull(request.phone()));
        entity.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
        entity.setRemark(trimToNull(request.remark()));
        entity.setDeleted(0);
        entity.setCreateBy("staff");
        entity.setCreateTime(LocalDateTime.now());
        insert(entity);
        return toVO(entity);
    }

    @Override
    @BisAudit(action = "staff:update", targetType = "staff", targetId = "#id")
    @Transactional
    public StaffVO update(Long id, StaffSaveRequest request) {
        StaffDO existing = requireStaff(id);
        userHospitalService.requireActiveHospital(existing.getHospitalId());
        if (!existing.getHospitalId().equals(request.hospitalId())) {
            throw new BizException(ErrorCode.CONFLICT, "员工所属医院创建后不可修改");
        }
        String staffNo = request.staffNo().trim();
        ensureStaffNoAvailable(existing.getHospitalId(), staffNo, id);
        staffMapper.update(null, new LambdaUpdateWrapper<StaffDO>()
                .eq(StaffDO::getId, id)
                .set(StaffDO::getStaffNo, staffNo)
                .set(StaffDO::getName, request.name().trim())
                .set(StaffDO::getPinyinCode, com.jeff.bis.framework.common.PinyinCodes.of(request.name()))
                .set(StaffDO::getGender, trimToNull(request.gender()))
                .set(StaffDO::getDeptId, request.deptId())
                .set(StaffDO::getTitle, trimToNull(request.title()))
                .set(StaffDO::getPosition, trimToNull(request.position()))
                .set(StaffDO::getJobCategory, trimToNull(request.jobCategory()))
                .set(StaffDO::getQualification, trimToNull(request.qualification()))
                .set(StaffDO::getPhone, trimToNull(request.phone()))
                .set(StaffDO::getStatus, request.status() == null ? existing.getStatus() : request.status())
                .set(StaffDO::getRemark, trimToNull(request.remark()))
                .set(StaffDO::getUpdateTime, LocalDateTime.now()));
        return toVO(requireStaff(id));
    }

    @Override
    @BisAudit(action = "staff:status", targetType = "staff", targetId = "#id")
    @Transactional
    public void updateStatus(Long id, Integer status) {
        requireStaff(id);
        userHospitalService.requireActiveHospital(requireStaff(id).getHospitalId());
        staffMapper.update(null, new LambdaUpdateWrapper<StaffDO>()
                .eq(StaffDO::getId, id)
                .set(StaffDO::getStatus, status)
                .set(StaffDO::getUpdateTime, LocalDateTime.now()));
    }

    @Override
    @BisAudit(action = "staff:delete", targetType = "staff", targetId = "#id")
    @Transactional
    public void delete(Long id) {
        StaffDO existing = requireStaff(id);
        userHospitalService.requireActiveHospital(existing.getHospitalId());
        staffMapper.deleteById(id);
    }

    private StaffDO requireStaff(Long id) {
        StaffDO entity = staffMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "员工不存在");
        }
        return entity;
    }

    private void ensureStaffNoAvailable(Long hospitalId, String staffNo, Long excludeId) {
        LambdaQueryWrapper<StaffDO> wrapper = new LambdaQueryWrapper<StaffDO>()
                .eq(StaffDO::getHospitalId, hospitalId)
                .eq(StaffDO::getStaffNo, staffNo);
        if (excludeId != null) {
            wrapper.ne(StaffDO::getId, excludeId);
        }
        if (staffMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "工号已存在：" + staffNo);
        }
    }

    private void insert(StaffDO entity) {
        try {
            staffMapper.insert(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.CONFLICT, "工号已存在：" + entity.getStaffNo());
        }
    }

    private static StaffVO toVO(StaffDO entity) {
        return new StaffVO(entity.getId(), entity.getHospitalId(), entity.getStaffNo(), entity.getName(),
                entity.getPinyinCode(), entity.getGender(), entity.getDeptId(), entity.getTitle(),
                entity.getPosition(), entity.getJobCategory(), entity.getQualification(), entity.getPhone(),
                entity.getStatus(), entity.getRemark(), entity.getCreateTime());
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
