package com.virtualca.dto.accounting.banking;

import java.util.ArrayList;
import java.util.List;

public class BankMatchCreateRequest {
    private List<BankMatchLineRequest> lines = new ArrayList<>();

    public BankMatchCreateRequest() {}

    public BankMatchCreateRequest(List<BankMatchLineRequest> lines) {
        this.lines = lines != null ? lines : new ArrayList<>();
    }

    public List<BankMatchLineRequest> getLines() { return lines; }
    public void setLines(List<BankMatchLineRequest> lines) { this.lines = lines != null ? lines : new ArrayList<>(); }
}
