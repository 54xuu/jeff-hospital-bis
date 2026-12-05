package com.jeff.bis.it;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 仅供集成测试使用：查询一张未在数据范围登记表里登记的表，验证拦截器「未登记即报错」。
 */
@Mapper
public interface UnregisteredTableMapper {

    @Select("SELECT COUNT(*) FROM IT_UNREGISTERED")
    long count();
}
