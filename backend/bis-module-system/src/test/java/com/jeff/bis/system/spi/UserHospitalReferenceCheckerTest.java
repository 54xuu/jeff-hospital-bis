package com.jeff.bis.system.spi;

import com.jeff.bis.system.mapper.SysUserHospitalMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 用户授权医院引用检查单元测试。
 */
@ExtendWith(MockitoExtension.class)
class UserHospitalReferenceCheckerTest {

    @Mock
    private SysUserHospitalMapper userHospitalMapper;

    @Test
    void countsBoundUsersOfHospital() {
        when(userHospitalMapper.selectCount(any())).thenReturn(2L);
        UserHospitalReferenceChecker checker = new UserHospitalReferenceChecker(userHospitalMapper);

        assertThat(checker.countReferences(10L)).isEqualTo(2L);
        assertThat(checker.referenceName()).isEqualTo("授权用户");
    }

    @Test
    void emptyCountIsTreatedAsZero() {
        when(userHospitalMapper.selectCount(any())).thenReturn(null);
        UserHospitalReferenceChecker checker = new UserHospitalReferenceChecker(userHospitalMapper);

        assertThat(checker.countReferences(10L)).isZero();
    }
}
