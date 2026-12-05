package com.jeff.bis.staff.service;

import com.jeff.bis.framework.common.PageResult;
import com.jeff.bis.staff.vo.StaffPageQuery;
import com.jeff.bis.staff.vo.StaffSaveRequest;
import com.jeff.bis.staff.vo.StaffVO;

import java.util.List;

/**
 * 员工档案：分页查询、下拉、增删改。
 */
public interface StaffService {

    PageResult<StaffVO> page(StaffPageQuery query);

    /**
     * 指定医院下在职员工，供用户管理选择员工时使用。
     */
    List<StaffVO> options(Long hospitalId);

    StaffVO create(StaffSaveRequest request);

    StaffVO update(Long id, StaffSaveRequest request);

    void updateStatus(Long id, Integer status);

    void delete(Long id);
}
