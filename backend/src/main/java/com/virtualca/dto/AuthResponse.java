package com.virtualca.dto;

import java.util.List;
import java.util.UUID;

public class AuthResponse {

    private String token;
    private String type = "Bearer";
    private UserResponse user;
    private List<UUID> organizationIds;

    public AuthResponse() {}

    public AuthResponse(String token, String type, UserResponse user, List<UUID> organizationIds) {
        this.token = token;
        this.type = type != null ? type : "Bearer";
        this.user = user;
        this.organizationIds = organizationIds;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String token;
        private String type = "Bearer";
        private UserResponse user;
        private List<UUID> organizationIds;

        public Builder token(String token) {
            this.token = token;
            return this;
        }

        public Builder type(String type) {
            this.type = type;
            return this;
        }

        public Builder user(UserResponse user) {
            this.user = user;
            return this;
        }

        public Builder organizationIds(List<UUID> organizationIds) {
            this.organizationIds = organizationIds;
            return this;
        }

        public AuthResponse build() {
            return new AuthResponse(token, type, user, organizationIds);
        }
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public UserResponse getUser() {
        return user;
    }

    public void setUser(UserResponse user) {
        this.user = user;
    }

    public List<UUID> getOrganizationIds() {
        return organizationIds;
    }

    public void setOrganizationIds(List<UUID> organizationIds) {
        this.organizationIds = organizationIds;
    }
}
