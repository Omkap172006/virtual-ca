package com.virtualca.service.accounting;

import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountingVoucher;
import com.virtualca.model.accounting.ArApPartyType;
import com.virtualca.model.accounting.VoucherType;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Validates whether a posted voucher is eligible to act as an AR/AP allocation source.
 * Generic Cash/Bank receipts and payments without a party ID remain valid in accounting,
 * but cannot be used to settle customer receivables or supplier payables.
 */
@Component
public class ArApAllocationSourceValidator {

    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;

    public ArApAllocationSourceValidator(CustomerRepository customerRepository,
                                         SupplierRepository supplierRepository) {
        this.customerRepository = customerRepository;
        this.supplierRepository = supplierRepository;
    }

    public BigDecimal validateVoucherAsAllocationSource(UUID organizationId,
                                                        AccountingVoucher voucher,
                                                        ArApPartyType expectedPartyType,
                                                        UUID expectedPartyId,
                                                        BigDecimal requestedAmount) {
        if (organizationId == null || voucher == null || expectedPartyType == null || expectedPartyId == null) {
            throw new IllegalArgumentException("Organization, voucher, party type, and party ID are required");
        }
        if (!organizationId.equals(voucher.getOrganizationId())) {
            throw new ResourceNotFoundException("Voucher not found in organization");
        }
        if (!"POSTED".equals(voucher.getStatus()) || voucher.getReversalOfVoucherId() != null) {
            throw new IllegalStateException("Only posted, non-reversal vouchers can be allocated");
        }
        if (requestedAmount == null || requestedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Allocated amount must be positive");
        }

        if (expectedPartyType == ArApPartyType.CUSTOMER) {
            if (voucher.getVoucherType() != VoucherType.RECEIPT) {
                throw new IllegalArgumentException("Customer receivables can only be settled by RECEIPT vouchers");
            }
            if (voucher.getSupplierId() != null || voucher.getCustomerId() == null) {
                throw new IllegalArgumentException("Receipt voucher must specify a customer ID to settle receivables");
            }
            if (!expectedPartyId.equals(voucher.getCustomerId())) {
                throw new IllegalArgumentException("Receipt voucher customer does not match target document customer");
            }
            customerRepository.findByIdAndOrganizationId(expectedPartyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found in organization"));
        } else {
            if (voucher.getVoucherType() != VoucherType.PAYMENT) {
                throw new IllegalArgumentException("Supplier payables can only be settled by PAYMENT vouchers");
            }
            if (voucher.getCustomerId() != null || voucher.getSupplierId() == null) {
                throw new IllegalArgumentException("Payment voucher must specify a supplier ID to settle payables");
            }
            if (!expectedPartyId.equals(voucher.getSupplierId())) {
                throw new IllegalArgumentException("Payment voucher supplier does not match target document supplier");
            }
            supplierRepository.findByIdAndOrganizationId(expectedPartyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization"));
        }

        BigDecimal total = voucher.getAmount() != null ? voucher.getAmount() : BigDecimal.ZERO;
        BigDecimal allocated = voucher.getAllocatedAmount() != null ? voucher.getAllocatedAmount() : BigDecimal.ZERO;
        BigDecimal available = total.subtract(allocated);
        if (available.compareTo(requestedAmount) < 0) {
            throw new IllegalStateException("Requested allocation exceeds available unallocated voucher amount");
        }
        return available;
    }
}
