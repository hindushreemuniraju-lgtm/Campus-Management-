package com.smartcampus.common.persistence.converter;

import com.smartcampus.common.domain.StudentUsn;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Maps {@link StudentUsn} value objects to VARCHAR columns while preserving validation.
 */
@Converter(autoApply = false)
public class StudentUsnConverter implements AttributeConverter<StudentUsn, String> {

    @Override
    public String convertToDatabaseColumn(StudentUsn attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public StudentUsn convertToEntityAttribute(String dbData) {
        return dbData == null ? null : new StudentUsn(dbData);
    }
}
