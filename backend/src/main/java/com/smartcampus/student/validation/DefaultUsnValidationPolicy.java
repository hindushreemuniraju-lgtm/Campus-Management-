package com.smartcampus.student.validation;

import com.smartcampus.common.domain.StudentUsn;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Configurable regex-based USN validation policy.
 * Default pattern accepts alphanumeric institutional USNs of 5-20 characters.
 */
public class DefaultUsnValidationPolicy implements UsnValidationPolicy {

    private final Pattern pattern;
    private final String description;

    public DefaultUsnValidationPolicy() {
        this("^[A-Z0-9]{5,20}$", "Alphanumeric USN between 5 and 20 characters");
    }

    public DefaultUsnValidationPolicy(String regex, String description) {
        Objects.requireNonNull(regex, "Regex must not be null");
        this.pattern = Pattern.compile(regex);
        this.description = Objects.requireNonNull(description, "Description must not be null");
    }

    @Override
    public boolean isValid(StudentUsn usn) {
        return usn != null && pattern.matcher(usn.value()).matches();
    }

    @Override
    public String policyDescription() {
        return description;
    }
}
