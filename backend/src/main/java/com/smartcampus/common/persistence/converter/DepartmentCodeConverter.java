package com.smartcampus.common.persistence.converter;

import com.smartcampus.common.domain.DepartmentCode;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Maps {@link DepartmentCode} value objects to VARCHAR columns while preserving validation.
 */
@Converter(autoApply = false)
public class DepartmentCodeConverter implements AttributeConverter<DepartmentCode, String> {

    @Override
    public String convertToDatabaseColumn(DepartmentCode attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public DepartmentCode convertToEntityAttribute(String dbData) {
        return dbData == null ? null : new DepartmentCode(dbData);
    }
}
