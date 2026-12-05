package com.jeff.bis.dept.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.jeff.bis.dept.entity.DeptDO;
import com.jeff.bis.dept.mapper.DeptMapper;
import com.jeff.bis.dept.service.DeptService;
import com.jeff.bis.dept.vo.DeptSaveRequest;
import com.jeff.bis.dept.vo.DeptTreeQuery;
import com.jeff.bis.dept.vo.DeptVO;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.UserHospitalService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 科室管理实现。
 *
 * <p>医院数据范围：指定 {@code hospitalId} 时校验访问权；写入类操作要求所属医院存在、未删除且处于启用状态。
 * 上级科室引用在写入前做存在性、同院与防环校验。
 */
@Service
public class DeptServiceImpl implements DeptService {

    private static final int STATUS_ENABLED = 1;

    private final DeptMapper deptMapper;
    private final CurrentUserService currentUserService;
    private final UserHospitalService userHospitalService;

    public DeptServiceImpl(DeptMapper deptMapper,
                           CurrentUserService currentUserService,
                           UserHospitalService userHospitalService) {
        this.deptMapper = deptMapper;
        this.currentUserService = currentUserService;
        this.userHospitalService = userHospitalService;
    }

    @Override
    public List<DeptVO> tree(DeptTreeQuery query) {
        LambdaQueryWrapper<DeptDO> wrapper = new LambdaQueryWrapper<>();
        if (query.getHospitalId() != null) {
            userHospitalService.assertHospitalAccess(query.getHospitalId());
            wrapper.eq(DeptDO::getHospitalId, query.getHospitalId());
        } else {
            List<Long> scopeHospitalIds = scopeHospitalIds();
            if (scopeHospitalIds != null) {
                if (scopeHospitalIds.isEmpty()) {
                    return List.of();
                }
                wrapper.in(DeptDO::getHospitalId, scopeHospitalIds);
            }
        }
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = query.getKeyword().trim();
            wrapper.and(condition -> condition
                    .like(DeptDO::getCode, keyword)
                    .or().like(DeptDO::getName, keyword));
        }
        if (query.getStatus() != null) {
            wrapper.eq(DeptDO::getStatus, query.getStatus());
        }
        wrapper.orderByAsc(DeptDO::getSortOrder).orderByAsc(DeptDO::getId);
        return buildTree(deptMapper.selectList(wrapper));
    }

    @Override
    @BisAudit(action = "dept:create", targetType = "dept")
    @Transactional
    public DeptVO create(DeptSaveRequest request) {
        Long hospitalId = request.hospitalId();
        userHospitalService.requireActiveHospital(hospitalId);
        String code = request.code().trim();
        ensureCodeAvailable(hospitalId, code, null);
        assertParentValid(hospitalId, null, request.parentId());
        LocalDateTime now = LocalDateTime.now();
        String operator = currentUsername();
        DeptDO entity = new DeptDO();
        entity.setHospitalId(hospitalId);
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setType(trimToNull(request.type()));
        entity.setParentId(request.parentId());
        entity.setLeader(trimToNull(request.leader()));
        entity.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        entity.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
        entity.setRemark(trimToNull(request.remark()));
        entity.setDeleted(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        insert(entity);
        return toVO(entity);
    }

    @Override
    @BisAudit(action = "dept:update", targetType = "dept", targetId = "#id")
    @Transactional
    public DeptVO update(Long id, DeptSaveRequest request) {
        DeptDO existing = requireDept(id);
        userHospitalService.requireActiveHospital(existing.getHospitalId());
        if (!existing.getHospitalId().equals(request.hospitalId())) {
            throw new BizException(ErrorCode.CONFLICT, "科室所属医院创建后不可修改");
        }
        String code = request.code().trim();
        ensureCodeAvailable(existing.getHospitalId(), code, id);
        assertParentValid(existing.getHospitalId(), id, request.parentId());
        deptMapper.update(null, new LambdaUpdateWrapper<DeptDO>()
                .eq(DeptDO::getId, id)
                .set(DeptDO::getCode, code)
                .set(DeptDO::getName, request.name().trim())
                .set(DeptDO::getType, trimToNull(request.type()))
                .set(DeptDO::getParentId, request.parentId())
                .set(DeptDO::getLeader, trimToNull(request.leader()))
                .set(DeptDO::getSortOrder, request.sortOrder() == null ? existing.getSortOrder() : request.sortOrder())
                .set(DeptDO::getStatus, request.status() == null ? existing.getStatus() : request.status())
                .set(DeptDO::getRemark, trimToNull(request.remark()))
                .set(DeptDO::getUpdateBy, currentUsername())
                .set(DeptDO::getUpdateTime, LocalDateTime.now()));
        return toVO(requireDept(id));
    }

    @Override
    @BisAudit(action = "dept:status", targetType = "dept", targetId = "#id")
    @Transactional
    public void updateStatus(Long id, Integer status) {
        DeptDO existing = requireDept(id);
        userHospitalService.requireActiveHospital(existing.getHospitalId());
        deptMapper.update(null, new LambdaUpdateWrapper<DeptDO>()
                .eq(DeptDO::getId, id)
                .set(DeptDO::getStatus, status)
                .set(DeptDO::getUpdateBy, currentUsername())
                .set(DeptDO::getUpdateTime, LocalDateTime.now()));
    }

    @Override
    @BisAudit(action = "dept:delete", targetType = "dept", targetId = "#id")
    @Transactional
    public void delete(Long id) {
        DeptDO existing = requireDept(id);
        userHospitalService.requireActiveHospital(existing.getHospitalId());
        // 有下级时拒绝删除：静默删父节点会让下级变成孤立的顶级科室，属于数据错乱
        long children = deptMapper.selectCount(new LambdaQueryWrapper<DeptDO>()
                .eq(DeptDO::getParentId, id));
        if (children > 0) {
            throw new BizException(ErrorCode.CONFLICT,
                    "该科室下还有 " + children + " 个下级科室，请先删除或移动下级科室");
        }
        deptMapper.deleteById(id);
    }

    /**
     * 由扁平列表装配树：上级科室不在结果集内（不存在、已删除或被条件过滤）的节点按顶级节点返回。
     */
    static List<DeptVO> buildTree(List<DeptDO> depts) {
        Map<Long, DeptVO> nodes = new LinkedHashMap<>();
        for (DeptDO dept : depts) {
            nodes.put(dept.getId(), toVO(dept));
        }
        List<DeptVO> roots = new ArrayList<>();
        for (DeptVO node : nodes.values()) {
            DeptVO parent = node.getParentId() == null ? null : nodes.get(node.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    /**
     * 上级科室校验：必须存在、属于同一医院，且不得为自身或自身的下级科室（防环）。
     *
     * @param hospitalId 科室所属医院
     * @param id         当前科室 ID（新增时为 {@code null}）
     * @param parentId   上级科室 ID（空表示顶级科室）
     */
    private void assertParentValid(Long hospitalId, Long id, Long parentId) {
        if (parentId == null) {
            return;
        }
        if (parentId.equals(id)) {
            throw new BizException("上级科室不能设置为自身");
        }
        DeptDO parent = deptMapper.selectById(parentId);
        if (parent == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "上级科室不存在");
        }
        if (!hospitalId.equals(parent.getHospitalId())) {
            throw new BizException("上级科室不属于同一医院");
        }
        if (id == null) {
            return;
        }
        Set<Long> visited = new HashSet<>();
        Long ancestorId = parent.getParentId();
        while (ancestorId != null && visited.add(ancestorId)) {
            if (ancestorId.equals(id)) {
                throw new BizException("上级科室不能设置为自身的下级科室");
            }
            DeptDO ancestor = deptMapper.selectById(ancestorId);
            ancestorId = ancestor == null ? null : ancestor.getParentId();
        }
    }

    /**
     * 查询范围：超级管理员不限（返回 {@code null}），其余用户限制在授权医院内。
     */
    private List<Long> scopeHospitalIds() {
        if (userHospitalService.isSuperAdmin()) {
            return null;
        }
        return userHospitalService.currentAuthorizedHospitalIds();
    }

    private DeptDO requireDept(Long id) {
        DeptDO dept = deptMapper.selectById(id);
        if (dept == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "科室不存在");
        }
        return dept;
    }

    private void ensureCodeAvailable(Long hospitalId, String code, Long excludeId) {
        LambdaQueryWrapper<DeptDO> wrapper = new LambdaQueryWrapper<DeptDO>()
                .eq(DeptDO::getHospitalId, hospitalId)
                .eq(DeptDO::getCode, code);
        if (excludeId != null) {
            wrapper.ne(DeptDO::getId, excludeId);
        }
        if (deptMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该医院下科室编码已存在：" + code);
        }
    }

    /**
     * 唯一索引兜底：并发写入撞唯一约束时同样返回明确中文错误，而不是 500。
     * 达梦驱动把唯一冲突翻译成 {@link DataIntegrityViolationException}（{@code DuplicateKeyException} 的父类）。
     */
    private void insert(DeptDO entity) {
        try {
            deptMapper.insert(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new BizException(ErrorCode.CONFLICT, "该医院下科室编码已存在：" + entity.getCode());
        }
    }

    private static DeptVO toVO(DeptDO entity) {
        return new DeptVO(entity.getId(), entity.getHospitalId(), entity.getCode(), entity.getName(),
                entity.getType(), entity.getParentId(), entity.getLeader(), entity.getSortOrder(),
                entity.getStatus(), entity.getRemark(), entity.getCreateTime());
    }

    private static String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }

    private String currentUsername() {
        return currentUserService.requireCurrentUser().getUsername();
    }
}
