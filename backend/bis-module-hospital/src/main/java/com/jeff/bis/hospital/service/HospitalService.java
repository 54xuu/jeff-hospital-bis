package com.jeff.bis.hospital.service;

import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.hospital.vo.HospitalPageQuery;
import com.jeff.bis.hospital.vo.HospitalPublicVO;
import com.jeff.bis.hospital.vo.HospitalSaveRequest;
import com.jeff.bis.hospital.vo.HospitalVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 医院主数据管理。医院为全系统顶层维度，所有读写均按当前用户授权医院做服务端隔离。
 */
public interface HospitalService {

    /**
     * 分页列表：非超级管理员只能看到自己被授权的医院。
     */
    PageResult<HospitalVO> page(HospitalPageQuery query);

    /**
     * 下拉列表：返回当前用户可见的启用医院。
     */
    List<HospitalVO> listEnabled();

    /**
     * 新增医院。仅超级管理员可新增顶层医院。
     */
    HospitalVO create(HospitalSaveRequest request);

    /**
     * 编辑医院。
     */
    HospitalVO update(Long id, HospitalSaveRequest request);

    /**
     * 启用 / 停用医院。
     */
    void updateStatus(Long id, Integer status);

    /**
     * 逻辑删除医院。
     */
    void delete(Long id);

    /**
     * 上传并替换医院 Logo（仅超级管理员）。
     */
    HospitalVO updateLogo(Long id, MultipartFile file);

    /**
     * 登录页匿名院区列表：全部启用医院，按排序号升序。
     */
    List<HospitalPublicVO> listEnabledForLogin();
}
