package com.opscore.eomp.organizations;

import java.util.Arrays;
import java.util.Optional;

public enum OrganizationRole {
    ORG_ADMIN,
    OPERATIONS_MANAGER,
    SUPERVISOR,
    TECHNICIAN,
    AUDITOR;

    public static Optional<OrganizationRole> fromCode(String code) {
        return Arrays.stream(values()).filter(role -> role.name().equals(code)).findFirst();
    }
}
