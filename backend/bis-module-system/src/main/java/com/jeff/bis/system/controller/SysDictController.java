package com.jeff.bis.system.controller;

import com.jeff.bis.framework.common.ApiResponse;
import com.jeff.bis.system.service.SysDictService;
import com.jeff.bis.system.vo.DictDataSaveRequest;
import com.jeff.bis.system.vo.DictDataVO;
import com.jeff.bis.system.vo.DictTypeSaveRequest;
import com.jeff.bis.system.vo.DictTypeVO;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 数据字典接口。
 *
 * <p>{@code /api/system/dict/items} 供所有已登录用户取业务下拉数据（如性别、科室类型）；
 * 字典自身的维护需要 {@code system:dict:*} 权限码。
 */
@RestController
@RequestMapping("/api/system/dict")
public class SysDictController {

    private final SysDictService dictService;

    public SysDictController(SysDictService dictService) {
        this.dictService = dictService;
    }

    @GetMapping("/type/list")
    @PreAuthorize("hasAuthority('system:dict:list')")
    public ApiResponse<List<DictTypeVO>> listTypes(@RequestParam(required = false) String keyword) {
        return ApiResponse.success(dictService.listTypes(keyword));
    }

    @PostMapping("/type")
    @PreAuthorize("hasAuthority('system:dict:save')")
    public ApiResponse<DictTypeVO> createType(@Valid @RequestBody DictTypeSaveRequest request) {
        return ApiResponse.success(dictService.createType(request));
    }

    @PutMapping("/type/{id}")
    @PreAuthorize("hasAuthority('system:dict:save')")
    public ApiResponse<DictTypeVO> updateType(@PathVariable Long id,
                                              @Valid @RequestBody DictTypeSaveRequest request) {
        return ApiResponse.success(dictService.updateType(id, request));
    }

    @DeleteMapping("/type/{id}")
    @PreAuthorize("hasAuthority('system:dict:delete')")
    public ApiResponse<Void> deleteType(@PathVariable Long id) {
        dictService.deleteType(id);
        return ApiResponse.success();
    }

    /**
     * 管理页：指定类型下的全部数据（含停用）。
     */
    @GetMapping("/data/list")
    @PreAuthorize("hasAuthority('system:dict:list')")
    public ApiResponse<List<DictDataVO>> listData(@RequestParam String typeCode) {
        return ApiResponse.success(dictService.listData(typeCode));
    }

    /**
     * 业务下拉：指定类型下启用的数据，任何已登录用户可用。
     */
    @GetMapping("/items")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<DictDataVO>> items(@RequestParam String typeCode) {
        return ApiResponse.success(dictService.listEnabledData(typeCode));
    }

    @PostMapping("/data")
    @PreAuthorize("hasAuthority('system:dict:save')")
    public ApiResponse<DictDataVO> createData(@Valid @RequestBody DictDataSaveRequest request) {
        return ApiResponse.success(dictService.createData(request));
    }

    @PutMapping("/data/{id}")
    @PreAuthorize("hasAuthority('system:dict:save')")
    public ApiResponse<DictDataVO> updateData(@PathVariable Long id,
                                              @Valid @RequestBody DictDataSaveRequest request) {
        return ApiResponse.success(dictService.updateData(id, request));
    }

    @DeleteMapping("/data/{id}")
    @PreAuthorize("hasAuthority('system:dict:delete')")
    public ApiResponse<Void> deleteData(@PathVariable Long id) {
        dictService.deleteData(id);
        return ApiResponse.success();
    }
}
