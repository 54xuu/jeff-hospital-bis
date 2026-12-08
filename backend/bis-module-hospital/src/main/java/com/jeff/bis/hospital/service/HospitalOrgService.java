package com.jeff.bis.hospital.service;

import com.jeff.bis.hospital.vo.HospitalBrandingVO;
import com.jeff.bis.hospital.vo.HospitalOrgSaveRequest;
import com.jeff.bis.hospital.vo.HospitalOrgVO;
import com.jeff.bis.hospital.vo.OrgTreeVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 医院（顶层组织机构）管理：三级树、医院自身维护与 Logo。
 *
 * <p>院区与科室分别由医院（院区）模块与科室模块维护，本服务只负责把它们组装成三级树。
 */
public interface HospitalOrgService {

    /**
     * 组织机构树：医院 → 院区 → 科室；只返回当前用户可见的院区与其所属医院。
     */
    List<OrgTreeVO> tree();

    /**
     * 医院详情。
     */
    HospitalOrgVO detail(Long id);

    /**
     * 新增医院（仅超级管理员）。
     */
    HospitalOrgVO create(HospitalOrgSaveRequest request);

    /**
     * 编辑医院（仅超级管理员）。
     */
    HospitalOrgVO update(Long id, HospitalOrgSaveRequest request);

    /**
     * 启用 / 停用医院（仅超级管理员）。
     */
    void updateStatus(Long id, Integer status);

    /**
     * 逻辑删除医院；其下仍有院区时拒绝。
     */
    void delete(Long id);

    /**
     * 上传医院 Logo（仅超级管理员）。
     */
    HospitalOrgVO updateLogo(Long id, MultipartFile file);

    /**
     * 登录页匿名品牌：排序第一的启用医院名称与 Logo。
     */
    HospitalBrandingVO branding();
}
