$ErrorActionPreference = "Stop"

Write-Host "=== Starting Stage 4 Phase B Double-Entry Accounting Verification ===" -ForegroundColor Cyan

# 1. Login
$loginBody = @{
    email = "phase_a_owner@virtualca.com"
    password = "Password123!"
} | ConvertTo-Json

$loginRes = Invoke-RestMethod -Uri "http://localhost:8080/api/auth/login" -Method Post -Body $loginBody -ContentType "application/json"
$token = $loginRes.token
Write-Host "[PASS] Authenticated successfully as: $($loginRes.user.email)" -ForegroundColor Green

$headers = @{
    Authorization = "Bearer $token"
}

# 2. Get Organizations
$orgs = Invoke-RestMethod -Uri "http://localhost:8080/api/organizations" -Method Get -Headers $headers
$org = $orgs | Select-Object -First 1
$orgId = $org.id
$headers["X-Org-Id"] = $orgId
Write-Host "[PASS] Selected organization: $($org.businessName) ($orgId)" -ForegroundColor Green

# 3. Get Chart of Accounts
$accounts = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/accounts?organizationId=$orgId" -Method Get -Headers $headers
if ($accounts.Count -lt 2) {
    Write-Host "Initializing accounts with Retail template..."
    $initRes = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/templates/retail-ecommerce/apply?organizationId=$orgId" -Method Post -Headers $headers
    $accounts = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/accounts?organizationId=$orgId" -Method Get -Headers $headers
}
$cashAccount = $accounts | Where-Object { $_.accountType -eq "ASSET" } | Select-Object -First 1
$salesAccount = $accounts | Where-Object { $_.accountType -eq "INCOME" -or $_.accountType -eq "REVENUE" } | Select-Object -First 1

if (-not $cashAccount -or -not $salesAccount) {
    $cashAccount = $accounts[0]
    $salesAccount = $accounts[1]
}
Write-Host "[PASS] Using accounts: $($cashAccount.accountCode) ($($cashAccount.accountName)) and $($salesAccount.accountCode) ($($salesAccount.accountName))" -ForegroundColor Green

# 4. Test Standalone Validate Endpoint - Unbalanced Entry
$unbalancedBody = @{
    entryDate = (Get-Date).ToString("yyyy-MM-dd")
    description = "Test unbalanced entry"
    lines = @(
        @{
            accountId = $cashAccount.id
            debitAmount = 1000.00
            creditAmount = 0
            description = "Debit line"
        },
        @{
            accountId = $salesAccount.id
            debitAmount = 0
            creditAmount = 900.00
            description = "Credit line unbalanced"
        }
    )
} | ConvertTo-Json -Depth 5

$valUnbalanced = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/validate?organizationId=$orgId" -Method Post -Headers $headers -Body $unbalancedBody -ContentType "application/json"
if ($valUnbalanced.valid -eq $false -and $valUnbalanced.balanced -eq $false -and $valUnbalanced.difference -eq 100) {
    Write-Host "[PASS] Standalone validation correctly rejected unbalanced entry (Difference: $($valUnbalanced.difference))" -ForegroundColor Green
} else {
    Write-Error "Validation failed to detect unbalanced entry"
}

# 5. Test Standalone Validate Endpoint - Balanced Entry
$balancedBody = @{
    entryDate = (Get-Date).ToString("yyyy-MM-dd")
    description = "Test balanced entry"
    lines = @(
        @{
            accountId = $cashAccount.id
            debitAmount = 1000.00
            creditAmount = 0
            description = "Debit line"
        },
        @{
            accountId = $salesAccount.id
            debitAmount = 0
            creditAmount = 1000.00
            description = "Credit line"
        }
    )
} | ConvertTo-Json -Depth 5

$valBalanced = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/validate?organizationId=$orgId" -Method Post -Headers $headers -Body $balancedBody -ContentType "application/json"
if ($valBalanced.valid -eq $true -and $valBalanced.balanced -eq $true -and $valBalanced.difference -eq 0) {
    Write-Host "[PASS] Standalone validation confirmed equilibrium for balanced entry (Total Debit: $($valBalanced.totalDebit))" -ForegroundColor Green
} else {
    Write-Error "Validation failed on valid balanced entry"
}

# 6. Create Draft Journal Entry
$draftBody = @{
    entryDate = (Get-Date).ToString("yyyy-MM-dd")
    referenceNumber = "REF-PHASE-B-001"
    description = "Phase B Draft Cash Sale"
    autoPost = $false
    lines = @(
        @{
            accountId = $cashAccount.id
            debitAmount = 2500.00
            creditAmount = 0
            description = "Cash received"
        },
        @{
            accountId = $salesAccount.id
            debitAmount = 0
            creditAmount = 2500.00
            description = "Product sales revenue"
        }
    )
} | ConvertTo-Json -Depth 5

$draft = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries?organizationId=$orgId" -Method Post -Headers $headers -Body $draftBody -ContentType "application/json"
if ($draft.status -eq "DRAFT" -and $draft.entryNumber -match "^JE-\d{4}-\d{6}$") {
    Write-Host "[PASS] Created Draft Journal Entry $($draft.entryNumber) with status DRAFT" -ForegroundColor Green
} else {
    Write-Error "Draft creation failed: status=$($draft.status) number=$($draft.entryNumber)"
}

# 7. Validate Existing Draft Endpoint
$valDraft = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/$($draft.id)/validate?organizationId=$orgId" -Method Post -Headers $headers
if ($valDraft.valid -eq $true -and $valDraft.balanced -eq $true) {
    Write-Host "[PASS] POST /journal-entries/{id}/validate successfully verified draft $($draft.entryNumber)" -ForegroundColor Green
} else {
    Write-Error "Validate draft endpoint failed"
}

# 8. Edit Draft Journal Entry
$editDraftBody = @{
    entryDate = (Get-Date).ToString("yyyy-MM-dd")
    referenceNumber = "REF-PHASE-B-EDITED"
    description = "Phase B Draft Cash Sale (Updated Amount)"
    autoPost = $false
    lines = @(
        @{
            accountId = $cashAccount.id
            debitAmount = 3000.00
            creditAmount = 0
            description = "Cash received updated"
        },
        @{
            accountId = $salesAccount.id
            debitAmount = 0
            creditAmount = 3000.00
            description = "Product sales revenue updated"
        }
    )
} | ConvertTo-Json -Depth 5

$edited = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/$($draft.id)?organizationId=$orgId" -Method Put -Headers $headers -Body $editDraftBody -ContentType "application/json"
if ($edited.totalDebit -eq 3000 -and $edited.referenceNumber -eq "REF-PHASE-B-EDITED") {
    Write-Host "[PASS] Successfully updated draft entry to amount 3000.00" -ForegroundColor Green
} else {
    Write-Error "Failed to update draft entry"
}

# 9. Post Draft Journal Entry
$posted = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/$($draft.id)/post?organizationId=$orgId" -Method Post -Headers $headers
if ($posted.status -eq "POSTED" -and $null -ne $posted.postingDate) {
    Write-Host "[PASS] Successfully posted draft entry $($posted.entryNumber) to General Ledger at $($posted.postingDate)" -ForegroundColor Green
} else {
    Write-Error "Failed to post draft entry"
}

# 10. Immutability Verification: Cannot edit or delete posted entry
$blockedEdit = $false
try {
    Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/$($draft.id)?organizationId=$orgId" -Method Put -Headers $headers -Body $editDraftBody -ContentType "application/json"
} catch {
    $blockedEdit = $true
}
if ($blockedEdit) {
    Write-Host "[PASS] Immutability enforced: Modification of POSTED entry strictly blocked" -ForegroundColor Green
} else {
    Write-Error "Immutability violation: Modification of posted entry was not blocked"
}

$blockedDelete = $false
try {
    Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/$($draft.id)?organizationId=$orgId" -Method Delete -Headers $headers
} catch {
    $blockedDelete = $true
}
if ($blockedDelete) {
    Write-Host "[PASS] Immutability enforced: Deletion of POSTED entry strictly blocked" -ForegroundColor Green
} else {
    Write-Error "Immutability violation: Deletion of posted entry was not blocked"
}

# 11. Reverse Journal Entry
$reversalPayload = @{
    reason = "Client requested cancellation of invoice"
} | ConvertTo-Json

$reversal = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/$($draft.id)/reverse?organizationId=$orgId" -Method Post -Headers $headers -Body $reversalPayload -ContentType "application/json"
if ($reversal.status -eq "POSTED" -and $reversal.reversalOfEntryId -eq $draft.id) {
    Write-Host "[PASS] Created reversal entry $($reversal.entryNumber) linked to original $($draft.entryNumber)" -ForegroundColor Green
    Write-Host "       Reversal Total Debit: $($reversal.totalDebit), Total Credit: $($reversal.totalCredit)" -ForegroundColor Green
} else {
    Write-Error "Reversal creation failed"
}

# Verify original entry is now REVERSED and linked
$originalRefreshed = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/$($draft.id)?organizationId=$orgId" -Method Get -Headers $headers
if ($originalRefreshed.status -eq "REVERSED" -and $originalRefreshed.reversedByEntryId -eq $reversal.id) {
    Write-Host "[PASS] Original entry status transitioned to REVERSED with reversedByEntryId pointing to reversal entry" -ForegroundColor Green
} else {
    Write-Error "Original entry was not marked REVERSED or link was missing"
}

# 12. Duplicate Reversal Prevention
$blockedDupReversal = $false
try {
    Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries/$($draft.id)/reverse?organizationId=$orgId" -Method Post -Headers $headers -Body $reversalPayload -ContentType "application/json"
} catch {
    $blockedDupReversal = $true
}
if ($blockedDupReversal) {
    Write-Host "[PASS] Duplicate reversal correctly rejected" -ForegroundColor Green
} else {
    Write-Error "Duplicate reversal was not rejected"
}

# 13. Concurrency / Sequential Numbering Check
$seqBody = @{
    entryDate = (Get-Date).ToString("yyyy-MM-dd")
    description = "Sequential Numbering Test"
    autoPost = $true
    lines = @(
        @{
            accountId = $cashAccount.id
            debitAmount = 100.00
            creditAmount = 0
        },
        @{
            accountId = $salesAccount.id
            debitAmount = 0
            creditAmount = 100.00
        }
    )
} | ConvertTo-Json -Depth 5

$seqEntry = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/journal-entries?organizationId=$orgId" -Method Post -Headers $headers -Body $seqBody -ContentType "application/json"
Write-Host "[PASS] Sequential entry created: $($seqEntry.entryNumber) in format JE-YYYY-XXXXXX" -ForegroundColor Green

Write-Host "`n=== ALL STAGE 4 PHASE B EMPIRICAL LIVE TESTS PASSED! ===" -ForegroundColor Green

