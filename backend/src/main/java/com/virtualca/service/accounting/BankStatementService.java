package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.BankAccountRepository;
import com.virtualca.repository.accounting.BankStatementImportRepository;
import com.virtualca.repository.accounting.BankStatementTransactionRepository;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.BankStatementCsvParser.ParsedRow;
import com.virtualca.service.accounting.BankStatementCsvParser.ParsedStatement;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class BankStatementService {

    public static final int MAX_EXPORT_ROWS = 10_000;
    private static final int MAX_PAGE_SIZE = 100;

    private final BankAccountRepository bankAccountRepository;
    private final BankStatementImportRepository importRepository;
    private final BankStatementTransactionRepository transactionRepository;
    private final BankStatementCsvParser csvParser;
    private final AuditLogService auditLogService;

    public BankStatementService(BankAccountRepository bankAccountRepository,
                                BankStatementImportRepository importRepository,
                                BankStatementTransactionRepository transactionRepository,
                                BankStatementCsvParser csvParser,
                                AuditLogService auditLogService) {
        this.bankAccountRepository = bankAccountRepository;
        this.importRepository = importRepository;
        this.transactionRepository = transactionRepository;
        this.csvParser = csvParser;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public BankStatementImportResponse previewImport(UUID organizationId,
                                                     UUID bankAccountId,
                                                     MultipartFile file,
                                                     BankCsvColumnMapping mapping) {
        BankAccount bank = bankAccountRepository.findByIdAndOrganizationId(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found in organization"));
        if (!bank.isActive()) {
            throw new IllegalStateException("Cannot import statements into an inactive bank account");
        }
        byte[] bytes = readFileBytesBounded(file);
        ParsedStatement parsed = csvParser.parse(new ByteArrayInputStream(bytes), bytes.length, mapping);
        EvaluationResult eval = evaluateRows(organizationId, bankAccountId, parsed.rows());

        return new BankStatementImportResponse(
                null,
                organizationId,
                bankAccountId,
                sanitizeFilename(file.getOriginalFilename()),
                "CSV",
                BankImportStatus.PREVIEWED,
                parsed.rows().size(),
                eval.acceptedCount(),
                eval.rejectedCount(),
                eval.duplicateCount(),
                eval.minDate(),
                eval.maxDate(),
                OffsetDateTime.now(),
                parsed.headers(),
                eval.previewRows()
        );
    }

    @Transactional
    public BankStatementImportResponse commitImport(UUID organizationId,
                                                    UUID bankAccountId,
                                                    MultipartFile file,
                                                    BankCsvColumnMapping mapping,
                                                    UUID actorUserId,
                                                    String actorEmail) {
        BankAccount bank = bankAccountRepository.findByIdAndOrganizationIdForUpdate(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found in organization"));
        if (!bank.isActive()) {
            throw new IllegalStateException("Cannot import statements into an inactive bank account");
        }

        byte[] bytes = readFileBytesBounded(file);
        ParsedStatement parsed = csvParser.parse(new ByteArrayInputStream(bytes), bytes.length, mapping);
        EvaluationResult eval = evaluateRows(organizationId, bankAccountId, parsed.rows());

        BankImportStatus finalStatus;
        if (eval.acceptedCount() == 0 && eval.rejectedCount() > 0) {
            finalStatus = BankImportStatus.FAILED;
        } else if (eval.rejectedCount() > 0) {
            finalStatus = BankImportStatus.COMPLETED_WITH_ERRORS;
        } else {
            finalStatus = BankImportStatus.COMPLETED;
        }

        String safeFilename = sanitizeFilename(file.getOriginalFilename());
        BankStatementImport batch = new BankStatementImport();
        batch.setOrganizationId(organizationId);
        batch.setBankAccountId(bankAccountId);
        batch.setOriginalFilename(safeFilename);
        batch.setSourceFormat("CSV");
        batch.setStatus(finalStatus);
        batch.setTotalRows(parsed.rows().size());
        batch.setAcceptedRows(eval.acceptedCount());
        batch.setRejectedRows(eval.rejectedCount());
        batch.setDuplicateRows(eval.duplicateCount());
        batch.setStatementFromDate(eval.minDate());
        batch.setStatementToDate(eval.maxDate());
        batch.setContentSha256(BankStatementCsvParser.sha256Hex(bytes));
        batch.setImportedBy(actorUserId);
        batch.setImportedAt(OffsetDateTime.now());
        BankStatementImport savedBatch = importRepository.saveAndFlush(batch);

        if (!eval.validTransactions().isEmpty()) {
            List<BankStatementTransaction> toSave = new ArrayList<>(eval.validTransactions().size());
            for (ValidCandidate vc : eval.validTransactions()) {
                ParsedRow r = vc.row();
                BankStatementTransaction tx = new BankStatementTransaction();
                tx.setOrganizationId(organizationId);
                tx.setBankAccountId(bankAccountId);
                tx.setImportBatchId(savedBatch.getId());
                tx.setRowNumber(r.rowNumber());
                tx.setTransactionDate(r.transactionDate());
                tx.setValueDate(r.valueDate());
                tx.setDescription(r.description());
                tx.setReferenceNumber(r.referenceNumber());
                tx.setDirection(r.direction());
                tx.setAmount(r.amount());
                tx.setRunningBalance(r.runningBalance());
                tx.setMatchedAmount(BigDecimal.ZERO);
                tx.setDedupHash(vc.hash());
                tx.setStatus(BankTransactionStatus.UNMATCHED);
                toSave.add(tx);
            }
            transactionRepository.saveAll(toSave);
            transactionRepository.flush();
        }

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "BANK_STATEMENT_IMPORTED",
                "Import batch " + savedBatch.getId() + " (" + safeFilename + "): accepted=" + eval.acceptedCount()
                        + ", duplicates=" + eval.duplicateCount() + ", rejected=" + eval.rejectedCount());

        return new BankStatementImportResponse(
                savedBatch.getId(),
                organizationId,
                bankAccountId,
                safeFilename,
                savedBatch.getSourceFormat(),
                savedBatch.getStatus(),
                savedBatch.getTotalRows(),
                savedBatch.getAcceptedRows(),
                savedBatch.getRejectedRows(),
                savedBatch.getDuplicateRows(),
                savedBatch.getStatementFromDate(),
                savedBatch.getStatementToDate(),
                savedBatch.getImportedAt(),
                parsed.headers(),
                eval.previewRows()
        );
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<BankStatementImportResponse> listImports(UUID organizationId,
                                                                      UUID bankAccountId,
                                                                      int page,
                                                                      int size) {
        bankAccountRepository.findByIdAndOrganizationId(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found in organization"));
        Page<BankStatementImport> p = importRepository.findByOrganizationIdAndBankAccountIdOrderByImportedAtDesc(
                organizationId, bankAccountId, PageRequest.of(safePage(page), safeSize(size)));
        List<BankStatementImportResponse> content = p.getContent().stream().map(this::toImportSummary).toList();
        return new PaginatedResponse<>(content, p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages(), p.isLast());
    }

    @Transactional(readOnly = true)
    public BankStatementImportResponse getImport(UUID organizationId, UUID importId) {
        BankStatementImport imp = importRepository.findByIdAndOrganizationId(importId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Statement import not found in organization"));
        return toImportSummary(imp);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<BankStatementTransactionResponse> listTransactions(UUID organizationId,
                                                                                UUID bankAccountId,
                                                                                UUID importBatchId,
                                                                                BankTransactionDirection direction,
                                                                                BankTransactionStatus status,
                                                                                LocalDate fromDate,
                                                                                LocalDate toDate,
                                                                                String search,
                                                                                int page,
                                                                                int size) {
        BankAccount bank = bankAccountRepository.findByIdAndOrganizationId(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found in organization"));
        String searchPattern = (search != null && !search.isBlank())
                ? "%" + search.trim().toLowerCase(Locale.ROOT) + "%"
                : null;
        Specification<BankStatementTransaction> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("organizationId"), organizationId));
            predicates.add(cb.equal(root.get("bankAccountId"), bankAccountId));
            if (importBatchId != null) {
                predicates.add(cb.equal(root.get("importBatchId"), importBatchId));
            }
            if (direction != null) {
                predicates.add(cb.equal(root.get("direction"), direction));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("transactionDate"), fromDate));
            }
            if (toDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("transactionDate"), toDate));
            }
            if (searchPattern != null) {
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("description")), searchPattern),
                        cb.like(cb.lower(cb.coalesce(root.get("referenceNumber"), "")), searchPattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Sort sort = Sort.by(Sort.Order.desc("transactionDate"), Sort.Order.asc("rowNumber"), Sort.Order.asc("id"));
        Page<BankStatementTransaction> p = transactionRepository.findAll(
                spec, PageRequest.of(safePage(page), safeSize(size), sort));
        List<BankStatementTransactionResponse> content = p.getContent().stream()
                .map(t -> toTxResponse(t, bank))
                .toList();
        return new PaginatedResponse<>(content, p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages(), p.isLast());
    }

    @Transactional(readOnly = true)
    public BankStatementTransactionResponse getTransaction(UUID organizationId, UUID transactionId) {
        BankStatementTransaction tx = transactionRepository.findByIdAndOrganizationId(transactionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank transaction not found in organization"));
        BankAccount bank = bankAccountRepository.findByIdAndOrganizationId(tx.getBankAccountId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found in organization"));
        return toTxResponse(tx, bank);
    }

    @Transactional(readOnly = true)
    public byte[] exportTransactionsCsv(UUID organizationId,
                                        UUID bankAccountId,
                                        UUID importBatchId,
                                        BankTransactionDirection direction,
                                        BankTransactionStatus status,
                                        LocalDate fromDate,
                                        LocalDate toDate,
                                        String search) {
        StringBuilder sb = new StringBuilder();
        sb.append("Date,Value Date,Direction,Amount (INR),Reference #,Description,Running Balance (INR),Status\r\n");
        int page = 0;
        while (true) {
            PaginatedResponse<BankStatementTransactionResponse> res = listTransactions(
                    organizationId, bankAccountId, importBatchId, direction, status, fromDate, toDate, search, page, MAX_PAGE_SIZE);
            if (res.getTotalElements() > MAX_EXPORT_ROWS) {
                throw new IllegalArgumentException("Export exceeds maximum limit of " + MAX_EXPORT_ROWS + " rows");
            }
            for (BankStatementTransactionResponse r : res.getContent()) {
                sb.append(csvCell(String.valueOf(r.transactionDate()))).append(',')
                        .append(csvCell(r.valueDate() != null ? r.valueDate().toString() : "")).append(',')
                        .append(csvCell(r.direction().name())).append(',')
                        .append(csvCell(r.amount().toPlainString())).append(',')
                        .append(csvCell(r.referenceNumber())).append(',')
                        .append(csvCell(r.description())).append(',')
                        .append(csvCell(r.runningBalance() != null ? r.runningBalance().toPlainString() : "")).append(',')
                        .append(csvCell(r.status().name())).append("\r\n");
            }
            if (res.isLast() || res.getContent().isEmpty()) {
                break;
            }
            page++;
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private EvaluationResult evaluateRows(UUID organizationId, UUID bankAccountId, List<ParsedRow> rows) {
        List<String> candidateHashes = new ArrayList<>();
        Map<Integer, String> rowHashMap = new HashMap<>();
        for (ParsedRow r : rows) {
            if (r.valid()) {
                String hash = BankStatementCsvParser.computeFingerprint(
                        organizationId, bankAccountId, r.transactionDate(), r.direction(),
                        r.amount(), r.referenceNumber(), r.description(), r.valueDate(), r.runningBalance());
                candidateHashes.add(hash);
                rowHashMap.put(r.rowNumber(), hash);
            }
        }

        Set<String> existingHashes = candidateHashes.isEmpty()
                ? Set.of()
                : transactionRepository.findExistingHashes(organizationId, bankAccountId, candidateHashes);
        Set<String> seenInBatch = new HashSet<>();

        List<BankStatementPreviewRowDto> previewRows = new ArrayList<>(rows.size());
        List<ValidCandidate> validTxs = new ArrayList<>();
        int accepted = 0;
        int rejected = 0;
        int duplicates = 0;
        LocalDate minDate = null;
        LocalDate maxDate = null;

        for (ParsedRow r : rows) {
            if (!r.valid()) {
                rejected++;
                previewRows.add(r.toPreviewDto("REJECTED", r.errorMessage()));
                continue;
            }
            String hash = rowHashMap.get(r.rowNumber());
            if (existingHashes.contains(hash) || !seenInBatch.add(hash)) {
                duplicates++;
                previewRows.add(r.toPreviewDto("DUPLICATE", "Duplicate transaction already exists in batch or prior import"));
                continue;
            }
            accepted++;
            validTxs.add(new ValidCandidate(r, hash));
            previewRows.add(r.toPreviewDto("VALID", null));
            if (minDate == null || r.transactionDate().isBefore(minDate)) minDate = r.transactionDate();
            if (maxDate == null || r.transactionDate().isAfter(maxDate)) maxDate = r.transactionDate();
        }
        return new EvaluationResult(accepted, rejected, duplicates, minDate, maxDate, previewRows, validTxs);
    }

    private static byte[] readFileBytesBounded(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Uploaded CSV file is empty");
        }
        if (file.getSize() > BankStatementCsvParser.MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("CSV file exceeds maximum allowed size of 5 MB");
        }
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length > BankStatementCsvParser.MAX_FILE_SIZE_BYTES) {
                throw new IllegalArgumentException("CSV file exceeds maximum allowed size of 5 MB");
            }
            return bytes;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read uploaded CSV file", e);
        }
    }

    private static String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "statement.csv";
        }
        String name = raw.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[^a-zA-Z0-9._-]", "_");
        return name.length() > 255 ? name.substring(0, 255) : name;
    }

    private static String csvCell(String val) {
        String safe = ArApExportService.escapeSpreadsheetFormula(val);
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }

    private BankStatementImportResponse toImportSummary(BankStatementImport imp) {
        return new BankStatementImportResponse(
                imp.getId(), imp.getOrganizationId(), imp.getBankAccountId(),
                imp.getOriginalFilename(), imp.getSourceFormat(), imp.getStatus(),
                imp.getTotalRows(), imp.getAcceptedRows(), imp.getRejectedRows(), imp.getDuplicateRows(),
                imp.getStatementFromDate(), imp.getStatementToDate(), imp.getImportedAt(),
                List.of(), List.of());
    }

    private BankStatementTransactionResponse toTxResponse(BankStatementTransaction t, BankAccount b) {
        return new BankStatementTransactionResponse(
                t.getId(), t.getOrganizationId(), t.getBankAccountId(),
                b.getBankName(), b.getAccountNumberMasked(), t.getImportBatchId(), t.getRowNumber(),
                t.getTransactionDate(), t.getValueDate(), t.getDescription(), t.getReferenceNumber(),
                t.getDirection(), t.getAmount(), t.getRunningBalance(), t.getMatchedAmount(),
                t.getStatus(), t.getCreatedAt());
    }

    private static int safePage(int page) { return Math.max(0, page); }
    private static int safeSize(int size) { return Math.min(MAX_PAGE_SIZE, Math.max(1, size)); }

    private record ValidCandidate(ParsedRow row, String hash) {}
    private record EvaluationResult(
            int acceptedCount,
            int rejectedCount,
            int duplicateCount,
            LocalDate minDate,
            LocalDate maxDate,
            List<BankStatementPreviewRowDto> previewRows,
            List<ValidCandidate> validTransactions
    ) {}
}
