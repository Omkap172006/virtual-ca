package com.virtualca.dto.accounting;

import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.NormalBalance;

import java.util.List;

public class TemplateDetailDto {
    private String id;
    private String name;
    private String description;
    private List<TemplateAccountItem> accounts;

    public static class TemplateAccountItem {
        private String code;
        private String name;
        private AccountType type;
        private String subtype;
        private NormalBalance normalBalance;
        private String description;

        public TemplateAccountItem() {}

        public TemplateAccountItem(String code, String name, AccountType type, String subtype,
                                   NormalBalance normalBalance, String description) {
            this.code = code;
            this.name = name;
            this.type = type;
            this.subtype = subtype;
            this.normalBalance = normalBalance;
            this.description = description;
        }

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public AccountType getType() { return type; }
        public void setType(AccountType type) { this.type = type; }
        public String getSubtype() { return subtype; }
        public void setSubtype(String subtype) { this.subtype = subtype; }
        public NormalBalance getNormalBalance() { return normalBalance; }
        public void setNormalBalance(NormalBalance normalBalance) { this.normalBalance = normalBalance; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

    public TemplateDetailDto() {}

    public TemplateDetailDto(String id, String name, String description, List<TemplateAccountItem> accounts) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.accounts = accounts;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<TemplateAccountItem> getAccounts() { return accounts; }
    public void setAccounts(List<TemplateAccountItem> accounts) { this.accounts = accounts; }
}

