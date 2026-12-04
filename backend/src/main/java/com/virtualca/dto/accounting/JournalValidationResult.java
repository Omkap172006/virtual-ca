package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public class JournalValidationResult {

    private boolean valid;
    private boolean balanced;
    private BigDecimal totalDebit = BigDecimal.ZERO;
    private BigDecimal totalCredit = BigDecimal.ZERO;
    private BigDecimal difference = BigDecimal.ZERO;
    private List<String> errors = new ArrayList<>();
    private List<String> warnings = new ArrayList<>();

    public JournalValidationResult() {}

    public JournalValidationResult(boolean valid, boolean balanced,
                                   BigDecimal totalDebit, BigDecimal totalCredit,
                                   BigDecimal difference,
                                   List<String> errors, List<String> warnings) {
        this.valid = valid;
        this.balanced = balanced;
        this.totalDebit = totalDebit != null ? totalDebit.setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.totalCredit = totalCredit != null ? totalCredit.setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.difference = difference != null ? difference.setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        this.errors = errors != null ? errors : new ArrayList<>();
        this.warnings = warnings != null ? warnings : new ArrayList<>();
    }

    public boolean isValid() { return valid; }
    public void setValid(boolean valid) { this.valid = valid; }

    public boolean isBalanced() { return balanced; }
    public void setBalanced(boolean balanced) { this.balanced = balanced; }

    public BigDecimal getTotalDebit() { return totalDebit; }
    public void setTotalDebit(BigDecimal totalDebit) { this.totalDebit = totalDebit; }

    public BigDecimal getTotalCredit() { return totalCredit; }
    public void setTotalCredit(BigDecimal totalCredit) { this.totalCredit = totalCredit; }

    public BigDecimal getDifference() { return difference; }
    public void setDifference(BigDecimal difference) { this.difference = difference; }

    public List<String> getErrors() { return errors; }
    public void setErrors(List<String> errors) { this.errors = errors; }

    public List<String> getWarnings() { return warnings; }
    public void setWarnings(List<String> warnings) { this.warnings = warnings; }

    public void addError(String error) {
        this.errors.add(error);
        this.valid = false;
    }

    public void addWarning(String warning) {
        this.warnings.add(warning);
    }
}

