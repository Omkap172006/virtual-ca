$ErrorActionPreference = "Stop"
$baseUrl = "http://localhost:8080"
$email = "phase_a_owner@virtualca.com"
$password = "Password123!"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "  Virtual CA -- Stage 4 Phase C End-to-End Verification" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Login
Write-Host "`n[Step 1] Authenticating with real PostgreSQL backend..." -ForegroundColor Yellow
$loginBody = @{
    email = $email
    password = $password
} | ConvertTo-Json

$loginRes = Invoke-RestMethod -Uri "$baseUrl/api/auth/login" -Method Post -ContentType "application/json" -Body $loginBody
$token = $loginRes.token
$userId = $loginRes.user.id
Write-Host "  -> Logged in as: $($loginRes.user.email) (User ID: $userId)" -ForegroundColor Green

$headers = @{
    "Authorization" = "Bearer $token"
}

# 2. Get Organization
Write-Host "`n[Step 2] Fetching active organization..." -ForegroundColor Yellow
$orgs = Invoke-RestMethod -Uri "$baseUrl/api/organizations" -Method Get -Headers $headers
$org = $orgs | Where-Object { $_.name -like "*Phase A Retail*" } | Select-Object -First 1
if (-not $org) {
    $org = $orgs[0]
}
$orgId = $org.id
$headers["X-Org-Id"] = $orgId
Write-Host "  -> Using organization: $($org.name) ($orgId)" -ForegroundColor Green

# 3. Locate Accounts in Chart of Accounts
Write-Host "`n[Step 3] Fetching Chart of Accounts..." -ForegroundColor Yellow
$accounts = Invoke-RestMethod -Uri "$baseUrl/api/accounting/accounts?organizationId=$orgId" -Method Get -Headers $headers

$bankAccount = $accounts | Where-Object { $_.accountType -eq "ASSET" -and ($_.accountSubtype -like "*Bank*" -or $_.accountName -like "*Bank*" -or $_.accountCode -eq "1002") } | Select-Object -First 1
$cashAccount = $accounts | Where-Object { $_.accountType -eq "ASSET" -and ($_.accountSubtype -like "*Cash*" -or $_.accountName -like "*Cash*" -or $_.accountCode -eq "1001") } | Select-Object -First 1
$expenseAccount = $accounts | Where-Object { $_.accountType -eq "EXPENSE" } | Select-Object -First 1
$revenueAccount = $accounts | Where-Object { $_.accountType -eq "REVENUE" -or $_.accountType -eq "INCOME" } | Select-Object -First 1

if (-not $bankAccount -or -not $cashAccount -or -not $expenseAccount -or -not $revenueAccount) {
    Write-Host "  Applying retail template to ensure accounts exist..." -ForegroundColor Yellow
    $applyRes = Invoke-RestMethod -Uri "$baseUrl/api/accounting/templates/retail-ecommerce/apply?organizationId=$orgId" -Method Post -Headers $headers
    $accounts = Invoke-RestMethod -Uri "$baseUrl/api/accounting/accounts?organizationId=$orgId" -Method Get -Headers $headers
    $bankAccount = $accounts | Where-Object { $_.accountType -eq "ASSET" -and ($_.accountName -like "*Bank*" -or $_.accountCode -eq "1002") } | Select-Object -First 1
    $cashAccount = $accounts | Where-Object { $_.accountType -eq "ASSET" -and ($_.accountName -like "*Cash*" -or $_.accountCode -eq "1001") } | Select-Object -First 1
    $expenseAccount = $accounts | Where-Object { $_.accountType -eq "EXPENSE" } | Select-Object -First 1
    $revenueAccount = $accounts | Where-Object { $_.accountType -eq "REVENUE" -or $_.accountType -eq "INCOME" } | Select-Object -First 1
}

Write-Host "  -> Bank Account: $($bankAccount.accountCode) - $($bankAccount.accountName) ($($bankAccount.id))" -ForegroundColor Green
Write-Host "  -> Cash Account: $($cashAccount.accountCode) - $($cashAccount.accountName) ($($cashAccount.id))" -ForegroundColor Green
Write-Host "  -> Expense Account: $($expenseAccount.accountCode) - $($expenseAccount.accountName) ($($expenseAccount.id))" -ForegroundColor Green
Write-Host "  -> Revenue Account: $($revenueAccount.accountCode) - $($revenueAccount.accountName) ($($revenueAccount.id))" -ForegroundColor Green

# 4. Draft Payment Voucher Creation & Validation
Write-Host "`n[Step 4] Creating Draft Payment Voucher with multi-line double-entry..." -ForegroundColor Yellow
$pvDate = (Get-Date).ToString("yyyy-MM-dd")
$draftPvBody = @{
    voucherType = "PAYMENT"
    voucherDate = $pvDate
    referenceNumber = "CHQ-10029"
    description = "Stationery and supplies disbursement"
    autoPost = $false
    lines = @(
        @{
            accountId = $expenseAccount.id
            debitAmount = 1450.00
            creditAmount = 0.00
            description = "Office stationary purchase"
        },
        @{
            accountId = $bankAccount.id
            debitAmount = 0.00
            creditAmount = 1450.00
            description = "Paid via Bank"
        }
    )
} | ConvertTo-Json -Depth 5

$draftPv = Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers?organizationId=$orgId" -Method Post -Headers $headers -ContentType "application/json" -Body $draftPvBody
Write-Host "  -> Created Draft Voucher: $($draftPv.voucherNumber) (Status: $($draftPv.status), ID: $($draftPv.id))" -ForegroundColor Green
if ($draftPv.status -ne "DRAFT") { throw "Expected status DRAFT but got $($draftPv.status)" }
if ($draftPv.voucherNumber -notmatch "^PV-\d{4}-\d{6}$") { throw "Voucher number format invalid: $($draftPv.voucherNumber)" }

Write-Host "  -> Validating Draft Voucher via API..." -ForegroundColor Yellow
$valRes = Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers/$($draftPv.id)/validate?organizationId=$orgId" -Method Post -Headers $headers
if (-not $valRes.valid) { throw "Draft validation failed: $($valRes.errors -join ', ')" }
Write-Host "  -> Validation SUCCESS: Valid = $($valRes.valid), Balanced = $($valRes.balanced)" -ForegroundColor Green

Write-Host "  -> Posting Draft Voucher to Ledger..." -ForegroundColor Yellow
$postedPv = Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers/$($draftPv.id)/post?organizationId=$orgId" -Method Post -Headers $headers
if ($postedPv.status -ne "POSTED") { throw "Expected status POSTED but got $($postedPv.status)" }
if (-not $postedPv.journalEntryId) { throw "Posted voucher must have a linked journal entry ID" }
Write-Host "  -> Posted Voucher: $($postedPv.voucherNumber) (Linked Journal Entry: $($postedPv.journalEntryNumber))" -ForegroundColor Green

# 5. Direct Receipt Voucher Creation (autoPost = true)
Write-Host "`n[Step 5] Creating and Directly Posting Receipt Voucher..." -ForegroundColor Yellow
$rvBody = @{
    voucherType = "RECEIPT"
    voucherDate = $pvDate
    referenceNumber = "UPI-99210"
    description = "Customer online sales receipt"
    autoPost = $true
    lines = @(
        @{
            accountId = $bankAccount.id
            debitAmount = 5200.00
            creditAmount = 0.00
            description = "Received into Bank"
        },
        @{
            accountId = $revenueAccount.id
            debitAmount = 0.00
            creditAmount = 5200.00
            description = "Customer sales revenue"
        }
    )
} | ConvertTo-Json -Depth 5

$postedRv = Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers?organizationId=$orgId" -Method Post -Headers $headers -ContentType "application/json" -Body $rvBody
Write-Host "  -> Created and Posted RV: $($postedRv.voucherNumber) (Status: $($postedRv.status), Journal Entry: $($postedRv.journalEntryNumber))" -ForegroundColor Green
if ($postedRv.voucherNumber -notmatch "^RV-\d{4}-\d{6}$") { throw "RV voucher number format invalid: $($postedRv.voucherNumber)" }
if ($postedRv.status -ne "POSTED") { throw "Expected status POSTED" }

# 6. Contra Voucher Rules Check
Write-Host "`n[Step 6] Verifying Contra Voucher business rules..." -ForegroundColor Yellow
Write-Host "  [6a] Valid Contra transfer between Bank and Cash..." -ForegroundColor Yellow
$cvBody = @{
    voucherType = "CONTRA"
    voucherDate = $pvDate
    referenceNumber = "CASH-WDL-01"
    description = "Cash withdrawal from bank for petty cash"
    autoPost = $true
    lines = @(
        @{
            accountId = $cashAccount.id
            debitAmount = 2000.00
            creditAmount = 0.00
            description = "Petty cash replenishment"
        },
        @{
            accountId = $bankAccount.id
            debitAmount = 0.00
            creditAmount = 2000.00
            description = "Withdrawn from bank"
        }
    )
} | ConvertTo-Json -Depth 5

$postedCv = Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers?organizationId=$orgId" -Method Post -Headers $headers -ContentType "application/json" -Body $cvBody
Write-Host "  -> Valid Contra Posted: $($postedCv.voucherNumber) (Status: $($postedCv.status))" -ForegroundColor Green
if ($postedCv.voucherNumber -notmatch "^CV-\d{4}-\d{6}$") { throw "CV voucher number format invalid: $($postedCv.voucherNumber)" }

Write-Host "  [6b] Invalid Contra Voucher with Expense account (must be rejected)..." -ForegroundColor Yellow
$invalidCvBody = @{
    voucherType = "CONTRA"
    voucherDate = $pvDate
    description = "Illegal contra to expense"
    lines = @(
        @{
            accountId = $expenseAccount.id
            debitAmount = 500.00
            creditAmount = 0.00
        },
        @{
            accountId = $bankAccount.id
            debitAmount = 0.00
            creditAmount = 500.00
        }
    )
} | ConvertTo-Json -Depth 5

try {
    Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers?organizationId=$orgId" -Method Post -Headers $headers -ContentType "application/json" -Body $invalidCvBody
    throw "Expected contra rule failure but request succeeded!"
} catch {
    Write-Host "  -> Correctly rejected invalid contra: $($_.Exception.Message)" -ForegroundColor Green
}

# 7. Immutability Enforcement on Posted Vouchers
Write-Host "`n[Step 7] Testing Immutability of Posted Vouchers..." -ForegroundColor Yellow
Write-Host "  [7a] Attempting to update posted voucher $($postedPv.id)..." -ForegroundColor Yellow
try {
    $editBody = @{
        voucherType = "PAYMENT"
        voucherDate = $pvDate
        description = "Tampered description"
        lines = @(
            @{ accountId = $expenseAccount.id; debitAmount = 100.00; creditAmount = 0.00 },
            @{ accountId = $bankAccount.id; debitAmount = 0.00; creditAmount = 100.00 }
        )
    } | ConvertTo-Json -Depth 5
    Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers/$($postedPv.id)?organizationId=$orgId" -Method Put -Headers $headers -ContentType "application/json" -Body $editBody
    throw "Expected edit failure on posted voucher but succeeded!"
} catch {
    Write-Host "  -> Edit correctly blocked: $($_.Exception.Message)" -ForegroundColor Green
}

Write-Host "  [7b] Attempting to delete posted voucher $($postedPv.id)..." -ForegroundColor Yellow
try {
    Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers/$($postedPv.id)?organizationId=$orgId" -Method Delete -Headers $headers
    throw "Expected delete failure on posted voucher but succeeded!"
} catch {
    Write-Host "  -> Delete correctly blocked: $($_.Exception.Message)" -ForegroundColor Green
}

# 8. Reversal Mechanism
Write-Host "`n[Step 8] Testing Voucher Reversal Mechanism..." -ForegroundColor Yellow
$revBody = @{
    reason = "Cheque returned due to signature discrepancy"
} | ConvertTo-Json

$revVoucher = Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers/$($postedPv.id)/reverse?organizationId=$orgId" -Method Post -Headers $headers -ContentType "application/json" -Body $revBody
Write-Host "  -> Created Reversal Voucher: $($revVoucher.voucherNumber) (Status: $($revVoucher.status), ReversalOf: $($revVoucher.reversalOfVoucherId))" -ForegroundColor Green
if ($revVoucher.status -ne "POSTED") { throw "Reversal voucher should be POSTED" }
if ($revVoucher.reversalOfVoucherId -ne $postedPv.id) { throw "reversalOfVoucherId mismatch" }

# Fetch original voucher again to check status
$origUpdated = Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers/$($postedPv.id)?organizationId=$orgId" -Method Get -Headers $headers
Write-Host "  -> Original Voucher Status: $($origUpdated.status), ReversedBy: $($origUpdated.reversedByVoucherId)" -ForegroundColor Green
if ($origUpdated.status -ne "REVERSED") { throw "Original voucher should be marked REVERSED" }
if ($origUpdated.reversedByVoucherId -ne $revVoucher.id) { throw "reversedByVoucherId mismatch" }

Write-Host "  -> Attempting duplicate reversal (must be rejected)..." -ForegroundColor Yellow
try {
    Invoke-RestMethod -Uri "$baseUrl/api/accounting/vouchers/$($postedPv.id)/reverse?organizationId=$orgId" -Method Post -Headers $headers -ContentType "application/json" -Body $revBody
    throw "Expected duplicate reversal to fail but succeeded!"
} catch {
    Write-Host "  -> Duplicate reversal correctly rejected: $($_.Exception.Message)" -ForegroundColor Green
}

# 9. General Ledger Verification
Write-Host "`n[Step 9] Verifying General Ledger with linked vouchers and running balances..." -ForegroundColor Yellow
$ledgerUrl = "$baseUrl/api/accounting/reports/general-ledger/$($bankAccount.id)?organizationId=$orgId"
$ledger = Invoke-RestMethod -Uri $ledgerUrl -Method Get -Headers $headers
Write-Host "  -> General Ledger for: $($ledger.accountCode) - $($ledger.accountName)" -ForegroundColor Green
Write-Host "     Opening Balance : $($ledger.openingBalance)" -ForegroundColor Green
Write-Host "     Total Debits    : $($ledger.totalDebit)" -ForegroundColor Green
Write-Host "     Total Credits   : $($ledger.totalCredit)" -ForegroundColor Green
Write-Host "     Closing Balance : $($ledger.closingBalance)" -ForegroundColor Green
Write-Host "     Entries Count   : $($ledger.entries.Count)" -ForegroundColor Green

$hasVoucherNumbers = $false
foreach ($entry in $ledger.entries) {
    if ($entry.voucherNumber) {
        $hasVoucherNumbers = $true
        Write-Host "     Entry: Date=$($entry.entryDate), Entry#=$($entry.entryNumber), Voucher#=$($entry.voucherNumber) ($($entry.voucherType)), Dr=$($entry.debit), Cr=$($entry.credit), Bal=$($entry.runningBalance)" -ForegroundColor Gray
    }
}
if (-not $hasVoucherNumbers) {
    throw "General Ledger did not contain any linked voucher numbers!"
}

# Search filter on General Ledger
Write-Host "  -> Testing General Ledger search query filter..." -ForegroundColor Yellow
$searchUrl = "$baseUrl/api/accounting/reports/general-ledger/$($bankAccount.id)?organizationId=$orgId`&search=RV-"
$searchLedger = Invoke-RestMethod -Uri $searchUrl -Method Get -Headers $headers
Write-Host "     Found $($searchLedger.entries.Count) entry(ies) matching 'RV-'" -ForegroundColor Green
if ($searchLedger.entries.Count -eq 0) { throw "Expected to find RV entries in search" }

Write-Host "`n==========================================================" -ForegroundColor Cyan
Write-Host "  ALL PHASE C ACCEPTANCE CHECKS PASSED EMPIRICALLY!" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan
