package com.jeff.bis.dept.service;

import com.jeff.bis.dept.vo.DeptSaveRequest;
import com.jeff.bis.dept.vo.DeptTreeQuery;
import com.jeff.bis.dept.vo.DeptVO;

import java.util.List;

/**
 * 科室主数据管理。科室挂在医院下，所有读写均按当前用户授权医院做服务端隔离。
 */
public interface DeptService {

    /**
     * 树形列表：指定 {@code hospitalId} 时校验访问权并只返回该医院科室；
     * 不指定时超级管理员返回全部，非超级管理员返回授权医院内的科室。
     */
    List<DeptVO> tree(DeptTreeQuery query);

    /**
     * 新增科室。
     */
    DeptVO create(DeptSaveRequest request);

    /**
     * 编辑科室（所属医院不可变更）。
     */
    DeptVO update(Long id, DeptSaveRequest request);

    /**
     * 启用 / 停用科室。
     */
    void updateStatus(Long id, Integer status);

    /**
     * 逻辑删除科室。
     */
    void delete(Long id);
}
