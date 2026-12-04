# Phase E End-to-End Verification Script
$ErrorActionPreference = 'Stop'

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host "VIRTUAL CA - STAGE 4 PHASE E END-TO-END VERIFICATION" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

$baseUrl = "http://localhost:8080"
$amp = [char]38
$runTag = Get-Random -Minimum 10000 -Maximum 99999

# 1. Login
Write-Host "`n[1] Authenticating as Organization Owner..." -ForegroundColor Yellow
$loginPayload = @{
    email = "phase_a_owner@virtualca.com"
    password = "Password123!"
} | ConvertTo-Json

$loginUrl = $baseUrl + "/api/auth/login"
$loginRes = Invoke-RestMethod -Uri $loginUrl -Method Post -Body $loginPayload -ContentType "application/json"
$token = $loginRes.token
$orgId = $loginRes.organizationIds[0]
Write-Host "Authenticated! Org ID: $orgId" -ForegroundColor Green

$headers = @{
    "Authorization" = "Bearer " + $token
    "X-Org-Id" = $orgId
    "Content-Type" = "application/json"
}

# 2. Test Customer Creation (Auto-generated code, companyName, openingBalance)
Write-Host "`n[2] Creating Customer with auto-generated code, companyName, and openingBalance..." -ForegroundColor Yellow
$cust1Payload = @{
    name = "Acme Retail Superstore $runTag"
    companyName = "Acme Retail Pvt Ltd"
    contactPerson = "Rajesh Gupta"
    email = "rajesh.$runTag@acmeretail.in"
    phone = "+91 9820011223"
    country = "India"
    state = "Maharashtra"
    currency = "INR"
    creditLimit = 100000.00
    openingBalance = 1500.00
    paymentTerms = "Net 30"
    billingAddress = "Plot 42, MIDC Andheri East, Mumbai"
} | ConvertTo-Json

$custCreateUrl = $baseUrl + "/api/accounting/customers?organizationId=" + $orgId
$cust1 = Invoke-RestMethod -Uri $custCreateUrl -Method Post -Headers $headers -Body $cust1Payload
Write-Host "Customer created: code=$($cust1.customerCode), company=$($cust1.companyName), openingBalance=$($cust1.openingBalance), outstanding=$($cust1.outstandingBalance)" -ForegroundColor Green

if ($cust1.companyName -ne "Acme Retail Pvt Ltd" -or [decimal]$cust1.openingBalance -ne 1500.00) {
    Write-Host "Customer companyName or openingBalance mismatch!" -ForegroundColor Red
    exit 1
}

# 3. Test Customer Code and Email Uniqueness
Write-Host "`n[3] Testing Customer Code & Duplicate Email Prevention..." -ForegroundColor Yellow
$randomCode = "CUST-" + $runTag
$cust2Payload = @{
    customerCode = $randomCode
    name = "Oberoi Grand Hospitality $runTag"
    companyName = "Oberoi Hotels Ltd"
    contactPerson = "Vikram Oberoi"
    email = "procurement.$runTag@oberoi.com"
    phone = "+91 9988776655"
    country = "India"
    state = "Delhi"
    creditLimit = 250000.00
    openingBalance = 0.00
    paymentTerms = "Net 15"
} | ConvertTo-Json

$cust2 = Invoke-RestMethod -Uri $custCreateUrl -Method Post -Headers $headers -Body $cust2Payload
Write-Host "Created custom coded customer: $($cust2.customerCode)" -ForegroundColor Green

$duplicateCaught = $false
try {
    Invoke-RestMethod -Uri $custCreateUrl -Method Post -Headers $headers -Body $cust2Payload
} catch {
    $duplicateCaught = $true
    Write-Host "Duplicate customer prevented successfully!" -ForegroundColor Green
}

if (-not $duplicateCaught) {
    Write-Host "Expected duplicate customer error but succeeded!" -ForegroundColor Red
    exit 1
}

# 4. Test Customer Pagination and Search
Write-Host "`n[4] Testing Customer Search and Pagination..." -ForegroundColor Yellow
$searchUrl = $baseUrl + "/api/accounting/customers?organizationId=" + $orgId + $amp + "search=Oberoi" + $amp + "page=0" + $amp + "size=10"
$pagedCust = Invoke-RestMethod -Uri $searchUrl -Method Get -Headers $headers
Write-Host "Paged search returned $($pagedCust.content.Count) items out of $($pagedCust.totalElements) total." -ForegroundColor Green

# 5. Test Supplier Creation
Write-Host "`n[5] Creating Supplier..." -ForegroundColor Yellow
$supp1Payload = @{
    name = "Tata Steel Distributors Ltd $runTag"
    companyName = "Tata Steel Marketing"
    contactPerson = "Anil Kulkarni"
    email = "supplies.$runTag@tatasteel.com"
    phone = "+91 2266778899"
    country = "India"
    state = "Maharashtra"
    currency = "INR"
    openingBalance = 2500.00
    paymentTerms = "Net 45"
    address = "Bombay House, Fort, Mumbai"
} | ConvertTo-Json

$suppCreateUrl = $baseUrl + "/api/accounting/suppliers?organizationId=" + $orgId
$supp1 = Invoke-RestMethod -Uri $suppCreateUrl -Method Post -Headers $headers -Body $supp1Payload
Write-Host "Supplier created with code: $($supp1.supplierCode), company=$($supp1.companyName), openingBalance=$($supp1.openingBalance)" -ForegroundColor Green

# 6. Test Customer Ledger API
Write-Host "`n[6] Fetching Customer Ledger Statement..." -ForegroundColor Yellow
$custLedgerUrl = $baseUrl + "/api/accounting/customers/" + $cust1.id + "/ledger?organizationId=" + $orgId
$custLedger = Invoke-RestMethod -Uri $custLedgerUrl -Method Get -Headers $headers
Write-Host "Customer Ledger: Party=$($custLedger.partyName), Opening=$($custLedger.openingBalance), Closing=$($custLedger.closingBalance)" -ForegroundColor Green

# 7. Test Customer Status Toggle
Write-Host "`n[7] Testing Status Toggle (Deactivate / Activate)..." -ForegroundColor Yellow
$deactUrl = $baseUrl + "/api/accounting/customers/" + $cust1.id + "/status?organizationId=" + $orgId + $amp + "active=false"
$deact = Invoke-RestMethod -Uri $deactUrl -Method Post -Headers $headers
Write-Host "Customer deactivated: active = $($deact.active)" -ForegroundColor Green

$reactUrl = $baseUrl + "/api/accounting/customers/" + $cust1.id + "/status?organizationId=" + $orgId + $amp + "active=true"
$react = Invoke-RestMethod -Uri $reactUrl -Method Post -Headers $headers
Write-Host "Customer reactivated: active = $($react.active)" -ForegroundColor Green

# 8. Test Accounting Dashboard Summary
Write-Host "`n[8] Testing Accounting Dashboard Summary..." -ForegroundColor Yellow
$dashUrl = $baseUrl + "/api/accounting/dashboard?organizationId=" + $orgId
$dash = Invoke-RestMethod -Uri $dashUrl -Method Get -Headers $headers
Write-Host "Dashboard Summary:" -ForegroundColor Green
Write-Host "  - Total Income: $($dash.totalIncome)"
Write-Host "  - Total Expenses: $($dash.totalExpenses)"
Write-Host "  - Net Profit/Loss: $($dash.netProfitOrLoss)"
Write-Host "  - Total Assets: $($dash.totalAssets)"
Write-Host "  - Total Liabilities: $($dash.totalLiabilities)"
Write-Host "  - Total Equity: $($dash.totalEquity)"
Write-Host "  - Cash Balance: $($dash.cashBalance)"
Write-Host "  - Bank Balance: $($dash.bankBalance)"
Write-Host "  - Cash and Bank Total: $($dash.cashAndBankBalance)"
Write-Host "  - Receivables: $($dash.accountsReceivable)"
Write-Host "  - Payables: $($dash.accountsPayable)"
Write-Host "  - Trial Balance Balanced: $($dash.trialBalanceBalanced)"

if (([decimal]$dash.cashBalance + [decimal]$dash.bankBalance) -ne [decimal]$dash.cashAndBankBalance) {
    Write-Host "Cash + Bank balance mismatch!" -ForegroundColor Red
    exit 1
}

# 9. Test CSV, Excel (.xlsx), and PDF Export Endpoints
Write-Host "`n[9] Testing CSV, Excel (.xlsx), and PDF Export Endpoints..." -ForegroundColor Yellow

$exportHeaders = @{
    "Authorization" = "Bearer " + $token
    "X-Org-Id" = $orgId
}

$exportEndpoints = @(
    "chart-of-accounts",
    "journal-entries",
    "vouchers",
    "trial-balance",
    "profit-loss",
    "balance-sheet",
    "cash-flow",
    "customers",
    "suppliers"
)

$tempDir = Join-Path $env:TEMP "virtualca_export_check"
New-Item -ItemType Directory -Force -Path $tempDir | Out-Null

foreach ($ep in $exportEndpoints) {
    # CSV
    $csvUrl = $baseUrl + "/api/accounting/export/" + $ep + "?organizationId=" + $orgId + $amp + "format=csv"
    $csv = Invoke-RestMethod -Uri $csvUrl -Method Get -Headers $exportHeaders
    $lineCount = ($csv -split "`n").Count

    # XLSX
    $xlsxFile = Join-Path $tempDir "$ep.xlsx"
    $xlsxUrl = $baseUrl + "/api/accounting/export/" + $ep + "?organizationId=" + $orgId + $amp + "format=xlsx"
    Invoke-WebRequest -Uri $xlsxUrl -Method Get -Headers $exportHeaders -OutFile $xlsxFile | Out-Null
    $xlsxBytes = [System.IO.File]::ReadAllBytes($xlsxFile)
    if ($xlsxBytes[0] -ne 0x50 -or $xlsxBytes[1] -ne 0x4B) {
        Write-Host "Invalid XLSX signature for $ep" -ForegroundColor Red
        exit 1
    }

    # PDF
    $pdfFile = Join-Path $tempDir "$ep.pdf"
    $pdfUrl = $baseUrl + "/api/accounting/export/" + $ep + "?organizationId=" + $orgId + $amp + "format=pdf"
    Invoke-WebRequest -Uri $pdfUrl -Method Get -Headers $exportHeaders -OutFile $pdfFile | Out-Null
    $pdfBytes = [System.IO.File]::ReadAllBytes($pdfFile)
    $pdfSig = [System.Text.Encoding]::ASCII.GetString($pdfBytes, 0, 5)
    if ($pdfSig -ne "%PDF-") {
        Write-Host "Invalid PDF signature for $ep ($pdfSig)" -ForegroundColor Red
        exit 1
    }

    Write-Host "Export '$ep': CSV=$lineCount lines, XLSX=$($xlsxBytes.Length) bytes, PDF=$($pdfBytes.Length) bytes" -ForegroundColor Green
}

# Test General Ledger Export for account 1010 in CSV, XLSX, PDF
$accListUrl = $baseUrl + "/api/accounting/accounts?organizationId=" + $orgId
$accList = Invoke-RestMethod -Uri $accListUrl -Method Get -Headers $headers
$cashAcc = $accList | Where-Object { $_.accountCode -eq "1010" } | Select-Object -First 1
if ($cashAcc) {
    $glBase = $baseUrl + "/api/accounting/export/general-ledger/" + $cashAcc.id + "?organizationId=" + $orgId
    $glCsv = Invoke-RestMethod -Uri ($glBase + $amp + "format=csv") -Method Get -Headers $exportHeaders
    $glLineCount = ($glCsv -split "`n").Count

    $glXlsx = Join-Path $tempDir "gl.xlsx"
    Invoke-WebRequest -Uri ($glBase + $amp + "format=xlsx") -Method Get -Headers $exportHeaders -OutFile $glXlsx | Out-Null
    $glPdf = Join-Path $tempDir "gl.pdf"
    Invoke-WebRequest -Uri ($glBase + $amp + "format=pdf") -Method Get -Headers $exportHeaders -OutFile $glPdf | Out-Null

    Write-Host "Export 'general-ledger': CSV=$glLineCount lines, XLSX=$((Get-Item $glXlsx).Length) bytes, PDF=$((Get-Item $glPdf).Length) bytes" -ForegroundColor Green
}

Remove-Item -Recurse -Force $tempDir -ErrorAction SilentlyContinue

Write-Host "`n==========================================================" -ForegroundColor Cyan
Write-Host "ALL STAGE 4 PHASE E VERIFICATION CHECKS PASSED!" -ForegroundColor Green
Write-Host "==========================================================" -ForegroundColor Cyan
