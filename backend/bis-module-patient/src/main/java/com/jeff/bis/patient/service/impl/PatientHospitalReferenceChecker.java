package com.jeff.bis.patient.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jeff.bis.patient.entity.PatientDO;
import com.jeff.bis.patient.mapper.PatientMapper;
import com.jeff.bis.system.spi.HospitalReferenceChecker;
import org.springframework.stereotype.Component;

/**
 * 患者对医院的引用检查：医院下仍有患者时不允许删除医院。
 */
@Component
public class PatientHospitalReferenceChecker implements HospitalReferenceChecker {

    private final PatientMapper patientMapper;

    public PatientHospitalReferenceChecker(PatientMapper patientMapper) {
        this.patientMapper = patientMapper;
    }

    @Override
    public long countReferences(Long hospitalId) {
        Long count = patientMapper.selectCount(new LambdaQueryWrapper<PatientDO>()
                .eq(PatientDO::getHospitalId, hospitalId));
        return count == null ? 0 : count;
    }

    @Override
    public String referenceName() {
        return "患者";
    }
}
