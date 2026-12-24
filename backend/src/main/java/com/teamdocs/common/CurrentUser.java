package com.teamdocs.common;

public record CurrentUser(Long id, String username, String displayName, String systemRole) {

    public boolean isAdmin() {
        return "ADMIN".equals(systemRole);
    }
}