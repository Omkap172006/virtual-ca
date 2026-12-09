package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.banking.BankCsvColumnMapping;
import com.virtualca.dto.accounting.banking.BankStatementPreviewRowDto;
import com.virtualca.model.accounting.BankTransactionDirection;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.util.*;

@Component
public class BankStatementCsvParser {

    public static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    public static final int MAX_ROWS = 5_000;

    private static final List<DateTimeFormatter> SUPPORTED_DATE_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE,
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("MM/dd/yyyy"),
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd MMM yyyy").toFormatter(Locale.ENGLISH),
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("dd-MMM-yyyy").toFormatter(Locale.ENGLISH)
    );

    public ParsedStatement parse(InputStream inputStream, long sizeBytes, BankCsvColumnMapping mapping) {
        if (inputStream == null || sizeBytes <= 0) {
            throw new IllegalArgumentException("Uploaded CSV file is empty");
        }
        if (sizeBytes > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("CSV file exceeds maximum allowed size of 5 MB");
        }

        BankCsvColumnMapping effectiveMapping = mapping != null ? mapping : new BankCsvColumnMapping();
        DateTimeFormatter explicitFormatter = buildExplicitFormatter(effectiveMapping.getDateFormat());

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)))) {

            List<String> headers = readCsvRecord(reader);
            if (headers == null || headers.isEmpty()) {
                throw new IllegalArgumentException("CSV file has no header row");
            }
            if (!headers.get(0).isEmpty() && headers.get(0).charAt(0) == '\uFEFF') {
                headers.set(0, headers.get(0).substring(1));
            }
            for (int i = 0; i < headers.size(); i++) {
                headers.set(i, headers.get(i).trim());
            }

            Map<String, Integer> headerIndex = new LinkedHashMap<>();
            for (int i = 0; i < headers.size(); i++) {
                String key = headers.get(i).toLowerCase(Locale.ROOT);
                if (!key.isEmpty()) {
                    headerIndex.putIfAbsent(key, i);
                }
            }

            int dateIdx = requireColumn(headerIndex, effectiveMapping.getDateColumn(), "Date");
            int descIdx = requireColumn(headerIndex, effectiveMapping.getDescriptionColumn(), "Description");
            Integer debitIdx = null;
            Integer creditIdx = null;
            Integer signedAmtIdx = null;
            if (effectiveMapping.isUseSignedAmount()) {
                signedAmtIdx = requireColumn(headerIndex, effectiveMapping.getSignedAmountColumn(), "Signed Amount");
            } else {
                debitIdx = optionalColumn(headerIndex, effectiveMapping.getDebitColumn());
                creditIdx = optionalColumn(headerIndex, effectiveMapping.getCreditColumn());
                if (debitIdx == null && creditIdx == null) {
                    throw new IllegalArgumentException("Missing mandatory Debit/Credit columns in CSV header");
                }
            }
            Integer refIdx = optionalColumn(headerIndex, effectiveMapping.getReferenceColumn());
            Integer valDateIdx = optionalColumn(headerIndex, effectiveMapping.getValueDateColumn());
            Integer balIdx = optionalColumn(headerIndex, effectiveMapping.getBalanceColumn());

            List<ParsedRow> parsedRows = new ArrayList<>();
            int rowNum = 0;
            List<String> record;
            while ((record = readCsvRecord(reader)) != null) {
                if (isBlankRecord(record)) {
                    continue;
                }
                rowNum++;
                if (rowNum > MAX_ROWS) {
                    throw new IllegalArgumentException("CSV exceeds maximum allowed limit of " + MAX_ROWS + " rows");
                }
                parsedRows.add(parseSingleRow(
                        rowNum, record, dateIdx, descIdx, debitIdx, creditIdx, signedAmtIdx,
                        refIdx, valDateIdx, balIdx, effectiveMapping.isUseSignedAmount(), explicitFormatter));
            }

            if (parsedRows.isEmpty()) {
                throw new IllegalArgumentException("CSV file contains no transaction rows");
            }
            return new ParsedStatement(headers, parsedRows);
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("Unsupported file encoding; CSV must be valid UTF-8", e);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read CSV file", e);
        }
    }

    private ParsedRow parseSingleRow(int rowNum,
                                     List<String> cols,
                                     int dateIdx,
                                     int descIdx,
                                     Integer debitIdx,
                                     Integer creditIdx,
                                     Integer signedAmtIdx,
                                     Integer refIdx,
                                     Integer valDateIdx,
                                     Integer balIdx,
                                     boolean useSignedAmount,
                                     DateTimeFormatter explicitFormatter) {
        try {
            LocalDate txDate = parseDate(cell(cols, dateIdx), explicitFormatter, "transaction date", true);
            LocalDate valDate = valDateIdx != null ? parseDate(cell(cols, valDateIdx), explicitFormatter, "value date", false) : null;
            String desc = normalizeWhitespace(cell(cols, descIdx));
            if (desc.isEmpty()) {
                return rejected(rowNum, "Description is required");
            }
            if (desc.length() > 500) {
                desc = desc.substring(0, 500);
            }
            String ref = refIdx != null ? trimToNull(normalizeWhitespace(cell(cols, refIdx))) : null;
            if (ref != null && ref.length() > 120) {
                ref = ref.substring(0, 120);
            }
            BigDecimal balance = balIdx != null ? parseAmountOptional(cell(cols, balIdx), "running balance") : null;

            BankTransactionDirection direction;
            BigDecimal amount;
            if (useSignedAmount) {
                BigDecimal signed = parseAmountOptional(cell(cols, signedAmtIdx), "amount");
                if (signed == null || signed.compareTo(BigDecimal.ZERO) == 0) {
                    return rejected(rowNum, "Signed amount must be non-zero");
                }
                if (signed.compareTo(BigDecimal.ZERO) > 0) {
                    direction = BankTransactionDirection.CREDIT;
                    amount = signed;
                } else {
                    direction = BankTransactionDirection.DEBIT;
                    amount = signed.abs();
                }
            } else {
                BigDecimal debit = debitIdx != null ? parseAmountOptional(cell(cols, debitIdx), "debit") : null;
                BigDecimal credit = creditIdx != null ? parseAmountOptional(cell(cols, creditIdx), "credit") : null;
                boolean hasDebit = debit != null && debit.compareTo(BigDecimal.ZERO) != 0;
                boolean hasCredit = credit != null && credit.compareTo(BigDecimal.ZERO) != 0;
                if (hasDebit && hasCredit) {
                    return rejected(rowNum, "Both debit and credit amounts cannot be populated on the same row");
                }
                if (!hasDebit && !hasCredit) {
                    return rejected(rowNum, "Either debit or credit amount must be positive");
                }
                if (hasDebit) {
                    if (debit.compareTo(BigDecimal.ZERO) <= 0) {
                        return rejected(rowNum, "Debit amount must be positive");
                    }
                    direction = BankTransactionDirection.DEBIT;
                    amount = debit;
                } else {
                    if (credit.compareTo(BigDecimal.ZERO) <= 0) {
                        return rejected(rowNum, "Credit amount must be positive");
                    }
                    direction = BankTransactionDirection.CREDIT;
                    amount = credit;
                }
            }
            if (amount.stripTrailingZeros().scale() > 4) {
                return rejected(rowNum, "Amount supports at most 4 decimal places");
            }
            return new ParsedRow(rowNum, txDate, valDate, desc, ref, direction, amount, balance, true, null);
        } catch (IllegalArgumentException ex) {
            return rejected(rowNum, ex.getMessage());
        }
    }

    public static String computeFingerprint(UUID orgId,
                                            UUID bankAccountId,
                                            LocalDate txDate,
                                            BankTransactionDirection direction,
                                            BigDecimal amount,
                                            String ref,
                                            String desc,
                                            LocalDate valDate,
                                            BigDecimal runningBalance) {
        String normRef = ref != null ? normalizeWhitespace(ref).toUpperCase(Locale.ROOT) : "";
        String normDesc = normalizeWhitespace(desc).toUpperCase(Locale.ROOT);
        String payload = String.join("|",
                orgId.toString(),
                bankAccountId.toString(),
                txDate.toString(),
                direction.name(),
                amount.stripTrailingZeros().toPlainString(),
                normRef,
                normDesc,
                valDate != null ? valDate.toString() : "",
                runningBalance != null ? runningBalance.stripTrailingZeros().toPlainString() : "");
        return sha256Hex(payload.getBytes(StandardCharsets.UTF_8));
    }

    public static String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static DateTimeFormatter buildExplicitFormatter(String pattern) {
        if (pattern == null || pattern.isBlank()) {
            return null;
        }
        return new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern.trim()).toFormatter(Locale.ENGLISH);
    }

    private static LocalDate parseDate(String raw, DateTimeFormatter explicit, String label, boolean required) {
        String trimmed = trimToNull(raw);
        if (trimmed == null) {
            if (required) throw new IllegalArgumentException("Missing " + label);
            return null;
        }
        if (explicit != null) {
            try {
                return LocalDate.parse(trimmed, explicit);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Invalid " + label + ": '" + trimmed + "'");
            }
        }
        for (DateTimeFormatter fmt : SUPPORTED_DATE_FORMATS) {
            try {
                return LocalDate.parse(trimmed, fmt);
            } catch (DateTimeParseException ignored) {}
        }
        throw new IllegalArgumentException("Unsupported " + label + " format: '" + trimmed + "'");
    }

    private static BigDecimal parseAmountOptional(String raw, String label) {
        String trimmed = trimToNull(raw);
        if (trimmed == null || "-".equals(trimmed)) {
            return null;
        }
        boolean negParens = trimmed.startsWith("(") && trimmed.endsWith(")");
        String cleaned = negParens ? trimmed.substring(1, trimmed.length() - 1) : trimmed;
        cleaned = cleaned.replaceAll("[₹$€,\\s]", "").replaceAll("(?i)^INR", "").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        try {
            BigDecimal val = new BigDecimal(cleaned);
            return negParens ? val.negate() : val;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid " + label + " amount: '" + trimmed + "'");
        }
    }

    private static int requireColumn(Map<String, Integer> headerIndex, String columnName, String label) {
        if (columnName == null || columnName.isBlank()) {
            throw new IllegalArgumentException("Missing mapping for mandatory column: " + label);
        }
        Integer idx = headerIndex.get(columnName.trim().toLowerCase(Locale.ROOT));
        if (idx == null) {
            throw new IllegalArgumentException("Mandatory column '" + columnName + "' (" + label + ") not found in CSV header");
        }
        return idx;
    }

    private static Integer optionalColumn(Map<String, Integer> headerIndex, String columnName) {
        if (columnName == null || columnName.isBlank()) {
            return null;
        }
        return headerIndex.get(columnName.trim().toLowerCase(Locale.ROOT));
    }

    private static List<String> readCsvRecord(BufferedReader reader) throws IOException {
        String line = reader.readLine();
        if (line == null) {
            return null;
        }
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        while (true) {
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (inQuotes) {
                    if (c == '"') {
                        if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                            current.append('"');
                            i++;
                        } else {
                            inQuotes = false;
                        }
                    } else {
                        current.append(c);
                    }
                } else {
                    if (c == '"') {
                        inQuotes = true;
                    } else if (c == ',') {
                        fields.add(current.toString());
                        current.setLength(0);
                    } else {
                        current.append(c);
                    }
                }
            }
            if (!inQuotes) {
                break;
            }
            String nextLine = reader.readLine();
            if (nextLine == null) {
                throw new IllegalArgumentException("Malformed CSV: unclosed quoted field");
            }
            current.append('\n');
            line = nextLine;
        }
        fields.add(current.toString());
        return fields;
    }

    private static boolean isBlankRecord(List<String> record) {
        return record.stream().allMatch(s -> s == null || s.trim().isEmpty());
    }

    private static String cell(List<String> cols, int idx) {
        return idx >= 0 && idx < cols.size() ? cols.get(idx) : "";
    }

    private static String normalizeWhitespace(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static String trimToNull(String s) {
        return (s != null && !s.isBlank()) ? s.trim() : null;
    }

    private static ParsedRow rejected(int rowNum, String msg) {
        return new ParsedRow(rowNum, null, null, null, null, null, null, null, false, msg);
    }

    public record ParsedRow(
            int rowNumber,
            LocalDate transactionDate,
            LocalDate valueDate,
            String description,
            String referenceNumber,
            BankTransactionDirection direction,
            BigDecimal amount,
            BigDecimal runningBalance,
            boolean valid,
            String errorMessage
    ) {
        public BankStatementPreviewRowDto toPreviewDto(String status, String message) {
            return new BankStatementPreviewRowDto(
                    rowNumber, transactionDate, valueDate, description, referenceNumber,
                    direction, amount, runningBalance, status, message);
        }
    }

    public record ParsedStatement(List<String> headers, List<ParsedRow> rows) {}
}
