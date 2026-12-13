package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.gst.GstinValidator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class CustomerSupplierService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[+]?[0-9\\s\\-()]{7,20}$");
    private static final Pattern PAN_PATTERN = Pattern.compile("^[A-Z]{5}[0-9]{4}[A-Z]{1}$");

    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;
    private final ChartOfAccountRepository accountRepository;
    private final JournalEntryLineRepository lineRepository;
    private final AccountingVoucherRepository voucherRepository;
    private final AuditLogService auditLogService;

    public CustomerSupplierService(CustomerRepository customerRepository,
                                   SupplierRepository supplierRepository,
                                   ChartOfAccountRepository accountRepository,
                                   JournalEntryLineRepository lineRepository,
                                   AccountingVoucherRepository voucherRepository,
                                   AuditLogService auditLogService) {
        this.customerRepository = customerRepository;
        this.supplierRepository = supplierRepository;
        this.accountRepository = accountRepository;
        this.lineRepository = lineRepository;
        this.voucherRepository = voucherRepository;
        this.auditLogService = auditLogService;
    }

    // =========================================================================
    // PART 1: CUSTOMERS
    // =========================================================================

    private static class PartyBatchContext {
        final Map<UUID, ChartOfAccount> accountsById = new HashMap<>();
        final Map<UUID, Long> partyCountByAccountId = new HashMap<>();
        final Map<UUID, List<JournalEntryLine>> postedLinesByAccountId = new HashMap<>();
        final Map<UUID, AccountingVoucher> vouchersByJeId = new HashMap<>();
    }

    private PartyBatchContext buildCustomerBatchContext(UUID organizationId, List<Customer> customers) {
        PartyBatchContext ctx = new PartyBatchContext();
        if (customers == null || customers.isEmpty()) return ctx;
        accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId)
                .forEach(a -> ctx.accountsById.put(a.getId(), a));
        List<Customer> allCustomers = customerRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        List<Customer> sourceForCounts = (allCustomers != null && !allCustomers.isEmpty()) ? allCustomers : customers;
        for (Customer c : sourceForCounts) {
            if (c.getReceivableAccountId() != null) {
                ctx.partyCountByAccountId.merge(c.getReceivableAccountId(), 1L, Long::sum);
            }
        }
        preloadLinesAndVouchers(organizationId, customers.stream()
                .map(Customer::getReceivableAccountId).filter(Objects::nonNull).collect(Collectors.toSet()), ctx);
        return ctx;
    }

    private PartyBatchContext buildSupplierBatchContext(UUID organizationId, List<Supplier> suppliers) {
        PartyBatchContext ctx = new PartyBatchContext();
        if (suppliers == null || suppliers.isEmpty()) return ctx;
        accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId)
                .forEach(a -> ctx.accountsById.put(a.getId(), a));
        List<Supplier> allSuppliers = supplierRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        List<Supplier> sourceForCounts = (allSuppliers != null && !allSuppliers.isEmpty()) ? allSuppliers : suppliers;
        for (Supplier s : sourceForCounts) {
            if (s.getPayableAccountId() != null) {
                ctx.partyCountByAccountId.merge(s.getPayableAccountId(), 1L, Long::sum);
            }
        }
        preloadLinesAndVouchers(organizationId, suppliers.stream()
                .map(Supplier::getPayableAccountId).filter(Objects::nonNull).collect(Collectors.toSet()), ctx);
        return ctx;
    }

    private void preloadLinesAndVouchers(UUID organizationId, Set<UUID> accountIds, PartyBatchContext ctx) {
        Set<UUID> allJeIds = new HashSet<>();
        for (UUID accId : accountIds) {
            List<JournalEntryLine> lines = lineRepository.findPostedLinesForAccountAndDateRange(organizationId, accId, null, null);
            ctx.postedLinesByAccountId.put(accId, lines != null ? lines : Collections.emptyList());
            if (lines != null) {
                for (JournalEntryLine l : lines) {
                    if (l.getJournalEntry() != null && l.getJournalEntry().getId() != null) {
                        allJeIds.add(l.getJournalEntry().getId());
                    }
                }
            }
        }
        if (voucherRepository != null && !allJeIds.isEmpty()) {
            voucherRepository.findByOrganizationIdAndJournalEntryIdIn(organizationId, allJeIds)
                    .forEach(v -> {
                        if (v.getJournalEntryId() != null) {
                            ctx.vouchersByJeId.put(v.getJournalEntryId(), v);
                        }
                    });
        }
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> getCustomers(UUID organizationId) {
        List<Customer> customers = customerRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        PartyBatchContext ctx = buildCustomerBatchContext(organizationId, customers);
        return customers.stream()
                .map(c -> mapCustomer(c, true, ctx))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<CustomerResponse> getCustomersPaginated(
            UUID organizationId, String search, Boolean isActive, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), Sort.by("name").ascending());
        String s = (search != null && !search.isBlank()) ? search.trim() : null;
        Page<Customer> pageResult = customerRepository.searchCustomers(organizationId, s, isActive, pageable);

        PartyBatchContext ctx = buildCustomerBatchContext(organizationId, pageResult.getContent());
        List<CustomerResponse> dtoList = pageResult.getContent().stream()
                .map(c -> mapCustomer(c, true, ctx))
                .collect(Collectors.toList());

        return new PaginatedResponse<>(
                dtoList,
                pageResult.getNumber(),
                pageResult.getSize(),
                pageResult.getTotalElements(),
                pageResult.getTotalPages(),
                pageResult.isLast()
        );
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomerById(UUID organizationId, UUID customerId) {
        Customer customer = customerRepository.findByIdAndOrganizationId(customerId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));
        return mapCustomer(customer, true);
    }

    @Transactional
    public CustomerResponse createCustomer(UUID organizationId, CustomerRequest request,
                                           UUID actorUserId, String actorEmail) {
        String code = resolveCustomerCode(organizationId, request.getCustomerCode(), null);
        validateTaxIdentifiers(request.getCountry(), request.getGstin(), request.getPan());
        validateEmail(request.getEmail());
        validatePhone(request.getPhone());
        validateNonNegative(request.getCreditLimit(), "Credit limit");
        validateNonNegative(request.getOpeningBalance(), "Opening balance");
        validateUniqueCustomerIdentifiers(organizationId, request.getEmail(), request.getGstin(), null);
        String custPincode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidatePincode(
                request.getPincode(), "Customer PIN code");
        String custStateCode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidateStateCode(
                request.getStateCode(), "Customer");
        com.virtualca.service.gst.IndianAddressValidator.validateStateCodeMatchesGstinIfBothPresent(
                custStateCode, request.getGstin(), "Customer");
        String custShipPincode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidatePincode(
                request.getShippingPincode(), "Customer shipping PIN code");
        String custShipStateCode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidateStateCode(
                request.getShippingStateCode(), "Customer shipping");

        UUID receivableAccId = resolveReceivableAccount(organizationId, request.getReceivableAccountId());

        Customer customer = Customer.builder()
                .organizationId(organizationId)
                .customerCode(code)
                .name(request.getName().trim())
                .companyName(trimToNull(request.getCompanyName()))
                .contactPerson(trimToNull(request.getContactPerson()))
                .email(trimToNull(request.getEmail()))
                .phone(trimToNull(request.getPhone()))
                .address(request.getAddress())
                .billingAddress(request.getBillingAddress() != null ? trimToNull(request.getBillingAddress()) : trimToNull(request.getAddress()))
                .shippingAddress(trimToNull(request.getShippingAddress()))
                .country(request.getCountry() != null && !request.getCountry().isBlank() ? request.getCountry().trim() : "India")
                .state(trimToNull(request.getState()))
                .taxId(request.getGstin() != null ? trimToNull(request.getGstin()) : trimToNull(request.getTaxId()))
                .gstin(request.getGstin() != null && !request.getGstin().isBlank() ? request.getGstin().trim().toUpperCase() : null)
                .pan(request.getPan() != null && !request.getPan().isBlank() ? request.getPan().trim().toUpperCase() : null)
                .currency(request.getCurrency() != null && !request.getCurrency().isBlank() ? request.getCurrency().trim() : "INR")
                .creditLimit(request.getCreditLimit() != null ? request.getCreditLimit() : BigDecimal.ZERO)
                .openingBalance(request.getOpeningBalance() != null ? request.getOpeningBalance() : BigDecimal.ZERO)
                .paymentTerms(trimToNull(request.getPaymentTerms()))
                .receivableAccountId(receivableAccId)
                .isActive(true)
                .build();
        customer.setAddressLine1(trimToNull(request.getAddressLine1()));
        customer.setAddressLine2(trimToNull(request.getAddressLine2()));
        customer.setCity(trimToNull(request.getCity()));
        customer.setPincode(custPincode);
        customer.setStateCode(custStateCode);
        customer.setShippingAddressLine1(trimToNull(request.getShippingAddressLine1()));
        customer.setShippingAddressLine2(trimToNull(request.getShippingAddressLine2()));
        customer.setShippingCity(trimToNull(request.getShippingCity()));
        customer.setShippingPincode(custShipPincode);
        customer.setShippingStateCode(custShipStateCode);

        Customer saved = customerRepository.save(customer);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "CUSTOMER_CREATED",
                "Created customer: " + saved.getName() + " (" + saved.getCustomerCode() + ")");
        return mapCustomer(saved, true);
    }

    @Transactional
    public CustomerResponse updateCustomer(UUID organizationId, UUID customerId, CustomerRequest request,
                                           UUID actorUserId, String actorEmail) {
        Customer customer = customerRepository.findByIdAndOrganizationId(customerId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));

        if (request.getCustomerCode() != null && !request.getCustomerCode().isBlank()) {
            String newCode = request.getCustomerCode().trim().toUpperCase();
            if (!newCode.equalsIgnoreCase(customer.getCustomerCode())) {
                if (customerRepository.existsByOrganizationIdAndCustomerCodeAndIdNot(organizationId, newCode, customerId)) {
                    throw new IllegalArgumentException("Customer code '" + newCode + "' is already in use.");
                }
                customer.setCustomerCode(newCode);
            }
        }

        validateTaxIdentifiers(request.getCountry(), request.getGstin(), request.getPan());
        validateEmail(request.getEmail());
        validatePhone(request.getPhone());
        validateNonNegative(request.getCreditLimit(), "Credit limit");
        validateNonNegative(request.getOpeningBalance(), "Opening balance");
        validateUniqueCustomerIdentifiers(organizationId, request.getEmail(), request.getGstin(), customerId);
        String custPincode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidatePincode(
                request.getPincode(), "Customer PIN code");
        String custStateCode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidateStateCode(
                request.getStateCode(), "Customer");
        com.virtualca.service.gst.IndianAddressValidator.validateStateCodeMatchesGstinIfBothPresent(
                custStateCode, request.getGstin(), "Customer");
        String custShipPincode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidatePincode(
                request.getShippingPincode(), "Customer shipping PIN code");
        String custShipStateCode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidateStateCode(
                request.getShippingStateCode(), "Customer shipping");

        if (request.getReceivableAccountId() != null) {
            UUID validAccId = resolveReceivableAccount(organizationId, request.getReceivableAccountId());
            customer.setReceivableAccountId(validAccId);
        }

        customer.setName(request.getName().trim());
        customer.setCompanyName(trimToNull(request.getCompanyName()));
        customer.setContactPerson(trimToNull(request.getContactPerson()));
        customer.setEmail(trimToNull(request.getEmail()));
        customer.setPhone(trimToNull(request.getPhone()));
        customer.setAddress(request.getAddress());
        customer.setBillingAddress(request.getBillingAddress() != null ? trimToNull(request.getBillingAddress()) : trimToNull(request.getAddress()));
        customer.setShippingAddress(trimToNull(request.getShippingAddress()));
        if (request.getCountry() != null && !request.getCountry().isBlank()) {
            customer.setCountry(request.getCountry().trim());
        }
        customer.setState(trimToNull(request.getState()));
        customer.setAddressLine1(trimToNull(request.getAddressLine1()));
        customer.setAddressLine2(trimToNull(request.getAddressLine2()));
        customer.setCity(trimToNull(request.getCity()));
        customer.setPincode(custPincode);
        customer.setStateCode(custStateCode);
        customer.setShippingAddressLine1(trimToNull(request.getShippingAddressLine1()));
        customer.setShippingAddressLine2(trimToNull(request.getShippingAddressLine2()));
        customer.setShippingCity(trimToNull(request.getShippingCity()));
        customer.setShippingPincode(custShipPincode);
        customer.setShippingStateCode(custShipStateCode);
        customer.setTaxId(request.getGstin() != null ? trimToNull(request.getGstin()) : trimToNull(request.getTaxId()));
        customer.setGstin(request.getGstin() != null && !request.getGstin().isBlank() ? request.getGstin().trim().toUpperCase() : null);
        customer.setPan(request.getPan() != null && !request.getPan().isBlank() ? request.getPan().trim().toUpperCase() : null);
        if (request.getCurrency() != null && !request.getCurrency().isBlank()) {
            customer.setCurrency(request.getCurrency().trim());
        }
        if (request.getCreditLimit() != null) {
            customer.setCreditLimit(request.getCreditLimit());
        }
        if (request.getOpeningBalance() != null) {
            customer.setOpeningBalance(request.getOpeningBalance());
        }
        customer.setPaymentTerms(trimToNull(request.getPaymentTerms()));

        Customer saved = customerRepository.save(customer);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "CUSTOMER_UPDATED",
                "Updated customer: " + saved.getName() + " (" + saved.getCustomerCode() + ")");
        return mapCustomer(saved, true);
    }

    @Transactional
    public void deleteCustomer(UUID organizationId, UUID customerId, UUID actorUserId, String actorEmail) {
        Customer customer = customerRepository.findByIdAndOrganizationId(customerId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));
        customer.setActive(false);
        customerRepository.save(customer);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "CUSTOMER_DEACTIVATED",
                "Deactivated customer: " + customer.getName() + " (" + customer.getCustomerCode() + ")");
    }

    @Transactional
    public CustomerResponse toggleCustomerActive(UUID organizationId, UUID customerId, boolean active,
                                                UUID actorUserId, String actorEmail) {
        Customer customer = customerRepository.findByIdAndOrganizationId(customerId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));
        customer.setActive(active);
        Customer saved = customerRepository.save(customer);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail,
                active ? "CUSTOMER_ACTIVATED" : "CUSTOMER_DEACTIVATED",
                (active ? "Activated" : "Deactivated") + " customer: " + customer.getName());
        return mapCustomer(saved, true);
    }

    @Transactional(readOnly = true)
    public PartyLedgerResponse getCustomerLedger(UUID organizationId, UUID customerId,
                                                LocalDate startDate, LocalDate endDate) {
        Customer customer = customerRepository.findByIdAndOrganizationId(customerId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + customerId));

        boolean isDedicated = isDedicatedCustomerAccount(organizationId, customer.getReceivableAccountId());
        return buildPartyLedger(
                organizationId,
                customer.getId(),
                customer.getCustomerCode(),
                customer.getName(),
                "CUSTOMER",
                customer.getCreditLimit(),
                customer.getOpeningBalance(),
                customer.getReceivableAccountId(),
                isDedicated,
                true,
                startDate,
                endDate,
                null
        );
    }

    // =========================================================================
    // PART 2: SUPPLIERS
    // =========================================================================

    @Transactional(readOnly = true)
    public List<SupplierResponse> getSuppliers(UUID organizationId) {
        List<Supplier> suppliers = supplierRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        PartyBatchContext ctx = buildSupplierBatchContext(organizationId, suppliers);
        return suppliers.stream()
                .map(s -> mapSupplier(s, true, ctx))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<SupplierResponse> getSuppliersPaginated(
            UUID organizationId, String search, Boolean isActive, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), Sort.by("name").ascending());
        String s = (search != null && !search.isBlank()) ? search.trim() : null;
        Page<Supplier> pageResult = supplierRepository.searchSuppliers(organizationId, s, isActive, pageable);

        PartyBatchContext ctx = buildSupplierBatchContext(organizationId, pageResult.getContent());
        List<SupplierResponse> dtoList = pageResult.getContent().stream()
                .map(sup -> mapSupplier(sup, true, ctx))
                .collect(Collectors.toList());

        return new PaginatedResponse<>(
                dtoList,
                pageResult.getNumber(),
                pageResult.getSize(),
                pageResult.getTotalElements(),
                pageResult.getTotalPages(),
                pageResult.isLast()
        );
    }

    @Transactional(readOnly = true)
    public SupplierResponse getSupplierById(UUID organizationId, UUID supplierId) {
        Supplier supplier = supplierRepository.findByIdAndOrganizationId(supplierId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + supplierId));
        return mapSupplier(supplier, true);
    }

    @Transactional
    public SupplierResponse createSupplier(UUID organizationId, SupplierRequest request,
                                           UUID actorUserId, String actorEmail) {
        String code = resolveSupplierCode(organizationId, request.getSupplierCode(), null);
        validateTaxIdentifiers(request.getCountry(), request.getGstin(), request.getPan());
        validateEmail(request.getEmail());
        validatePhone(request.getPhone());
        validateNonNegative(request.getOpeningBalance(), "Opening balance");
        String normalizedUdyam = validateAndNormalizeUdyam(request.isMsme(), request.getMsmeUdyamNumber());
        validateUniqueSupplierIdentifiers(organizationId, request.getEmail(), request.getGstin(), null);
        String suppPincode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidatePincode(
                request.getPincode(), "Supplier PIN code");
        String suppStateCode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidateStateCode(
                request.getStateCode(), "Supplier");
        com.virtualca.service.gst.IndianAddressValidator.validateStateCodeMatchesGstinIfBothPresent(
                suppStateCode, request.getGstin(), "Supplier");

        UUID payableAccId = resolvePayableAccount(organizationId, request.getPayableAccountId());

        Supplier supplier = Supplier.builder()
                .organizationId(organizationId)
                .supplierCode(code)
                .name(request.getName().trim())
                .companyName(trimToNull(request.getCompanyName()))
                .contactPerson(trimToNull(request.getContactPerson()))
                .email(trimToNull(request.getEmail()))
                .phone(trimToNull(request.getPhone()))
                .address(request.getAddress())
                .country(request.getCountry() != null && !request.getCountry().isBlank() ? request.getCountry().trim() : "India")
                .state(trimToNull(request.getState()))
                .taxId(request.getGstin() != null ? trimToNull(request.getGstin()) : trimToNull(request.getTaxId()))
                .gstin(request.getGstin() != null && !request.getGstin().isBlank() ? request.getGstin().trim().toUpperCase() : null)
                .pan(request.getPan() != null && !request.getPan().isBlank() ? request.getPan().trim().toUpperCase() : null)
                .currency(request.getCurrency() != null && !request.getCurrency().isBlank() ? request.getCurrency().trim() : "INR")
                .openingBalance(request.getOpeningBalance() != null ? request.getOpeningBalance() : BigDecimal.ZERO)
                .paymentTerms(trimToNull(request.getPaymentTerms()))
                .payableAccountId(payableAccId)
                .isActive(true)
                .build();
        supplier.setMsme(request.isMsme());
        supplier.setMsmeUdyamNumber(normalizedUdyam);
        supplier.setAddressLine1(trimToNull(request.getAddressLine1()));
        supplier.setAddressLine2(trimToNull(request.getAddressLine2()));
        supplier.setCity(trimToNull(request.getCity()));
        supplier.setPincode(suppPincode);
        supplier.setStateCode(suppStateCode);

        Supplier saved = supplierRepository.save(supplier);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "SUPPLIER_CREATED",
                "Created supplier: " + saved.getName() + " (" + saved.getSupplierCode() + ")");
        return mapSupplier(saved, true);
    }

    @Transactional
    public SupplierResponse updateSupplier(UUID organizationId, UUID supplierId, SupplierRequest request,
                                           UUID actorUserId, String actorEmail) {
        Supplier supplier = supplierRepository.findByIdAndOrganizationId(supplierId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + supplierId));

        if (request.getSupplierCode() != null && !request.getSupplierCode().isBlank()) {
            String newCode = request.getSupplierCode().trim().toUpperCase();
            if (!newCode.equalsIgnoreCase(supplier.getSupplierCode())) {
                if (supplierRepository.existsByOrganizationIdAndSupplierCodeAndIdNot(organizationId, newCode, supplierId)) {
                    throw new IllegalArgumentException("Supplier code '" + newCode + "' is already in use.");
                }
                supplier.setSupplierCode(newCode);
            }
        }

        validateTaxIdentifiers(request.getCountry(), request.getGstin(), request.getPan());
        validateEmail(request.getEmail());
        validatePhone(request.getPhone());
        validateNonNegative(request.getOpeningBalance(), "Opening balance");
        String normalizedUdyam = validateAndNormalizeUdyam(request.isMsme(), request.getMsmeUdyamNumber());
        validateUniqueSupplierIdentifiers(organizationId, request.getEmail(), request.getGstin(), supplierId);
        String suppPincode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidatePincode(
                request.getPincode(), "Supplier PIN code");
        String suppStateCode = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidateStateCode(
                request.getStateCode(), "Supplier");
        com.virtualca.service.gst.IndianAddressValidator.validateStateCodeMatchesGstinIfBothPresent(
                suppStateCode, request.getGstin(), "Supplier");

        if (request.getPayableAccountId() != null) {
            UUID validAccId = resolvePayableAccount(organizationId, request.getPayableAccountId());
            supplier.setPayableAccountId(validAccId);
        }

        supplier.setName(request.getName().trim());
        supplier.setCompanyName(trimToNull(request.getCompanyName()));
        supplier.setContactPerson(trimToNull(request.getContactPerson()));
        supplier.setEmail(trimToNull(request.getEmail()));
        supplier.setPhone(trimToNull(request.getPhone()));
        supplier.setAddress(request.getAddress());
        if (request.getCountry() != null && !request.getCountry().isBlank()) {
            supplier.setCountry(request.getCountry().trim());
        }
        supplier.setState(trimToNull(request.getState()));
        supplier.setAddressLine1(trimToNull(request.getAddressLine1()));
        supplier.setAddressLine2(trimToNull(request.getAddressLine2()));
        supplier.setCity(trimToNull(request.getCity()));
        supplier.setPincode(suppPincode);
        supplier.setStateCode(suppStateCode);
        supplier.setTaxId(request.getGstin() != null ? trimToNull(request.getGstin()) : trimToNull(request.getTaxId()));
        supplier.setGstin(request.getGstin() != null && !request.getGstin().isBlank() ? request.getGstin().trim().toUpperCase() : null);
        supplier.setPan(request.getPan() != null && !request.getPan().isBlank() ? request.getPan().trim().toUpperCase() : null);
        if (request.getCurrency() != null && !request.getCurrency().isBlank()) {
            supplier.setCurrency(request.getCurrency().trim());
        }
        if (request.getOpeningBalance() != null) {
            supplier.setOpeningBalance(request.getOpeningBalance());
        }
        supplier.setPaymentTerms(trimToNull(request.getPaymentTerms()));
        supplier.setMsme(request.isMsme());
        supplier.setMsmeUdyamNumber(normalizedUdyam);
        supplier.setAddressLine1(trimToNull(request.getAddressLine1()));
        supplier.setAddressLine2(trimToNull(request.getAddressLine2()));
        supplier.setCity(trimToNull(request.getCity()));
        supplier.setPincode(suppPincode);
        supplier.setStateCode(suppStateCode);

        Supplier saved = supplierRepository.save(supplier);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "SUPPLIER_UPDATED",
                "Updated supplier: " + saved.getName() + " (" + saved.getSupplierCode() + ")");
        return mapSupplier(saved, true);
    }

    @Transactional
    public void deleteSupplier(UUID organizationId, UUID supplierId, UUID actorUserId, String actorEmail) {
        Supplier supplier = supplierRepository.findByIdAndOrganizationId(supplierId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + supplierId));
        supplier.setActive(false);
        supplierRepository.save(supplier);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "SUPPLIER_DEACTIVATED",
                "Deactivated supplier: " + supplier.getName() + " (" + supplier.getSupplierCode() + ")");
    }

    @Transactional
    public SupplierResponse toggleSupplierActive(UUID organizationId, UUID supplierId, boolean active,
                                                UUID actorUserId, String actorEmail) {
        Supplier supplier = supplierRepository.findByIdAndOrganizationId(supplierId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + supplierId));
        supplier.setActive(active);
        Supplier saved = supplierRepository.save(supplier);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail,
                active ? "SUPPLIER_ACTIVATED" : "SUPPLIER_DEACTIVATED",
                (active ? "Activated" : "Deactivated") + " supplier: " + supplier.getName());
        return mapSupplier(saved, true);
    }

    @Transactional(readOnly = true)
    public PartyLedgerResponse getSupplierLedger(UUID organizationId, UUID supplierId,
                                                LocalDate startDate, LocalDate endDate) {
        Supplier supplier = supplierRepository.findByIdAndOrganizationId(supplierId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found with id: " + supplierId));

        boolean isDedicated = isDedicatedSupplierAccount(organizationId, supplier.getPayableAccountId());
        return buildPartyLedger(
                organizationId,
                supplier.getId(),
                supplier.getSupplierCode(),
                supplier.getName(),
                "SUPPLIER",
                BigDecimal.ZERO,
                supplier.getOpeningBalance(),
                supplier.getPayableAccountId(),
                isDedicated,
                false,
                startDate,
                endDate,
                null
        );
    }

    // =========================================================================
    // PART 3: BALANCE CALCULATION & HELPERS
    // =========================================================================

    private PartyLedgerResponse buildPartyLedger(UUID organizationId, UUID partyId, String partyCode,
                                                 String partyName, String partyType, BigDecimal creditLimit,
                                                 BigDecimal partyOpeningBalance, UUID linkedAccId,
                                                 boolean isDedicatedAccount, boolean isDebitNormal,
                                                 LocalDate startDate, LocalDate endDate,
                                                 PartyBatchContext ctx) {
        PartyLedgerResponse response = new PartyLedgerResponse();
        response.setPartyId(partyId);
        response.setPartyCode(partyCode);
        response.setPartyName(partyName);
        response.setPartyType(partyType);
        response.setCreditLimit(creditLimit != null ? creditLimit : BigDecimal.ZERO);

        BigDecimal baseOpening = (partyOpeningBalance != null && partyOpeningBalance.compareTo(BigDecimal.ZERO) != 0)
                ? partyOpeningBalance
                : BigDecimal.ZERO;

        if (linkedAccId == null) {
            response.setOpeningBalance(baseOpening.setScale(2, RoundingMode.HALF_UP));
            response.setClosingBalance(baseOpening.setScale(2, RoundingMode.HALF_UP));
            response.setOutstandingBalance(baseOpening.setScale(2, RoundingMode.HALF_UP));
            return response;
        }

        ChartOfAccount account = (ctx != null && ctx.accountsById.containsKey(linkedAccId))
                ? ctx.accountsById.get(linkedAccId)
                : accountRepository.findById(linkedAccId)
                        .filter(a -> a.getOrganizationId().equals(organizationId))
                        .orElse(null);

        if (account == null) {
            response.setOpeningBalance(baseOpening.setScale(2, RoundingMode.HALF_UP));
            response.setClosingBalance(baseOpening.setScale(2, RoundingMode.HALF_UP));
            response.setOutstandingBalance(baseOpening.setScale(2, RoundingMode.HALF_UP));
            return response;
        }

        response.setLinkedAccountId(account.getId());
        response.setLinkedAccountCode(account.getAccountCode());
        response.setLinkedAccountName(account.getAccountName());

        // Never double count: use explicit party opening balance if set; otherwise inherit dedicated account opening balance
        BigDecimal openingBalance = (partyOpeningBalance != null && partyOpeningBalance.compareTo(BigDecimal.ZERO) != 0)
                ? partyOpeningBalance
                : (isDedicatedAccount && account.getOpeningBalance() != null ? account.getOpeningBalance() : BigDecimal.ZERO);

        List<JournalEntryLine> allLines = (ctx != null && startDate == null && endDate == null && ctx.postedLinesByAccountId.containsKey(linkedAccId))
                ? ctx.postedLinesByAccountId.get(linkedAccId)
                : lineRepository.findPostedLinesForAccountAndDateRange(organizationId, linkedAccId, null, endDate);

        Map<UUID, AccountingVoucher> voucherByJeId;
        if (ctx != null && startDate == null && endDate == null && ctx.postedLinesByAccountId.containsKey(linkedAccId)) {
            voucherByJeId = ctx.vouchersByJeId;
        } else {
            voucherByJeId = new HashMap<>();
            if (voucherRepository != null && allLines != null && !allLines.isEmpty()) {
                Set<UUID> jeIds = allLines.stream()
                        .map(l -> l.getJournalEntry() != null ? l.getJournalEntry().getId() : null)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
                if (!jeIds.isEmpty()) {
                    voucherRepository.findByOrganizationIdAndJournalEntryIdIn(organizationId, jeIds)
                            .forEach(v -> {
                                if (v.getJournalEntryId() != null) {
                                    voucherByJeId.put(v.getJournalEntryId(), v);
                                }
                            });
                }
            }
        }

        BigDecimal runningBalance = openingBalance;
        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        List<PartyTransactionItem> items = new ArrayList<>();

        for (JournalEntryLine line : allLines) {
            JournalEntry je = line.getJournalEntry();
            if (je == null) continue;

            AccountingVoucher v = voucherByJeId.get(je.getId());
            if (!belongsToParty(v, partyId, isDebitNormal, isDedicatedAccount)) {
                continue;
            }

            LocalDate entryDate = je.getEntryDate();
            BigDecimal debit = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
            BigDecimal credit = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;
            BigDecimal delta = isDebitNormal ? debit.subtract(credit) : credit.subtract(debit);

            if (startDate != null && entryDate.isBefore(startDate)) {
                openingBalance = openingBalance.add(delta);
                runningBalance = openingBalance;
            } else {
                runningBalance = runningBalance.add(delta);
                totalDebit = totalDebit.add(debit);
                totalCredit = totalCredit.add(credit);

                items.add(new PartyTransactionItem(
                        line.getId(),
                        entryDate,
                        je.getEntryNumber(),
                        je.getId(),
                        v != null ? v.getId() : null,
                        v != null ? v.getVoucherNumber() : null,
                        v != null && v.getVoucherType() != null ? v.getVoucherType().name() : null,
                        je.getReferenceNumber(),
                        line.getDescription() != null ? line.getDescription() : je.getDescription(),
                        debit.setScale(2, RoundingMode.HALF_UP),
                        credit.setScale(2, RoundingMode.HALF_UP),
                        runningBalance.setScale(2, RoundingMode.HALF_UP)
                ));
            }
        }

        response.setOpeningBalance(openingBalance.setScale(2, RoundingMode.HALF_UP));
        response.setClosingBalance(runningBalance.setScale(2, RoundingMode.HALF_UP));
        response.setOutstandingBalance(runningBalance.setScale(2, RoundingMode.HALF_UP));
        response.setTotalDebit(totalDebit.setScale(2, RoundingMode.HALF_UP));
        response.setTotalCredit(totalCredit.setScale(2, RoundingMode.HALF_UP));
        response.setTransactions(items);
        return response;
    }

    private boolean belongsToParty(AccountingVoucher voucher, UUID partyId, boolean isCustomer, boolean isDedicatedAccount) {
        if (voucher != null) {
            UUID taggedPartyId = isCustomer ? voucher.getCustomerId() : voucher.getSupplierId();
            if (taggedPartyId != null) {
                return taggedPartyId.equals(partyId);
            }
        }
        return isDedicatedAccount;
    }

    private boolean isDedicatedCustomerAccount(UUID organizationId, UUID receivableAccountId) {
        if (receivableAccountId == null) return false;
        List<Customer> mapped = customerRepository.findByOrganizationIdAndReceivableAccountId(organizationId, receivableAccountId);
        return mapped == null || mapped.size() <= 1;
    }

    private boolean isDedicatedSupplierAccount(UUID organizationId, UUID payableAccountId) {
        if (payableAccountId == null) return false;
        List<Supplier> mapped = supplierRepository.findByOrganizationIdAndPayableAccountId(organizationId, payableAccountId);
        return mapped == null || mapped.size() <= 1;
    }

    public BigDecimal calculateCustomerOutstandingBalance(UUID organizationId, UUID receivableAccountId) {
        if (receivableAccountId == null) return BigDecimal.ZERO;
        ChartOfAccount acc = accountRepository.findById(receivableAccountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElse(null);
        if (acc == null) return BigDecimal.ZERO;

        BigDecimal balance = acc.getOpeningBalance() != null ? acc.getOpeningBalance() : BigDecimal.ZERO;
        List<JournalEntryLine> lines = lineRepository.findAllPostedLinesForAccount(organizationId, receivableAccountId);
        for (JournalEntryLine l : lines) {
            BigDecimal debit = l.getDebitAmount() != null ? l.getDebitAmount() : BigDecimal.ZERO;
            BigDecimal credit = l.getCreditAmount() != null ? l.getCreditAmount() : BigDecimal.ZERO;
            balance = balance.add(debit.subtract(credit));
        }
        return balance.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateSupplierOutstandingBalance(UUID organizationId, UUID payableAccountId) {
        if (payableAccountId == null) return BigDecimal.ZERO;
        ChartOfAccount acc = accountRepository.findById(payableAccountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElse(null);
        if (acc == null) return BigDecimal.ZERO;

        BigDecimal balance = acc.getOpeningBalance() != null ? acc.getOpeningBalance() : BigDecimal.ZERO;
        List<JournalEntryLine> lines = lineRepository.findAllPostedLinesForAccount(organizationId, payableAccountId);
        for (JournalEntryLine l : lines) {
            BigDecimal debit = l.getDebitAmount() != null ? l.getDebitAmount() : BigDecimal.ZERO;
            BigDecimal credit = l.getCreditAmount() != null ? l.getCreditAmount() : BigDecimal.ZERO;
            balance = balance.add(credit.subtract(debit));
        }
        return balance.setScale(2, RoundingMode.HALF_UP);
    }

    private String resolveCustomerCode(UUID organizationId, String requestedCode, UUID currentId) {
        if (requestedCode != null && !requestedCode.isBlank()) {
            String code = requestedCode.trim().toUpperCase();
            if (currentId == null) {
                if (customerRepository.existsByOrganizationIdAndCustomerCode(organizationId, code)) {
                    throw new IllegalArgumentException("Customer code '" + code + "' is already in use.");
                }
            } else {
                if (customerRepository.existsByOrganizationIdAndCustomerCodeAndIdNot(organizationId, code, currentId)) {
                    throw new IllegalArgumentException("Customer code '" + code + "' is already in use.");
                }
            }
            return code;
        }

        // Auto-generate: CUST-0001, CUST-0002...
        long count = customerRepository.countByOrganizationId(organizationId) + 1;
        String generated = String.format("CUST-%04d", count);
        while (customerRepository.existsByOrganizationIdAndCustomerCode(organizationId, generated)) {
            count++;
            generated = String.format("CUST-%04d", count);
        }
        return generated;
    }

    private String resolveSupplierCode(UUID organizationId, String requestedCode, UUID currentId) {
        if (requestedCode != null && !requestedCode.isBlank()) {
            String code = requestedCode.trim().toUpperCase();
            if (currentId == null) {
                if (supplierRepository.existsByOrganizationIdAndSupplierCode(organizationId, code)) {
                    throw new IllegalArgumentException("Supplier code '" + code + "' is already in use.");
                }
            } else {
                if (supplierRepository.existsByOrganizationIdAndSupplierCodeAndIdNot(organizationId, code, currentId)) {
                    throw new IllegalArgumentException("Supplier code '" + code + "' is already in use.");
                }
            }
            return code;
        }

        long count = supplierRepository.countByOrganizationId(organizationId) + 1;
        String generated = String.format("SUPP-%04d", count);
        while (supplierRepository.existsByOrganizationIdAndSupplierCode(organizationId, generated)) {
            count++;
            generated = String.format("SUPP-%04d", count);
        }
        return generated;
    }

    private UUID resolveReceivableAccount(UUID organizationId, UUID accountId) {
        if (accountId != null) {
            ChartOfAccount acc = accountRepository.findById(accountId)
                    .filter(a -> a.getOrganizationId().equals(organizationId))
                    .orElseThrow(() -> new ResourceNotFoundException("Receivable account not found with id: " + accountId));
            if (acc.getAccountType() != AccountType.ASSET) {
                throw new IllegalArgumentException("Customer receivable account must be an ASSET account.");
            }
            return acc.getId();
        }

        // Auto-assign default Accounts Receivable account (code 1050 or subtype ACCOUNTS_RECEIVABLE)
        return accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId).stream()
                .filter(a -> a.getAccountType() == AccountType.ASSET &&
                        ("1050".equals(a.getAccountCode()) || "ACCOUNTS_RECEIVABLE".equalsIgnoreCase(a.getAccountSubtype()) ||
                         a.getAccountName().toLowerCase().contains("receivable")))
                .map(ChartOfAccount::getId)
                .findFirst()
                .orElse(null);
    }

    private UUID resolvePayableAccount(UUID organizationId, UUID accountId) {
        if (accountId != null) {
            ChartOfAccount acc = accountRepository.findById(accountId)
                    .filter(a -> a.getOrganizationId().equals(organizationId))
                    .orElseThrow(() -> new ResourceNotFoundException("Payable account not found with id: " + accountId));
            if (acc.getAccountType() != AccountType.LIABILITY) {
                throw new IllegalArgumentException("Supplier payable account must be a LIABILITY account.");
            }
            return acc.getId();
        }

        // Auto-assign default Accounts Payable account (code 2010 or subtype ACCOUNTS_PAYABLE)
        return accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId).stream()
                .filter(a -> a.getAccountType() == AccountType.LIABILITY &&
                        ("2010".equals(a.getAccountCode()) || "ACCOUNTS_PAYABLE".equalsIgnoreCase(a.getAccountSubtype()) ||
                         a.getAccountName().toLowerCase().contains("payable")))
                .map(ChartOfAccount::getId)
                .findFirst()
                .orElse(null);
    }

    private String trimToNull(String val) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void validateNonNegative(BigDecimal value, String fieldName) {
        if (value != null && value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(fieldName + " cannot be negative.");
        }
    }

    private void validateEmail(String email) {
        if (email != null && !email.isBlank()) {
            if (!EMAIL_PATTERN.matcher(email.trim()).matches()) {
                throw new IllegalArgumentException("Invalid email format: " + email);
            }
        }
    }

    private void validatePhone(String phone) {
        if (phone != null && !phone.isBlank()) {
            String trimmed = phone.trim();
            String digitsOnly = trimmed.replaceAll("[^0-9]", "");
            if (!PHONE_PATTERN.matcher(trimmed).matches() || digitsOnly.length() < 7 || digitsOnly.length() > 15) {
                throw new IllegalArgumentException("Invalid phone number format: " + phone);
            }
        }
    }

    private void validateUniqueCustomerIdentifiers(UUID organizationId, String email, String gstin, UUID excludeId) {
        String cleanEmail = trimToNull(email);
        if (cleanEmail != null) {
            boolean exists = excludeId == null
                    ? customerRepository.existsByOrganizationIdAndEmailIgnoreCase(organizationId, cleanEmail)
                    : customerRepository.existsByOrganizationIdAndEmailIgnoreCaseAndIdNot(organizationId, cleanEmail, excludeId);
            if (exists) {
                throw new IllegalArgumentException("A customer with email '" + cleanEmail + "' already exists in this organization.");
            }
        }
        String cleanGstin = trimToNull(gstin);
        if (cleanGstin != null) {
            boolean exists = excludeId == null
                    ? customerRepository.existsByOrganizationIdAndGstinIgnoreCase(organizationId, cleanGstin)
                    : customerRepository.existsByOrganizationIdAndGstinIgnoreCaseAndIdNot(organizationId, cleanGstin, excludeId);
            if (exists) {
                throw new IllegalArgumentException("A customer with GSTIN '" + cleanGstin.toUpperCase() + "' already exists in this organization.");
            }
        }
    }

    private void validateUniqueSupplierIdentifiers(UUID organizationId, String email, String gstin, UUID excludeId) {
        String cleanEmail = trimToNull(email);
        if (cleanEmail != null) {
            boolean exists = excludeId == null
                    ? supplierRepository.existsByOrganizationIdAndEmailIgnoreCase(organizationId, cleanEmail)
                    : supplierRepository.existsByOrganizationIdAndEmailIgnoreCaseAndIdNot(organizationId, cleanEmail, excludeId);
            if (exists) {
                throw new IllegalArgumentException("A supplier with email '" + cleanEmail + "' already exists in this organization.");
            }
        }
        String cleanGstin = trimToNull(gstin);
        if (cleanGstin != null) {
            boolean exists = excludeId == null
                    ? supplierRepository.existsByOrganizationIdAndGstinIgnoreCase(organizationId, cleanGstin)
                    : supplierRepository.existsByOrganizationIdAndGstinIgnoreCaseAndIdNot(organizationId, cleanGstin, excludeId);
            if (exists) {
                throw new IllegalArgumentException("A supplier with GSTIN '" + cleanGstin.toUpperCase() + "' already exists in this organization.");
            }
        }
    }

    private void validateTaxIdentifiers(String country, String gstin, String pan) {
        boolean isIndia = country == null || country.isBlank() || "India".equalsIgnoreCase(country.trim());
        if (isIndia) {
            if (gstin != null && !gstin.isBlank()) {
                GstinValidator.validateAndNormalize(gstin);
            }
            if (pan != null && !pan.isBlank()) {
                String p = pan.trim().toUpperCase();
                if (!PAN_PATTERN.matcher(p).matches()) {
                    throw new IllegalArgumentException("Invalid PAN format: " + pan + ". Expected 10-character alphanumeric format, e.g. ABCDE1234F");
                }
            }
        }
    }

    private CustomerResponse mapCustomer(Customer c, boolean includeBalance) {
        return mapCustomer(c, includeBalance, null);
    }

    private CustomerResponse mapCustomer(Customer c, boolean includeBalance, PartyBatchContext ctx) {
        CustomerResponse resp = new CustomerResponse(
                c.getId(), c.getOrganizationId(), c.getName(), c.getEmail(), c.getPhone(),
                c.getAddress(), c.getTaxId(), c.getReceivableAccountId(), c.isActive(), c.getCreatedAt());
        resp.setCustomerCode(c.getCustomerCode());
        resp.setCompanyName(c.getCompanyName());
        resp.setContactPerson(c.getContactPerson());
        resp.setBillingAddress(c.getBillingAddress());
        resp.setShippingAddress(c.getShippingAddress());
        resp.setCountry(c.getCountry());
        resp.setState(c.getState());
        resp.setAddressLine1(c.getAddressLine1());
        resp.setAddressLine2(c.getAddressLine2());
        resp.setCity(c.getCity());
        resp.setPincode(c.getPincode());
        resp.setStateCode(c.getStateCode());
        resp.setShippingAddressLine1(c.getShippingAddressLine1());
        resp.setShippingAddressLine2(c.getShippingAddressLine2());
        resp.setShippingCity(c.getShippingCity());
        resp.setShippingPincode(c.getShippingPincode());
        resp.setShippingStateCode(c.getShippingStateCode());
        resp.setGstin(c.getGstin());
        resp.setPan(c.getPan());
        resp.setCurrency(c.getCurrency());
        resp.setCreditLimit(c.getCreditLimit());
        resp.setOpeningBalance(c.getOpeningBalance().setScale(2, RoundingMode.HALF_UP));
        resp.setPaymentTerms(c.getPaymentTerms());
        resp.setUpdatedAt(c.getUpdatedAt());

        if (c.getReceivableAccountId() != null) {
            ChartOfAccount acc = (ctx != null) ? ctx.accountsById.get(c.getReceivableAccountId()) : null;
            if (acc != null) {
                resp.setReceivableAccountCode(acc.getAccountCode());
                resp.setReceivableAccountName(acc.getAccountName());
            } else {
                accountRepository.findById(c.getReceivableAccountId()).ifPresent(found -> {
                    resp.setReceivableAccountCode(found.getAccountCode());
                    resp.setReceivableAccountName(found.getAccountName());
                });
            }
        }
        if (includeBalance) {
            boolean isDedicated = (ctx != null && c.getReceivableAccountId() != null)
                    ? ctx.partyCountByAccountId.getOrDefault(c.getReceivableAccountId(), 0L) <= 1L
                    : isDedicatedCustomerAccount(c.getOrganizationId(), c.getReceivableAccountId());
            PartyLedgerResponse ledger = buildPartyLedger(
                    c.getOrganizationId(), c.getId(), c.getCustomerCode(), c.getName(),
                    "CUSTOMER", c.getCreditLimit(), c.getOpeningBalance(),
                    c.getReceivableAccountId(), isDedicated, true, null, null, ctx);
            resp.setOutstandingBalance(ledger.getClosingBalance());
        }
        return resp;
    }

    private SupplierResponse mapSupplier(Supplier s, boolean includeBalance) {
        return mapSupplier(s, includeBalance, null);
    }

    private SupplierResponse mapSupplier(Supplier s, boolean includeBalance, PartyBatchContext ctx) {
        SupplierResponse resp = new SupplierResponse(
                s.getId(), s.getOrganizationId(), s.getName(), s.getEmail(), s.getPhone(),
                s.getAddress(), s.getTaxId(), s.getPayableAccountId(), s.isActive(), s.getCreatedAt());
        resp.setSupplierCode(s.getSupplierCode());
        resp.setCompanyName(s.getCompanyName());
        resp.setContactPerson(s.getContactPerson());
        resp.setCountry(s.getCountry());
        resp.setState(s.getState());
        resp.setAddressLine1(s.getAddressLine1());
        resp.setAddressLine2(s.getAddressLine2());
        resp.setCity(s.getCity());
        resp.setPincode(s.getPincode());
        resp.setStateCode(s.getStateCode());
        resp.setGstin(s.getGstin());
        resp.setPan(s.getPan());
        resp.setCurrency(s.getCurrency());
        resp.setOpeningBalance(s.getOpeningBalance().setScale(2, RoundingMode.HALF_UP));
        resp.setPaymentTerms(s.getPaymentTerms());
        resp.setMsme(s.isMsme());
        resp.setMsmeUdyamNumber(s.getMsmeUdyamNumber());
        resp.setUpdatedAt(s.getUpdatedAt());

        if (s.getPayableAccountId() != null) {
            ChartOfAccount acc = (ctx != null) ? ctx.accountsById.get(s.getPayableAccountId()) : null;
            if (acc != null) {
                resp.setPayableAccountCode(acc.getAccountCode());
                resp.setPayableAccountName(acc.getAccountName());
            } else {
                accountRepository.findById(s.getPayableAccountId()).ifPresent(found -> {
                    resp.setPayableAccountCode(found.getAccountCode());
                    resp.setPayableAccountName(found.getAccountName());
                });
            }
        }
        if (includeBalance) {
            boolean isDedicated = (ctx != null && s.getPayableAccountId() != null)
                    ? ctx.partyCountByAccountId.getOrDefault(s.getPayableAccountId(), 0L) <= 1L
                    : isDedicatedSupplierAccount(s.getOrganizationId(), s.getPayableAccountId());
            PartyLedgerResponse ledger = buildPartyLedger(
                    s.getOrganizationId(), s.getId(), s.getSupplierCode(), s.getName(),
                    "SUPPLIER", BigDecimal.ZERO, s.getOpeningBalance(),
                    s.getPayableAccountId(), isDedicated, false, null, null, ctx);
            resp.setOutstandingBalance(ledger.getClosingBalance());
        }
        return resp;
    }

    private static String validateAndNormalizeUdyam(boolean isMsme, String rawUdyam) {
        if (!isMsme) {
            return null;
        }
        if (rawUdyam == null || rawUdyam.isBlank()) {
            return null;
        }
        String normalized = rawUdyam.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("^UDYAM-[A-Z]{2}-\\d{2}-\\d{7}$")) {
            throw new IllegalArgumentException(
                    "Invalid Udyam registration number format. Expected UDYAM-XX-00-0000000");
        }
        return normalized;
    }
}
