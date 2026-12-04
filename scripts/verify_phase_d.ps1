$ErrorActionPreference = "Stop"

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "VIRTUAL CA - STAGE 4 PHASE D E2E REPORTING VERIFICATION" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

# 1. Login
$loginBody = @{
    email = "phase_a_owner@virtualca.com"
    password = "Password123!"
} | ConvertTo-Json

Write-Host "`n1. Authenticating as phase_a_owner@virtualca.com..." -ForegroundColor Yellow
$loginRes = Invoke-RestMethod -Uri "http://localhost:8080/api/auth/login" -Method Post -Body $loginBody -ContentType "application/json"
$token = $loginRes.token
$orgId = "fe45a1b6-2421-4562-aa93-40ad743c0f0b"
Write-Host "-> JWT obtained successfully. Target Org ID: $orgId" -ForegroundColor Green

$headers = @{
    Authorization = "Bearer $token"
}

# 2. Test Trial Balance (Standard AsOfDate)
Write-Host "`n2. Testing Trial Balance (asOfDate=2026-12-31)..." -ForegroundColor Yellow
$tb = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/reports/trial-balance?organizationId=$orgId&asOfDate=2026-12-31" -Headers $headers -Method Get

Write-Host "   Trial Balance Balanced: $($tb.balanced)" -ForegroundColor Green
Write-Host "   Difference: $($tb.difference)" -ForegroundColor Green
Write-Host "   Total Closing Debit:  $($tb.totalClosingDebit)" -ForegroundColor Green
Write-Host "   Total Closing Credit: $($tb.totalClosingCredit)" -ForegroundColor Green
Write-Host "   Total Accounts in TB: $($tb.accounts.Count)" -ForegroundColor Green

if ($tb.balanced -ne $true -or $tb.difference -ne 0) {
    throw "Trial balance failed equilibrium verification!"
}
if ($tb.totalClosingDebit -ne $tb.totalClosingCredit) {
    throw "Total Closing Debit ($($tb.totalClosingDebit)) != Total Closing Credit ($($tb.totalClosingCredit))"
}

# 3. Test Trial Balance with Date Range and Zero Balances
Write-Host "`n3. Testing Trial Balance (date range & includeZeroBalances=true)..." -ForegroundColor Yellow
$tbZero = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/reports/trial-balance?organizationId=$orgId&startDate=2026-04-01&endDate=2026-12-31&includeZeroBalances=true" -Headers $headers -Method Get
Write-Host "   Total Accounts with zero balances: $($tbZero.accounts.Count)" -ForegroundColor Green
if ($tbZero.accounts.Count -lt $tb.accounts.Count) {
    throw "Zero balances count should be >= non-zero accounts count!"
}

# 4. Test Profit & Loss Statement
Write-Host "`n4. Testing Statement of Profit & Loss (2026-04-01 to 2026-12-31)..." -ForegroundColor Yellow
$pl = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/reports/profit-loss?organizationId=$orgId&startDate=2026-04-01&endDate=2026-12-31" -Headers $headers -Method Get

Write-Host "   Total Revenue:        $($pl.totalRevenue)" -ForegroundColor Green
Write-Host "   Cost of Goods Sold:   $($pl.costOfGoodsSold)" -ForegroundColor Green
Write-Host "   Gross Profit:         $($pl.grossProfit)" -ForegroundColor Green
Write-Host "   Operating Expenses:   $($pl.operatingExpenses)" -ForegroundColor Green
Write-Host "   Operating Profit:     $($pl.operatingProfit)" -ForegroundColor Green
Write-Host "   Other Income:         $($pl.otherIncome)" -ForegroundColor Green
Write-Host "   Other Expenses:       $($pl.otherExpenses)" -ForegroundColor Green
Write-Host "   Total Income:         $($pl.totalIncome)" -ForegroundColor Green
Write-Host "   Total Expenses:       $($pl.totalExpenses)" -ForegroundColor Green
Write-Host "   Net Profit / (Loss):  $($pl.netProfit)" -ForegroundColor Green

# Mathematical verification
$expectedGross = [decimal]$pl.totalRevenue - [decimal]$pl.costOfGoodsSold
if ([decimal]$pl.grossProfit -ne $expectedGross) {
    throw "Gross Profit calculation mismatch: expected $expectedGross, got $($pl.grossProfit)"
}
$expectedNet = [decimal]$pl.totalIncome - [decimal]$pl.totalExpenses
if ([decimal]$pl.netProfit -ne $expectedNet) {
    throw "Net Profit calculation mismatch: expected $expectedNet, got $($pl.netProfit)"
}

# 5. Test Comparative Profit & Loss
Write-Host "`n5. Testing Comparative P&L with Prior Period..." -ForegroundColor Yellow
$compPl = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/reports/profit-loss?organizationId=$orgId&startDate=2026-04-01&endDate=2026-12-31&comparisonStartDate=2025-04-01&comparisonEndDate=2026-03-31" -Headers $headers -Method Get

Write-Host "   Has Comparison: $($compPl.hasComparison)" -ForegroundColor Green
Write-Host "   Comparison Net Profit: $($compPl.comparisonNetProfit)" -ForegroundColor Green
Write-Host "   Net Profit Variance:   $($compPl.netProfitVariance)" -ForegroundColor Green
if ($compPl.hasComparison -ne $true) {
    throw "Comparative P&L hasComparison should be true!"
}

# 6. Test Balance Sheet
Write-Host "`n6. Testing Balance Sheet (asOfDate=2026-12-31)..." -ForegroundColor Yellow
$bs = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/reports/balance-sheet?organizationId=$orgId&asOfDate=2026-12-31" -Headers $headers -Method Get

Write-Host "   Total Assets:                  $($bs.totalAssets)" -ForegroundColor Green
Write-Host "   Current Assets Total:          $($bs.currentAssetsTotal)" -ForegroundColor Green
Write-Host "   Fixed Assets Total:            $($bs.fixedAssetsTotal)" -ForegroundColor Green
Write-Host "   Total Liabilities:             $($bs.totalLiabilities)" -ForegroundColor Green
Write-Host "   Current Liabilities Total:     $($bs.currentLiabilitiesTotal)" -ForegroundColor Green
Write-Host "   Long-Term Liabilities Total:   $($bs.longTermLiabilitiesTotal)" -ForegroundColor Green
Write-Host "   Capital & Equity:              $($bs.capitalEquity)" -ForegroundColor Green
Write-Host "   Prior Retained Earnings:       $($bs.priorRetainedEarnings)" -ForegroundColor Green
Write-Host "   Current Period Net Profit:     $($bs.currentPeriodProfit)" -ForegroundColor Green
Write-Host "   Cumulative Retained Earnings:  $($bs.retainedEarnings)" -ForegroundColor Green
Write-Host "   Total Equity:                  $($bs.totalEquity)" -ForegroundColor Green
Write-Host "   Total Liabilities & Equity:    $($bs.totalLiabilitiesAndEquity)" -ForegroundColor Green
Write-Host "   Balance Sheet Balanced:        $($bs.balanced)" -ForegroundColor Green
Write-Host "   Imbalance Amount:              $($bs.imbalanceAmount)" -ForegroundColor Green

# Equation Check: Assets = Liabilities + Equity
$expectedTotalLiabEquity = [decimal]$bs.totalLiabilities + [decimal]$bs.totalEquity
if ([decimal]$bs.totalAssets -ne $expectedTotalLiabEquity) {
    throw "Balance Sheet Equation Violated: Total Assets ($($bs.totalAssets)) != Liabilities ($($bs.totalLiabilities)) + Equity ($($bs.totalEquity))"
}
if ($bs.balanced -ne $true -or [decimal]$bs.imbalanceAmount -ne 0) {
    throw "Balance sheet balanced flag is false or imbalance amount > 0!"
}

# 7. Test Cash Flow Statement & General Ledger Reconciliation
Write-Host "`n7. Testing Cash Flow Statement & GL Reconciliation..." -ForegroundColor Yellow
$cf = Invoke-RestMethod -Uri "http://localhost:8080/api/accounting/reports/cash-flow?organizationId=$orgId&startDate=2026-04-01&endDate=2026-12-31" -Headers $headers -Method Get

$openingCash = if ($null -ne $cf.openingCashBalance) { $cf.openingCashBalance } else { $cf.beginningCashBalance }
$closingCash = if ($null -ne $cf.closingCashBalance) { $cf.closingCashBalance } else { $cf.endingCashBalance }
$isReconciled = if ($null -ne $cf.isReconciledWithLedger) { $cf.isReconciledWithLedger } else { $cf.reconciledWithLedger }

Write-Host "   Operating Activities Total:    $($cf.operatingActivitiesTotal)" -ForegroundColor Green
Write-Host "   Investing Activities Total:    $($cf.investingActivitiesTotal)" -ForegroundColor Green
Write-Host "   Financing Activities Total:    $($cf.financingActivitiesTotal)" -ForegroundColor Green
Write-Host "   Unclassified Activities Total: $($cf.unclassifiedActivitiesTotal)" -ForegroundColor Green
Write-Host "   Net Cash Flow:                 $($cf.netCashFlow)" -ForegroundColor Green
Write-Host "   Opening Cash Balance:          $openingCash" -ForegroundColor Green
Write-Host "   Ending Cash Balance:           $closingCash" -ForegroundColor Green
Write-Host "   GL Closing Cash Balance:       $($cf.ledgerClosingCashBalance)" -ForegroundColor Green
Write-Host "   Reconciled with GL:            $isReconciled" -ForegroundColor Green
Write-Host "   Reconciliation Discrepancy:    $($cf.reconciliationDiscrepancy)" -ForegroundColor Green

# Verify Cash Flow Math
$expectedNetFlow = [decimal]$cf.operatingActivitiesTotal + [decimal]$cf.investingActivitiesTotal + [decimal]$cf.financingActivitiesTotal + [decimal]$cf.unclassifiedActivitiesTotal
if ([decimal]$cf.netCashFlow -ne $expectedNetFlow) {
    throw "Cash flow net mismatch: expected $expectedNetFlow, got $($cf.netCashFlow)"
}

$expectedEnding = [decimal]$openingCash + [decimal]$cf.netCashFlow
if ([decimal]$closingCash -ne $expectedEnding) {
    throw "Cash flow ending cash mismatch: expected $expectedEnding, got $closingCash"
}

if ($isReconciled -ne $true -or [decimal]$cf.reconciliationDiscrepancy -ne 0) {
    throw "Cash Flow failed General Ledger reconciliation check!"
}
if ([decimal]$closingCash -ne [decimal]$cf.ledgerClosingCashBalance) {
    throw "Cash Flow Ending ($closingCash) != General Ledger Closing ($($cf.ledgerClosingCashBalance))"
}

Write-Host "`n==========================================================" -ForegroundColor Green
Write-Host "STAGE 4 PHASE D: ALL VERIFICATIONS PASSED SUCCESSFULLY!" -ForegroundColor Green
Write-Host "==========================================================" -ForegroundColor Green
