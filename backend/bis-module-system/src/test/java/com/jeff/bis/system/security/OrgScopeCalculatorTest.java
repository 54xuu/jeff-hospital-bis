package com.jeff.bis.system.security;

import com.jeff.bis.system.entity.SysRoleOrgDO;
import com.jeff.bis.system.mapper.SysRoleOrgMapper;
import com.jeff.bis.system.spi.CampusScopeProvider;
import com.jeff.bis.system.spi.DeptScopeProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 角色机构范围计算单元测试：严格模式、三级机构展开、并集与授权院区交集。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrgScopeCalculatorTest {

    private static final Long ROLE_A = 2001L;
    private static final Long ROLE_B = 2002L;
    private static final Long ORG_ID = 100L;
    private static final Long CAMPUS_NORTH = 11L;
    private static final Long CAMPUS_SOUTH = 22L;
    private static final Long DEPT_ER = 501L;
    private static final Long DEPT_ER_CHILD = 502L;

    @Mock
    private SysRoleOrgMapper roleOrgMapper;
    @Mock
    private CampusScopeProvider campusScopeProvider;
    @Mock
    private DeptScopeProvider deptScopeProvider;
    @Mock
    private ObjectProvider<CampusScopeProvider> campusScopeProviderHolder;
    @Mock
    private ObjectProvider<DeptScopeProvider> deptScopeProviderHolder;

    private OrgScopeCalculator calculator;

    @BeforeEach
    void setUp() {
        when(campusScopeProviderHolder.getIfAvailable()).thenReturn(campusScopeProvider);
        when(deptScopeProviderHolder.getIfAvailable()).thenReturn(deptScopeProvider);
        calculator = new OrgScopeCalculator(roleOrgMapper, campusScopeProviderHolder, deptScopeProviderHolder);
        when(campusScopeProvider.campusIdsOfOrg(ORG_ID)).thenReturn(List.of(CAMPUS_NORTH, CAMPUS_SOUTH));
        when(campusScopeProvider.campusExists(CAMPUS_NORTH)).thenReturn(true);
        when(campusScopeProvider.campusExists(CAMPUS_SOUTH)).thenReturn(true);
        when(deptScopeProvider.campusOfDept(DEPT_ER)).thenReturn(CAMPUS_NORTH);
        when(deptScopeProvider.subtreeIds(DEPT_ER)).thenReturn(List.of(DEPT_ER, DEPT_ER_CHILD));
    }

    @Test
    void deptBindingNarrowsToDeptSubtree() {
        bind(binding(ROLE_A, "DEPT", DEPT_ER));

        OrgScope scope = calculator.calculate(List.of(ROLE_A), List.of(CAMPUS_NORTH, CAMPUS_SOUTH));

        assertThat(scope.campusIds()).containsExactly(CAMPUS_NORTH);
        assertThat(scope.deptIds()).containsExactly(DEPT_ER, DEPT_ER_CHILD);
        assertThat(scope.deptRestricted()).isTrue();
    }

    @Test
    void orgBindingCoversAllCampusesWithoutDeptNarrowing() {
        bind(binding(ROLE_A, "ORG", ORG_ID));

        OrgScope scope = calculator.calculate(List.of(ROLE_A), List.of(CAMPUS_NORTH, CAMPUS_SOUTH));

        assertThat(scope.campusIds()).containsExactly(CAMPUS_NORTH, CAMPUS_SOUTH);
        assertThat(scope.deptIds()).isEmpty();
        assertThat(scope.deptRestricted()).isFalse();
    }

    @Test
    void campusBindingCoversThatCampusOnly() {
        bind(binding(ROLE_A, "CAMPUS", CAMPUS_SOUTH));

        OrgScope scope = calculator.calculate(List.of(ROLE_A), List.of(CAMPUS_NORTH, CAMPUS_SOUTH));

        assertThat(scope.campusIds()).containsExactly(CAMPUS_SOUTH);
        assertThat(scope.deptRestricted()).isFalse();
    }

    @Test
    void roleWithoutAnyBindingSeesNothing() {
        bind();

        OrgScope scope = calculator.calculate(List.of(ROLE_A), List.of(CAMPUS_NORTH, CAMPUS_SOUTH));

        assertThat(scope.isEmpty()).isTrue();
        assertThat(scope.deptRestricted()).isFalse();
    }

    @Test
    void userWithoutRolesSeesNothing() {
        assertThat(calculator.calculate(List.of(), List.of(CAMPUS_NORTH)).isEmpty()).isTrue();
        assertThat(calculator.calculate(null, List.of(CAMPUS_NORTH)).isEmpty()).isTrue();
    }

    @Test
    void userWithoutAuthorizedCampusSeesNothing() {
        bind(binding(ROLE_A, "ORG", ORG_ID));

        assertThat(calculator.calculate(List.of(ROLE_A), List.of()).isEmpty()).isTrue();
    }

    @Test
    void roleScopeIsIntersectedWithAuthorizedCampuses() {
        bind(binding(ROLE_A, "ORG", ORG_ID));

        OrgScope scope = calculator.calculate(List.of(ROLE_A), List.of(CAMPUS_SOUTH));

        assertThat(scope.campusIds()).containsExactly(CAMPUS_SOUTH);
    }

    @Test
    void deptOutsideAuthorizedCampusesYieldsNothing() {
        bind(binding(ROLE_A, "DEPT", DEPT_ER));

        assertThat(calculator.calculate(List.of(ROLE_A), List.of(CAMPUS_SOUTH)).isEmpty()).isTrue();
    }

    @Test
    void multipleRolesAreUnioned() {
        bind(binding(ROLE_A, "DEPT", DEPT_ER), binding(ROLE_B, "CAMPUS", CAMPUS_SOUTH));

        OrgScope scope = calculator.calculate(List.of(ROLE_A, ROLE_B), List.of(CAMPUS_NORTH, CAMPUS_SOUTH));

        assertThat(scope.campusIds()).containsExactly(CAMPUS_NORTH, CAMPUS_SOUTH);
        assertThat(scope.deptRestricted()).as("存在院区级绑定时不按科室收窄").isFalse();
    }

    @Test
    void deletedCampusBindingIsIgnored() {
        when(campusScopeProvider.campusExists(CAMPUS_SOUTH)).thenReturn(false);
        bind(binding(ROLE_A, "CAMPUS", CAMPUS_SOUTH));

        assertThat(calculator.calculate(List.of(ROLE_A), List.of(CAMPUS_NORTH, CAMPUS_SOUTH)).isEmpty()).isTrue();
    }

    @Test
    void deletedDeptBindingIsIgnored() {
        when(deptScopeProvider.campusOfDept(DEPT_ER)).thenReturn(null);
        bind(binding(ROLE_A, "DEPT", DEPT_ER));

        assertThat(calculator.calculate(List.of(ROLE_A), List.of(CAMPUS_NORTH)).isEmpty()).isTrue();
    }

    private void bind(SysRoleOrgDO... bindings) {
        when(roleOrgMapper.selectList(any())).thenReturn(List.of(bindings));
    }

    private static SysRoleOrgDO binding(Long roleId, String orgType, Long orgId) {
        SysRoleOrgDO binding = new SysRoleOrgDO();
        binding.setRoleId(roleId);
        binding.setOrgType(orgType);
        binding.setOrgId(orgId);
        return binding;
    }
}
