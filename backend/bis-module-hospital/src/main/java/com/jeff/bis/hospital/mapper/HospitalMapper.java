package com.jeff.bis.hospital.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jeff.bis.hospital.entity.HospitalDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 医院 Mapper。
 */
@Mapper
public interface HospitalMapper extends BaseMapper<HospitalDO> {

    /**
     * 登录页匿名院区列表：全部启用的医院，按排序号升序。
     *
     * <p>显式忽略医院数据范围：登录前没有登录态，且这里只暴露院区 ID、名称与 Logo。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT ID, NAME, LOGO_URL FROM HOSPITAL "
            + "WHERE STATUS = 1 AND DELETED = 0 ORDER BY SORT_ORDER ASC, ID ASC")
    List<HospitalDO> selectEnabledForPublic();
}
