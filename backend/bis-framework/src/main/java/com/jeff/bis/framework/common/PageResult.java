package com.jeff.bis.framework.common;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;

/**
 * 分页返回结构：{@code data: { list, total }}。
 *
 * <p>{@code total} 使用基本类型 {@code long}，JSON 中保持数字；
 * 包装类型 {@code Long} 会被全局序列化为字符串（雪花 ID 防精度丢失），因此计数类字段请用基本类型。
 *
 * @param <T> 列表元素类型
 */
public class PageResult<T> {

    private List<T> list;
    private long total;

    public PageResult() {
    }

    public PageResult(List<T> list, long total) {
        this.list = list;
        this.total = total;
    }

    public static <T> PageResult<T> of(List<T> list, long total) {
        return new PageResult<>(list, total);
    }

    public static <T> PageResult<T> of(IPage<T> page) {
        return new PageResult<>(page.getRecords(), page.getTotal());
    }

    public List<T> getList() {
        return list;
    }

    public void setList(List<T> list) {
        this.list = list;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }
}
