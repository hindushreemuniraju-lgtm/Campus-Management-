package com.smartcampus.common.persistence.converter;

import com.smartcampus.common.domain.FacultyId;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Maps {@link FacultyId} value objects to VARCHAR columns while preserving validation.
 */
@Converter(autoApply = false)
public class FacultyIdConverter implements AttributeConverter<FacultyId, String> {

    @Override
    public String convertToDatabaseColumn(FacultyId attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public FacultyId convertToEntityAttribute(String dbData) {
        return dbData == null ? null : new FacultyId(dbData);
    }
}
