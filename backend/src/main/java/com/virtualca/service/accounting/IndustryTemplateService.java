package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.TemplateDetailDto;
import com.virtualca.dto.accounting.TemplateDetailDto.TemplateAccountItem;
import com.virtualca.dto.accounting.TemplateSummaryDto;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.NormalBalance;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class IndustryTemplateService {

    public record AccountDef(String code, String name, AccountType type, String subtype, NormalBalance normalBalance, String description) {}
    public record IndustryInfo(String id, String name, String description) {}

    private static final List<IndustryInfo> INDUSTRIES = List.of(
            new IndustryInfo("retail-ecommerce", "Retail and E-commerce", "Tailored for retail stores, e-commerce brands, point-of-sale registers, and inventory tracking."),
            new IndustryInfo("manufacturing", "Manufacturing", "Raw materials, WIP, finished goods, industrial machinery, and production line accounting."),
            new IndustryInfo("wholesale-distribution", "Wholesale and Distribution", "Bulk warehousing, palletized distribution, and B2B wholesale client accounts."),
            new IndustryInfo("restaurants", "Restaurants and Food Services", "Kitchen raw stock, point-of-sale aggregators, dining room assets, and food operations."),
            new IndustryInfo("hotels", "Hotels and Hospitality", "Guest room accommodation, banquet hosting, commercial amenities, and hotel guest billing."),
            new IndustryInfo("healthcare", "Healthcare and Clinics", "Patient OPD consultations, pathology lab diagnostics, medical supplies, and clinical apparatus."),
            new IndustryInfo("education", "Education and Training", "Student tuition, credentialing fees, academic faculty payroll, and digital classroom tools."),
            new IndustryInfo("it-software", "IT and Software Companies", "SaaS subscription billings, custom software engineering contracts, cloud hosting infrastructure, and developer equipment."),
            new IndustryInfo("consulting", "Consulting and Professional Services", "Professional advisory retainers, milestone fees, subcontractor experts, and client business travel."),
            new IndustryInfo("construction", "Construction and Real Estate", "Contract progress billings, work-in-progress inventory, earthmovers, steel, and site labor."),
            new IndustryInfo("transportation", "Transportation and Logistics", "Fleet haulage revenue, diesel fuel, highway toll tags, commercial transport vehicles, and fleet maintenance."),
            new IndustryInfo("agriculture", "Agriculture", "Mandi crop auctions, harvested grain stock, tractors, seed inputs, fertilizers, and seasonal farm labor."),
            new IndustryInfo("freelancers", "Freelancers and Independent Professionals", "Client design and dev milestones, workstation computers, cloud creative tools, and gig communications."),
            new IndustryInfo("trading", "Trading Businesses", "Commercial resale stock, trading turnover receipts, wholesale stock purchases, and trade brokerage."),
            new IndustryInfo("non-profit", "Non-profit Organizations", "Restricted donor grant bank accounts, general corpus funds, public philanthropy, and direct social aid delivery."),
            new IndustryInfo("general-business", "General Business", "Versatile standard commercial operating chart of accounts suited for enterprise trade and services.")
    );

    public List<String> getAvailableIndustries() {
        return INDUSTRIES.stream().map(IndustryInfo::name).collect(Collectors.toList());
    }

    public List<TemplateSummaryDto> getAllTemplates() {
        return INDUSTRIES.stream()
                .map(info -> new TemplateSummaryDto(
                        info.id(),
                        info.name(),
                        info.description(),
                        getTemplateAccounts(info.id()).size()))
                .collect(Collectors.toList());
    }

    public TemplateDetailDto getTemplateDetails(String templateId) {
        IndustryInfo info = findIndustryInfo(templateId);
        List<AccountDef> accounts = getTemplateAccounts(info.id());
        List<TemplateAccountItem> items = accounts.stream()
                .map(a -> new TemplateAccountItem(a.code(), a.name(), a.type(), a.subtype(), a.normalBalance(), a.description()))
                .collect(Collectors.toList());
        return new TemplateDetailDto(info.id(), info.name(), info.description(), items);
    }

    public IndustryInfo findIndustryInfo(String templateIdOrName) {
        if (templateIdOrName == null || templateIdOrName.isBlank()) {
            return INDUSTRIES.get(INDUSTRIES.size() - 1); // default general-business
        }
        String needle = templateIdOrName.trim().toLowerCase();
        for (IndustryInfo info : INDUSTRIES) {
            if (info.id().equalsIgnoreCase(needle) || info.name().equalsIgnoreCase(templateIdOrName.trim())) {
                return info;
            }
        }
        for (IndustryInfo info : INDUSTRIES) {
            if (needle.contains(info.id()) || info.name().toLowerCase().contains(needle) || needle.contains(info.name().toLowerCase())) {
                return info;
            }
        }
        return INDUSTRIES.get(INDUSTRIES.size() - 1); // fallback general-business
    }

    public List<AccountDef> getTemplateAccounts(String industry) {
        List<AccountDef> accounts = new ArrayList<>(getBaseAccounts());
        if (industry == null) {
            accounts.addAll(getGeneralBusinessAccounts());
            return accounts;
        }

        String normalized = industry.trim().toLowerCase();
        if (normalized.contains("retail") || normalized.contains("commerce")) {
            accounts.addAll(getRetailEcommerceAccounts());
        } else if (normalized.contains("manufactur")) {
            accounts.addAll(getManufacturingAccounts());
        } else if (normalized.contains("wholesale") || normalized.contains("distribution")) {
            accounts.addAll(getWholesaleAccounts());
        } else if (normalized.contains("restaurant") || normalized.contains("food")) {
            accounts.addAll(getRestaurantAccounts());
        } else if (normalized.contains("hotel") || normalized.contains("hospitality")) {
            accounts.addAll(getHotelAccounts());
        } else if (normalized.contains("health") || normalized.contains("clinic")) {
            accounts.addAll(getHealthcareAccounts());
        } else if (normalized.contains("education") || normalized.contains("training")) {
            accounts.addAll(getEducationAccounts());
        } else if (normalized.contains("it") || normalized.contains("software")) {
            accounts.addAll(getITSoftwareAccounts());
        } else if (normalized.contains("consult") || normalized.contains("professional")) {
            accounts.addAll(getConsultingAccounts());
        } else if (normalized.contains("construction") || normalized.contains("real estate")) {
            accounts.addAll(getConstructionAccounts());
        } else if (normalized.contains("transport") || normalized.contains("logistics")) {
            accounts.addAll(getTransportAccounts());
        } else if (normalized.contains("agri")) {
            accounts.addAll(getAgricultureAccounts());
        } else if (normalized.contains("freelance") || normalized.contains("independent")) {
            accounts.addAll(getFreelancerAccounts());
        } else if (normalized.contains("trading")) {
            accounts.addAll(getTradingAccounts());
        } else if (normalized.contains("non-profit") || normalized.contains("ngo")) {
            accounts.addAll(getNonProfitAccounts());
        } else {
            accounts.addAll(getGeneralBusinessAccounts());
        }

        return accounts;
    }

    public List<ChartOfAccount> buildAccountsForOrganization(UUID organizationId, String industry) {
        List<AccountDef> definitions = getTemplateAccounts(industry);
        List<ChartOfAccount> entities = new ArrayList<>();
        for (AccountDef def : definitions) {
            ChartOfAccount account = ChartOfAccount.builder()
                    .organizationId(organizationId)
                    .accountCode(def.code())
                    .accountName(def.name())
                    .accountType(def.type())
                    .accountSubtype(def.subtype())
                    .normalBalance(def.normalBalance())
                    .description(def.description())
                    .openingBalance(BigDecimal.ZERO)
                    .currentBalance(BigDecimal.ZERO)
                    .isActive(true)
                    .isSystemAccount(true)
                    .build();
            entities.add(account);
        }
        return entities;
    }

    private List<AccountDef> getBaseAccounts() {
        return List.of(
                // 1000s: Current Assets
                new AccountDef("1010", "Cash in Hand", AccountType.ASSET, "CASH", NormalBalance.DEBIT, "Physical currency and petty cash"),
                new AccountDef("1020", "Bank Account (Operating)", AccountType.ASSET, "BANK", NormalBalance.DEBIT, "Primary commercial operating bank account"),
                new AccountDef("1050", "Accounts Receivable", AccountType.ASSET, "ACCOUNTS_RECEIVABLE", NormalBalance.DEBIT, "Amounts owed by customers for delivered goods/services"),
                new AccountDef("1090", "Prepaid Expenses", AccountType.ASSET, "CURRENT_ASSET", NormalBalance.DEBIT, "Advance payments made for rent, insurance, and utilities"),

                // 2000s: Current Liabilities
                new AccountDef("2010", "Accounts Payable", AccountType.LIABILITY, "ACCOUNTS_PAYABLE", NormalBalance.CREDIT, "Amounts owed to vendors and suppliers"),
                new AccountDef("2030", "GST / Sales Tax Payable", AccountType.LIABILITY, "TAX_PAYABLE", NormalBalance.CREDIT, "Output GST and taxes collected awaiting tax authority remittance"),
                new AccountDef("2040", "Salaries & Wages Payable", AccountType.LIABILITY, "CURRENT_LIABILITY", NormalBalance.CREDIT, "Accrued payroll and compensation obligations"),

                // 3000s: Equity
                new AccountDef("3010", "Owner's Capital", AccountType.EQUITY, "EQUITY", NormalBalance.CREDIT, "Initial and additional capital introduced by the business owners"),
                new AccountDef("3020", "Retained Earnings", AccountType.EQUITY, "EQUITY", NormalBalance.CREDIT, "Accumulated profits or losses from past accounting periods"),
                new AccountDef("3030", "Owner's Drawings", AccountType.EQUITY, "EQUITY", NormalBalance.DEBIT, "Distributions and personal drawings by owners"),

                // 6000s: Base Operating Expenses
                new AccountDef("6010", "Office Rent", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Commercial lease and workplace rent"),
                new AccountDef("6020", "Staff Salaries", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Employee compensation and allowances"),
                new AccountDef("6030", "Electricity & Utilities", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Power, water, and municipal utilities"),
                new AccountDef("6040", "Office Supplies & Printing", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Stationery, consumables, and printing")
        );
    }

    private List<AccountDef> getRetailEcommerceAccounts() {
        return List.of(
                new AccountDef("1060", "Merchandise Inventory", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Stock of goods held for sale to consumers"),
                new AccountDef("1030", "Payment Gateway Clearing", AccountType.ASSET, "BANK", NormalBalance.DEBIT, "Funds in transit from Razorpay, Stripe, or POS"),
                new AccountDef("1510", "Store Furniture & Fixtures", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Racks, display counters, and POS terminals"),
                new AccountDef("4010", "Retail Sales Revenue", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Income from retail counter sales"),
                new AccountDef("4020", "Online & E-commerce Sales", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Income from marketplace and website sales"),
                new AccountDef("5010", "Cost of Goods Sold - Retail", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Direct cost of products sold to customers"),
                new AccountDef("6050", "Payment Gateway Charges", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Transaction fees deducted by payment processors"),
                new AccountDef("6060", "Packaging & Courier Expenses", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Boxes, packing materials, and shipping fees")
        );
    }

    private List<AccountDef> getManufacturingAccounts() {
        return List.of(
                new AccountDef("1061", "Raw Materials Inventory", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Raw components and materials awaiting fabrication"),
                new AccountDef("1062", "Work in Progress (WIP)", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Goods currently on the shop floor under production"),
                new AccountDef("1063", "Finished Goods Inventory", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Completed manufactured goods ready for dispatch"),
                new AccountDef("1520", "Plant & Industrial Machinery", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Factory machines, presses, and heavy tools"),
                new AccountDef("4010", "Manufactured Goods Sales", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Revenue from manufactured item orders"),
                new AccountDef("4030", "Scrap & Byproduct Sales", AccountType.REVENUE, "OTHER_REVENUE", NormalBalance.CREDIT, "Income from industrial scrap recycling"),
                new AccountDef("5010", "Direct Raw Material Consumption", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Materials consumed directly in finished output"),
                new AccountDef("5020", "Direct Factory Labor", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Wages paid directly to factory machine operators"),
                new AccountDef("5030", "Factory Power & Fuel", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "High-tension electricity and industrial boiler fuel")
        );
    }

    private List<AccountDef> getWholesaleAccounts() {
        return List.of(
                new AccountDef("1060", "Bulk Wholesale Inventory", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Stock held in bulk pallet lots"),
                new AccountDef("1530", "Forklifts & Warehouse Equipment", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Material handling equipment"),
                new AccountDef("4010", "Wholesale Distribution Sales", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Gross revenue from B2B bulk orders"),
                new AccountDef("5010", "Cost of Goods Sold - Wholesale", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Wholesale acquisition cost of distributed products"),
                new AccountDef("6070", "Freight & Inbound Transport", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Logistics shipping from manufacturers to warehouse")
        );
    }

    private List<AccountDef> getRestaurantAccounts() {
        return List.of(
                new AccountDef("1060", "Food & Beverage Ingredients Stock", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Perishable and dry pantry supplies"),
                new AccountDef("1520", "Commercial Kitchen Equipment", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Ovens, fryers, refrigeration, and cookware"),
                new AccountDef("4010", "Dine-in Food Sales", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Revenue generated from dining room orders"),
                new AccountDef("4020", "Takeaway & Delivery Sales", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Zomato, Swiggy, and direct delivery income"),
                new AccountDef("5010", "Food & Provisions Cost", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Groceries, vegetables, dairy, and culinary ingredients"),
                new AccountDef("5020", "Kitchen Chef & Staff Wages", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Culinary preparation compensation")
        );
    }

    private List<AccountDef> getHotelAccounts() {
        return List.of(
                new AccountDef("1060", "Linen & Guest Amenities Stock", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Toiletries, bedding, and room supplies"),
                new AccountDef("1510", "Hotel Room Furnishings", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Beds, televisions, and guest room furniture"),
                new AccountDef("4010", "Room Accommodation Revenue", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Nightly room rental fees"),
                new AccountDef("4020", "Banquet & Event Income", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Hall rental, catering, and conference hosting"),
                new AccountDef("6060", "Housekeeping & Laundry Costs", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Cleaning chemicals, dry cleaning, and sanitization")
        );
    }

    private List<AccountDef> getHealthcareAccounts() {
        return List.of(
                new AccountDef("1060", "Pharmaceutical & Medical Consumables", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Medications, syringes, and clinical dressings"),
                new AccountDef("1520", "Diagnostic & Medical Devices", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Ultrasound, ECG, analyzers, and dental chairs"),
                new AccountDef("4010", "Patient Consultation Fees", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Doctor OPD consultation earnings"),
                new AccountDef("4020", "Diagnostic & Lab Test Revenue", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Pathology, radiology, and investigation charges"),
                new AccountDef("5010", "Cost of Medical Supplies Used", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Medicines and consumables dispensed to patients")
        );
    }

    private List<AccountDef> getEducationAccounts() {
        return List.of(
                new AccountDef("1510", "Classroom Furniture & Smartboards", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Desks, projectors, and digital teaching aids"),
                new AccountDef("4010", "Student Tuition Fees", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Semester, annual, or course registration revenue"),
                new AccountDef("4020", "Examination & Certificate Fees", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Testing, assessment, and credentialing income"),
                new AccountDef("5010", "Faculty & Teacher Compensation", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Instructors and academic faculty payroll")
        );
    }

    private List<AccountDef> getITSoftwareAccounts() {
        return List.of(
                new AccountDef("1520", "Developer Laptops & Server Infrastructure", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "MacBooks, test devices, and rack hardware"),
                new AccountDef("4010", "SaaS Subscription Revenue", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Recurring cloud software license billings"),
                new AccountDef("4020", "Custom Software Development Fees", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Milestone and hourly client engineering contracts"),
                new AccountDef("5010", "Cloud Hosting Infrastructure", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "AWS, Google Cloud, Azure, and Vercel compute bills"),
                new AccountDef("6050", "Developer Tools & SaaS Tooling", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "GitHub, Figma, Jira, and development licenses")
        );
    }

    private List<AccountDef> getConsultingAccounts() {
        return List.of(
                new AccountDef("4010", "Professional Advisory Fees", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Management, legal, or accounting retainer fees"),
                new AccountDef("4020", "Project Success & Milestone Fees", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Deliverable-based consulting compensation"),
                new AccountDef("5010", "Subcontractor & Specialist Costs", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Third-party experts engaged on projects"),
                new AccountDef("6060", "Business Travel & Client Per Diem", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Flights, trains, and on-site client visit expenses")
        );
    }

    private List<AccountDef> getConstructionAccounts() {
        return List.of(
                new AccountDef("1062", "Construction Projects in Progress", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Unbilled construction work on client sites"),
                new AccountDef("1520", "Excavators & Heavy Equipment", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Cranes, earthmovers, and scaffolding"),
                new AccountDef("4010", "Contract Construction Revenue", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Certified progress billings on contracts"),
                new AccountDef("5010", "Steel, Cement & Raw Materials", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Direct structural construction supplies"),
                new AccountDef("5020", "Site Labor & Subcontracting", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Masons, electricians, plumbers, and contractors")
        );
    }

    private List<AccountDef> getTransportAccounts() {
        return List.of(
                new AccountDef("1520", "Commercial Trucks & Transport Fleet", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Lorries, vans, and cargo carriers"),
                new AccountDef("4010", "Freight & Transport Charges", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Hauling, express delivery, and cargo revenue"),
                new AccountDef("5010", "Diesel, Petrol & Fleet Fuel", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Vehicle propulsion fuel expenditures"),
                new AccountDef("5020", "Highway Tolls & Transit Taxes", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "FasTag and state border road access charges"),
                new AccountDef("6070", "Fleet Maintenance & Servicing", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Tire replacements, engine overhaul, and repairs")
        );
    }

    private List<AccountDef> getAgricultureAccounts() {
        return List.of(
                new AccountDef("1060", "Harvested Crops & Produce Stock", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Grain, cotton, or fruit stock ready for market"),
                new AccountDef("1520", "Tractors & Harvesters", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Mechanized farming apparatus"),
                new AccountDef("4010", "Crop & Agricultural Sales", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Mandi and wholesale agricultural auctions"),
                new AccountDef("5010", "Seeds, Fertilizers & Pesticides", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Inputs for crop cycle production"),
                new AccountDef("5020", "Irrigation & Seasonal Farm Labor", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Sowing, weeding, and harvesting hands")
        );
    }

    private List<AccountDef> getFreelancerAccounts() {
        return List.of(
                new AccountDef("1520", "Computers & Creative Hardware", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Production workstation, cameras, and audio gear"),
                new AccountDef("4010", "Freelance & Creative Project Fees", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Compensation from freelance client assignments"),
                new AccountDef("6050", "Creative Software & Cloud Tools", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Adobe Creative Cloud, Midjourney, and tools"),
                new AccountDef("6060", "High-speed Internet & Communications", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Broadband fiber and client communications")
        );
    }

    private List<AccountDef> getTradingAccounts() {
        return List.of(
                new AccountDef("1060", "Trading Merchandise Stock", AccountType.ASSET, "INVENTORY", NormalBalance.DEBIT, "Inventory procured purely for commercial resale"),
                new AccountDef("4010", "Trading Sales Revenue", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Invoiced value of traded goods"),
                new AccountDef("5010", "Purchases of Trading Stock", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Acquisition value of goods traded"),
                new AccountDef("6060", "Brokerage & Trading Commission", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Intermediary trade facilitation charges")
        );
    }

    private List<AccountDef> getNonProfitAccounts() {
        return List.of(
                new AccountDef("1030", "Restricted Grant Bank Account", AccountType.ASSET, "BANK", NormalBalance.DEBIT, "Funds ear-marked strictly for donor projects"),
                new AccountDef("3010", "General Corpus Fund", AccountType.EQUITY, "EQUITY", NormalBalance.CREDIT, "Permanent institutional endowment funds"),
                new AccountDef("4010", "Public Donations & Contributions", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Unrestricted philanthropic contributions"),
                new AccountDef("4020", "Institutional Grants Received", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Foundational and government program funding"),
                new AccountDef("5010", "Direct Charitable Program Execution", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Relief, education, or healthcare aid delivery")
        );
    }

    private List<AccountDef> getGeneralBusinessAccounts() {
        return List.of(
                new AccountDef("1510", "Office Equipment & Furniture", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, "Standard office furniture and business assets"),
                new AccountDef("4010", "General Operating Sales Revenue", AccountType.REVENUE, "OPERATING_REVENUE", NormalBalance.CREDIT, "Core enterprise sales receipts"),
                new AccountDef("5010", "Direct Operating Costs", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, "Direct delivery expenses"),
                new AccountDef("6050", "General Administrative Expenses", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT, "Miscellaneous commercial operational costs")
        );
    }
}

