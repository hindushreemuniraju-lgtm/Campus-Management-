package com.smartcampus.common.persistence.converter;

import com.smartcampus.common.domain.SubjectCode;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Maps {@link SubjectCode} value objects to VARCHAR columns while preserving validation.
 */
@Converter(autoApply = false)
public class SubjectCodeConverter implements AttributeConverter<SubjectCode, String> {

    @Override
    public String convertToDatabaseColumn(SubjectCode attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public SubjectCode convertToEntityAttribute(String dbData) {
        return dbData == null ? null : new SubjectCode(dbData);
    }
}
