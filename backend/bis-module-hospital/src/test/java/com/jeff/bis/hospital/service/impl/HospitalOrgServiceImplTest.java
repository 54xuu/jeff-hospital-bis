package com.jeff.bis.hospital.service.impl;

import com.jeff.bis.framework.common.BizException;
import com.jeff.bis.framework.common.ErrorCode;
import com.jeff.bis.hospital.entity.HospitalDO;
import com.jeff.bis.hospital.entity.HospitalOrgDO;
import com.jeff.bis.hospital.mapper.HospitalMapper;
import com.jeff.bis.hospital.mapper.HospitalOrgMapper;
import com.jeff.bis.hospital.storage.OrgLogoStorage;
import com.jeff.bis.hospital.vo.HospitalBrandingVO;
import com.jeff.bis.hospital.vo.OrgTreeVO;
import com.jeff.bis.system.security.CurrentUserService;
import com.jeff.bis.system.service.UserHospitalService;
import com.jeff.bis.system.spi.CampusDeptNode;
import com.jeff.bis.system.spi.CampusDeptProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 医院层级与三级组织机构树的单元测试。
 */
@ExtendWith(MockitoExtension.class)
class HospitalOrgServiceImplTest {

    private static final long ORG_ID = 100L;
    private static final long CAMPUS_MAIN = 201L;
    private static final long CAMPUS_SOUTH = 202L;
    private static final long DEPT_ER = 301L;

    @Mock
    private HospitalOrgMapper orgMapper;
    @Mock
    private HospitalMapper hospitalMapper;
    @Mock
    private ObjectProvider<CampusDeptProvider> campusDeptProvider;
    @Mock
    private UserHospitalService userHospitalService;
    @Mock
    private CurrentUserService currentUserService;
    @Mock
    private OrgLogoStorage logoStorage;

    private HospitalOrgServiceImpl orgService;

    @BeforeEach
    void setUp() {
        orgService = new HospitalOrgServiceImpl(orgMapper, hospitalMapper, campusDeptProvider,
                userHospitalService, currentUserService, logoStorage);
    }

    @Test
    void treeAssemblesOrgCampusAndDept() {
        when(hospitalMapper.selectList(any())).thenReturn(List.of(campus(CAMPUS_MAIN, "总院区"),
                campus(CAMPUS_SOUTH, "南院区")));
        when(orgMapper.selectList(any())).thenReturn(List.of(org()));
        CampusDeptProvider provider = hospitalIds -> List.of(
                new CampusDeptNode(DEPT_ER, CAMPUS_MAIN, "ZY-JZK", "急诊科", "clinical", "张主任",
                        1, 1, null, List.of()));
        when(campusDeptProvider.getIfAvailable()).thenReturn(provider);

        List<OrgTreeVO> tree = orgService.tree();

        assertThat(tree).hasSize(1);
        assertThat(tree.get(0).type()).isEqualTo("ORG");
        assertThat(tree.get(0).children()).extracting(OrgTreeVO::type).containsOnly("CAMPUS");
        assertThat(tree.get(0).children()).hasSize(2);
        assertThat(tree.get(0).children().get(0).children())
                .extracting(OrgTreeVO::name).containsExactly("急诊科");
    }

    @Test
    void treeIsEmptyWhenUserHasNoVisibleCampus() {
        when(hospitalMapper.selectList(any())).thenReturn(List.of());

        assertThat(orgService.tree()).isEmpty();
    }

    @Test
    void brandingReturnsFirstEnabledOrg() {
        when(orgMapper.selectList(any())).thenReturn(List.of(org()));

        HospitalBrandingVO branding = orgService.branding();

        assertThat(branding.orgName()).isEqualTo("市第一人民医院");
        assertThat(branding.logoUrl()).isEqualTo("/api/public/org-logo/100");
    }

    @Test
    void nonSuperAdminCannotCreateOrg() {
        when(userHospitalService.isSuperAdmin()).thenReturn(false);

        assertThatThrownBy(() -> orgService.create(null))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ErrorCode.FORBIDDEN.getCode()));
    }

    @Test
    void deletingOrgWithCampusIsRejected() {        when(orgMapper.selectById(ORG_ID)).thenReturn(org());
        when(userHospitalService.isSuperAdmin()).thenReturn(true);
        when(hospitalMapper.selectCount(any())).thenReturn(2L);

        assertThatThrownBy(() -> orgService.delete(ORG_ID))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("仍有 2 个院区");
    }

    @Test
    void detailOfMissingOrgIsNotFound() {
        when(orgMapper.selectById(ORG_ID)).thenReturn(null);

        assertThatThrownBy(() -> orgService.detail(ORG_ID))
                .isInstanceOf(BizException.class)
                .satisfies(ex -> assertThat(((BizException) ex).getCode())
                        .isEqualTo(ErrorCode.NOT_FOUND.getCode()));
    }

    private static HospitalOrgDO org() {
        HospitalOrgDO org = new HospitalOrgDO();
        org.setId(ORG_ID);
        org.setCode("SYY");
        org.setName("市第一人民医院");
        org.setLogoUrl("/api/public/org-logo/100");
        org.setSortOrder(0);
        org.setStatus(1);
        org.setDeleted(0);
        return org;
    }

    private static HospitalDO campus(long id, String name) {
        HospitalDO campus = new HospitalDO();
        campus.setId(id);
        campus.setOrgId(ORG_ID);
        campus.setCode("C" + id);
        campus.setName(name);
        campus.setSortOrder(0);
        campus.setStatus(1);
        campus.setDeleted(0);
        return campus;
    }
}
