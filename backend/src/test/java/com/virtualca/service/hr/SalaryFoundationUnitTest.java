package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SalaryFoundationUnitTest {

    private final UUID orgId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();

    private SalaryComponentRepository compRepo;
    private SalaryStructureRepository structRepo;
    private SalaryStructureLineRepository structLineRepo;
    private ChartOfAccountRepository coaRepo;
    private OrganizationRepository orgRepo;
    private AuditLogService audit;
    private SalaryComponentService compService;
    private SalaryStructureService structService;

    @BeforeEach
    void setUp() {
        compRepo = mock(SalaryComponentRepository.class);
        structRepo = mock(SalaryStructureRepository.class);
        structLineRepo = mock(SalaryStructureLineRepository.class);
        coaRepo = mock(ChartOfAccountRepository.class);
        orgRepo = mock(OrganizationRepository.class);
        audit = mock(AuditLogService.class);

        Organization org = new Organization();
        org.setId(orgId);
        org.setActive(true);
        when(orgRepo.findById(orgId)).thenReturn(Optional.of(org));

        compService = new SalaryComponentService(compRepo, coaRepo, orgRepo, audit);
        structService = new SalaryStructureService(structRepo, structLineRepo, compRepo, orgRepo, audit);
    }

    @Test
    void componentValidation_rejectsDuplicateCodeInvalidAmountsAndWrongGlType() {
        when(compRepo.existsByOrganizationIdAndCodeIgnoreCase(orgId, "BASIC")).thenReturn(true);
        SalaryComponentRequest dup = new SalaryComponentRequest();
        dup.setCode("basic");
        dup.setName("Basic");
        dup.setCategory(SalaryComponentCategory.EARNING);
        dup.setCalculationMethod(SalaryCalculationMethod.FIXED);
        assertThrows(IllegalArgumentException.class,
                () -> compService.createComponent(orgId, dup, actorId, "owner@test.in"));

        // Invalid negative default amount
        SalaryComponentRequest neg = new SalaryComponentRequest();
        neg.setCode("HRA");
        neg.setName("HRA");
        neg.setCategory(SalaryComponentCategory.EARNING);
        neg.setCalculationMethod(SalaryCalculationMethod.FIXED);
        neg.setDefaultAmount(new BigDecimal("-100"));
        assertThrows(IllegalArgumentException.class,
                () -> compService.createComponent(orgId, neg, actorId, "owner@test.in"));

        // Invalid percentage > 100
        SalaryComponentRequest pct = new SalaryComponentRequest();
        pct.setCode("HRA");
        pct.setName("HRA");
        pct.setCategory(SalaryComponentCategory.EARNING);
        pct.setCalculationMethod(SalaryCalculationMethod.PERCENT_OF_BASIC);
        pct.setDefaultPercentage(new BigDecimal("120"));
        assertThrows(IllegalArgumentException.class,
                () -> compService.createComponent(orgId, pct, actorId, "owner@test.in"));

        // Wrong GL account type (LIABILITY mapped to EARNING)
        UUID liabId = UUID.randomUUID();
        ChartOfAccount liabCoa = new ChartOfAccount();
        liabCoa.setId(liabId);
        liabCoa.setOrganizationId(orgId);
        liabCoa.setAccountCode("2100");
        liabCoa.setAccountType(AccountType.LIABILITY);
        liabCoa.setActive(true);
        when(coaRepo.findById(liabId)).thenReturn(Optional.of(liabCoa));

        SalaryComponentRequest wrongGl = new SalaryComponentRequest();
        wrongGl.setCode("BONUS");
        wrongGl.setName("Bonus");
        wrongGl.setCategory(SalaryComponentCategory.EARNING);
        wrongGl.setCalculationMethod(SalaryCalculationMethod.FIXED);
        wrongGl.setGlAccountId(liabId);
        assertThrows(IllegalArgumentException.class,
                () -> compService.createComponent(orgId, wrongGl, actorId, "owner@test.in"));
    }

    @Test
    void structureValidation_rejectsDuplicatesInactiveComponentsAndMethodMismatch() {
        UUID compId = UUID.randomUUID();
        SalaryComponent comp = new SalaryComponent();
        comp.setId(compId);
        comp.setOrganizationId(orgId);
        comp.setCode("BASIC");
        comp.setName("Basic");
        comp.setCategory(SalaryComponentCategory.EARNING);
        comp.setCalculationMethod(SalaryCalculationMethod.FIXED);
        comp.setActive(false);

        when(compRepo.findByIdAndOrganizationId(compId, orgId)).thenReturn(Optional.of(comp));
        when(structRepo.save(any())).thenAnswer(inv -> {
            SalaryStructure s = inv.getArgument(0);
            if (s.getId() == null) s.setId(UUID.randomUUID());
            return s;
        });

        SalaryStructureLineRequest l1 = new SalaryStructureLineRequest();
        l1.setSalaryComponentId(compId);
        l1.setCalculationMethod(SalaryCalculationMethod.FIXED);
        l1.setAmount(new BigDecimal("30000"));

        SalaryStructureRequest req = new SalaryStructureRequest();
        req.setCode("STD");
        req.setName("Standard");
        req.setLines(List.of(l1));

        // Inactive component rejected
        assertThrows(IllegalStateException.class,
                () -> structService.createStructure(orgId, req, actorId, "owner@test.in"));

        // Active component, but duplicate line rejected
        comp.setActive(true);
        req.setLines(List.of(l1, l1));
        assertThrows(IllegalArgumentException.class,
                () -> structService.createStructure(orgId, req, actorId, "owner@test.in"));

        // Calculation method mismatch rejected
        SalaryStructureLineRequest mismatch = new SalaryStructureLineRequest();
        mismatch.setSalaryComponentId(compId);
        mismatch.setCalculationMethod(SalaryCalculationMethod.PERCENT_OF_BASIC);
        mismatch.setPercentage(new BigDecimal("40"));
        req.setLines(List.of(mismatch));
        assertThrows(IllegalArgumentException.class,
                () -> structService.createStructure(orgId, req, actorId, "owner@test.in"));
    }

    @Test
    void assignmentOverlapHelper_detectsOverlapsAccurately() {
        LocalDate apr1 = LocalDate.of(2026, 4, 1);
        LocalDate jun30 = LocalDate.of(2026, 6, 30);
        LocalDate jul1 = LocalDate.of(2026, 7, 1);

        // Open-ended vs future-dated overlaps
        assertTrue(EmployeeSalaryAssignmentService.datesOverlap(apr1, null, jul1, null));
        // Closed ended Jun 30 vs Jul 1 does NOT overlap
        assertFalse(EmployeeSalaryAssignmentService.datesOverlap(apr1, jun30, jul1, null));
        // Boundary touch Jun 30 vs Jun 30 DOES overlap
        assertTrue(EmployeeSalaryAssignmentService.datesOverlap(apr1, jun30, jun30, null));
    }
}
