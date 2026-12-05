package com.jeff.bis.framework.common;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 分页入参。{@code pageNo} 从 1 开始。
 */
public class PageParam {

    @Min(value = 1, message = "页码从 1 开始")
    private long pageNo = 1;

    @Min(value = 1, message = "每页条数必须大于 0")
    @Max(value = 500, message = "每页条数不能超过 500")
    private long pageSize = 10;

    public long getPageNo() {
        return pageNo;
    }

    public void setPageNo(long pageNo) {
        this.pageNo = pageNo;
    }

    public long getPageSize() {
        return pageSize;
    }

    public void setPageSize(long pageSize) {
        this.pageSize = pageSize;
    }

    /**
     * 转换为 MyBatis-Plus 分页对象。
     */
    public <T> Page<T> toPage() {
        return new Page<>(pageNo, pageSize);
    }
}
