package com.jeff.bis.hospital.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.jeff.bis.framework.audit.BisAudit;
import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.hospital.entity.HospitalDO;
import com.jeff.bis.hospital.entity.HospitalOrgDO;
import com.jeff.bis.hospital.mapper.HospitalMapper;
import com.jeff.bis.hospital.mapper.HospitalOrgMapper;
import com.jeff.bis.hospital.service.HospitalOrgService;
import com.jeff.bis.hospital.storage.OrgLogoStorage;
import com.jeff.bis.hospital.vo.HospitalBrandingVO;
import com.jeff.bis.hospital.vo.HospitalOrgSaveRequest;
import com.jeff.bis.hospital.vo.HospitalOrgVO;
import com.jeff.bis.hospital.vo.OrgTreeVO;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.UserHospitalService;
import com.jeff.bis.system.spi.CampusDeptNode;
import com.jeff.bis.system.spi.CampusDeptProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 医院（顶层组织机构）实现：三级树组装与医院自身维护。
 *
 * <p>院区与科室的可见性由各自的医院数据范围决定，本服务只做组装，不绕过隔离。
 */
@Service
public class HospitalOrgServiceImpl implements HospitalOrgService {

    private static final int STATUS_ENABLED = 1;

    private final HospitalOrgMapper orgMapper;
    private final HospitalMapper hospitalMapper;
    private final ObjectProvider<CampusDeptProvider> campusDeptProvider;
    private final UserHospitalService userHospitalService;
    private final CurrentUserService currentUserService;
    private final OrgLogoStorage logoStorage;

    public HospitalOrgServiceImpl(HospitalOrgMapper orgMapper,
                                  HospitalMapper hospitalMapper,
                                  ObjectProvider<CampusDeptProvider> campusDeptProvider,
                                  UserHospitalService userHospitalService,
                                  CurrentUserService currentUserService,
                                  OrgLogoStorage logoStorage) {
        this.orgMapper = orgMapper;
        this.hospitalMapper = hospitalMapper;
        this.campusDeptProvider = campusDeptProvider;
        this.userHospitalService = userHospitalService;
        this.currentUserService = currentUserService;
        this.logoStorage = logoStorage;
    }

    @Override
    public List<OrgTreeVO> tree() {
        List<HospitalDO> campuses = hospitalMapper.selectList(new LambdaQueryWrapper<HospitalDO>()
                .orderByAsc(HospitalDO::getSortOrder)
                .orderByAsc(HospitalDO::getId));
        if (campuses.isEmpty()) {
            return List.of();
        }
        List<Long> orgIds = campuses.stream().map(HospitalDO::getOrgId).filter(Objects::nonNull).distinct().toList();
        if (orgIds.isEmpty()) {
            return List.of();
        }
        List<HospitalOrgDO> orgs = orgMapper.selectList(new LambdaQueryWrapper<HospitalOrgDO>()
                .in(HospitalOrgDO::getId, orgIds)
                .orderByAsc(HospitalOrgDO::getSortOrder)
                .orderByAsc(HospitalOrgDO::getId));
        Map<Long, List<HospitalDO>> campusesByOrg = new LinkedHashMap<>();
        campuses.forEach(campus -> campusesByOrg
                .computeIfAbsent(campus.getOrgId(), key -> new ArrayList<>())
                .add(campus));
        Map<Long, List<CampusDeptNode>> deptsByCampus = loadDepts(campuses);

        List<OrgTreeVO> tree = new ArrayList<>();
        for (HospitalOrgDO org : orgs) {
            List<HospitalDO> children = campusesByOrg.getOrDefault(org.getId(), List.of());
            List<OrgTreeVO> campusNodes = new ArrayList<>();
            for (HospitalDO campus : children) {
                List<CampusDeptNode> deptNodes = deptsByCampus.getOrDefault(campus.getId(), List.of());
                campusNodes.add(new OrgTreeVO(campus.getId(), "CAMPUS", campus.getCode(), campus.getName(),
                        campus.getLogoUrl(), campus.getStatus(), campus.getSortOrder(), campus.getLevel(),
                        campus.getNature(), campus.getAddress(), campus.getPhone(), campus.getBedCount(),
                        null, null, campus.getRemark(), toDeptNodes(deptNodes)));
            }
            tree.add(OrgTreeVO.org(org, campusNodes));
        }
        return tree;
    }

    @Override
    public HospitalOrgVO detail(Long id) {
        return toVO(requireOrg(id));
    }

    @Override
    @BisAudit(action = "org:create", targetType = "org")
    @Transactional
    public HospitalOrgVO create(HospitalOrgSaveRequest request) {
        requireSuperAdmin("仅超级管理员可新增医院");
        String code = request.code().trim();
        ensureCodeAvailable(code, null);
        LocalDateTime now = LocalDateTime.now();
        String operator = currentUsername();
        HospitalOrgDO entity = new HospitalOrgDO();
        entity.setCode(code);
        entity.setName(request.name().trim());
        entity.setAddress(trimToNull(request.address()));
        entity.setPhone(trimToNull(request.phone()));
        entity.setSortOrder(request.sortOrder() == null ? 0 : request.sortOrder());
        entity.setStatus(request.status() == null ? STATUS_ENABLED : request.status());
        entity.setLogoUrl(trimToNull(request.logoUrl()));
        entity.setRemark(trimToNull(request.remark()));
        entity.setDeleted(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        orgMapper.insert(entity);
        return toVO(entity);
    }

    @Override
    @BisAudit(action = "org:update", targetType = "org", targetId = "#id")
    @Transactional
    public HospitalOrgVO update(Long id, HospitalOrgSaveRequest request) {
        HospitalOrgDO existing = requireOrg(id);
        requireSuperAdmin("仅超级管理员可修改医院");
        String code = request.code().trim();
        ensureCodeAvailable(code, id);
        String logoUrl = trimToNull(request.logoUrl());
        if (logoUrl == null) {
            logoStorage.delete(id);
        }
        orgMapper.update(null, new LambdaUpdateWrapper<HospitalOrgDO>()
                .eq(HospitalOrgDO::getId, id)
                .set(HospitalOrgDO::getCode, code)
                .set(HospitalOrgDO::getName, request.name().trim())
                .set(HospitalOrgDO::getAddress, trimToNull(request.address()))
                .set(HospitalOrgDO::getPhone, trimToNull(request.phone()))
                .set(HospitalOrgDO::getSortOrder,
                        request.sortOrder() == null ? existing.getSortOrder() : request.sortOrder())
                .set(HospitalOrgDO::getStatus,
                        request.status() == null ? existing.getStatus() : request.status())
                .set(HospitalOrgDO::getLogoUrl, logoUrl)
                .set(HospitalOrgDO::getRemark, trimToNull(request.remark()))
                .set(HospitalOrgDO::getUpdateBy, currentUsername())
                .set(HospitalOrgDO::getUpdateTime, LocalDateTime.now()));
        return toVO(requireOrg(id));
    }

    @Override
    @BisAudit(action = "org:status", targetType = "org", targetId = "#id")
    @Transactional
    public void updateStatus(Long id, Integer status) {
        requireOrg(id);
        requireSuperAdmin("仅超级管理员可启用或停用医院");
        orgMapper.update(null, new LambdaUpdateWrapper<HospitalOrgDO>()
                .eq(HospitalOrgDO::getId, id)
                .set(HospitalOrgDO::getStatus, status)
                .set(HospitalOrgDO::getUpdateBy, currentUsername())
                .set(HospitalOrgDO::getUpdateTime, LocalDateTime.now()));
    }

    @Override
    @BisAudit(action = "org:delete", targetType = "org", targetId = "#id")
    @Transactional
    public void delete(Long id) {
        requireOrg(id);
        requireSuperAdmin("仅超级管理员可删除医院");
        long campuses = hospitalMapper.selectCount(new LambdaQueryWrapper<HospitalDO>()
                .eq(HospitalDO::getOrgId, id));
        if (campuses > 0) {
            throw new BizException(ErrorCode.CONFLICT, "医院下仍有 " + campuses + " 个院区，不能删除。可改为停用");
        }
        orgMapper.deleteById(id);
        logoStorage.delete(id);
    }

    @Override
    @BisAudit(action = "org:logo", targetType = "org", targetId = "#id")
    @Transactional
    public HospitalOrgVO updateLogo(Long id, MultipartFile file) {
        requireOrg(id);
        requireSuperAdmin("仅超级管理员可修改医院 Logo");
        OrgLogoStorage.StoredLogo stored = logoStorage.save(id, file);
        orgMapper.update(null, new LambdaUpdateWrapper<HospitalOrgDO>()
                .eq(HospitalOrgDO::getId, id)
                .set(HospitalOrgDO::getLogoUrl, stored.publicUrl() + "?v=" + System.currentTimeMillis())
                .set(HospitalOrgDO::getUpdateBy, currentUsername())
                .set(HospitalOrgDO::getUpdateTime, LocalDateTime.now()));
        return toVO(requireOrg(id));
    }

    @Override
    public HospitalBrandingVO branding() {
        List<HospitalOrgDO> orgs = orgMapper.selectList(new LambdaQueryWrapper<HospitalOrgDO>()
                .eq(HospitalOrgDO::getStatus, STATUS_ENABLED)
                .orderByAsc(HospitalOrgDO::getSortOrder)
                .orderByAsc(HospitalOrgDO::getId));
        if (orgs.isEmpty()) {
            return new HospitalBrandingVO(null, null);
        }
        HospitalOrgDO org = orgs.get(0);
        return new HospitalBrandingVO(org.getName(), org.getLogoUrl());
    }

    /**
     * 按院区批量取科室树；科室模块未接入时为空。
     */
    private Map<Long, List<CampusDeptNode>> loadDepts(List<HospitalDO> campuses) {
        CampusDeptProvider provider = campusDeptProvider.getIfAvailable();
        if (provider == null) {
            return Map.of();
        }
        List<Long> campusIds = campuses.stream().map(HospitalDO::getId).toList();
        Map<Long, List<CampusDeptNode>> grouped = new LinkedHashMap<>();
        provider.findTreesByCampus(campusIds).forEach(node -> grouped
                .computeIfAbsent(node.campusId(), key -> new ArrayList<>())
                .add(node));
        return grouped;
    }

    private static List<OrgTreeVO> toDeptNodes(List<CampusDeptNode> nodes) {
        return nodes.stream()
                .sorted(Comparator.comparing(CampusDeptNode::sortOrder,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(CampusDeptNode::id))
                .map(node -> new OrgTreeVO(node.id(), "DEPT", node.code(), node.name(), null, node.status(),
                        node.sortOrder(), null, null, null, null, null, node.deptType(), node.leader(),
                        node.remark(), toDeptNodes(node.children())))
                .toList();
    }

    private HospitalOrgDO requireOrg(Long id) {
        HospitalOrgDO org = id == null ? null : orgMapper.selectById(id);
        if (org == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "医院不存在或已删除");
        }
        return org;
    }

    private void ensureCodeAvailable(String code, Long excludeId) {
        LambdaQueryWrapper<HospitalOrgDO> wrapper = new LambdaQueryWrapper<HospitalOrgDO>()
                .eq(HospitalOrgDO::getCode, code);
        if (excludeId != null) {
            wrapper.ne(HospitalOrgDO::getId, excludeId);
        }
        if (orgMapper.selectCount(wrapper) > 0) {
            throw new BizException(ErrorCode.CONFLICT, "医院编码已存在：" + code);
        }
    }

    private void requireSuperAdmin(String message) {
        if (!userHospitalService.isSuperAdmin()) {
            throw new BizException(ErrorCode.FORBIDDEN, message);
        }
    }

    private String currentUsername() {
        return currentUserService.requireCurrentUser().getUsername();
    }

    private static String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private static HospitalOrgVO toVO(HospitalOrgDO entity) {
        return new HospitalOrgVO(entity.getId(), entity.getCode(), entity.getName(), entity.getLogoUrl(),
                entity.getAddress(), entity.getPhone(), entity.getSortOrder(), entity.getStatus(),
                entity.getRemark(), entity.getCreateTime());
    }
}
