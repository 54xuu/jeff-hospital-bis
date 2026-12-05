package com.jeff.bis.system.service;

import com.jeff.bis.system.vo.DictDataSaveRequest;
import com.jeff.bis.system.vo.DictDataVO;
import com.jeff.bis.system.vo.DictTypeSaveRequest;
import com.jeff.bis.system.vo.DictTypeVO;

import java.util.List;

/**
 * 数据字典：类型与数据的管理，以及业务下拉用的「按类型取启用项」。
 */
public interface SysDictService {

    /**
     * 字典类型列表（含停用）。
     */
    List<DictTypeVO> listTypes(String keyword);

    DictTypeVO createType(DictTypeSaveRequest request);

    DictTypeVO updateType(Long id, DictTypeSaveRequest request);

    void deleteType(Long id);

    /**
     * 指定类型下的字典数据（含停用），供管理页使用。
     */
    List<DictDataVO> listData(String typeCode);

    /**
     * 指定类型下启用的字典数据，供业务下拉使用（带本地缓存）。
     */
    List<DictDataVO> listEnabledData(String typeCode);

    DictDataVO createData(DictDataSaveRequest request);

    DictDataVO updateData(Long id, DictDataSaveRequest request);

    void deleteData(Long id);
}
