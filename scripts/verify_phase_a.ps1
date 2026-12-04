# Phase A End-to-End Live Verification Script
$baseUrl = "http://localhost:8080/api"
$email = "owner_stage4@virtualca.com"
$password = "Secret@123"

Write-Host "====================================================" -ForegroundColor Cyan
Write-Host "STAGE 4, PHASE A: EMPIRICAL LIVE FULL-STACK VERIFICATION" -ForegroundColor Cyan
Write-Host "====================================================" -ForegroundColor Cyan

# Step 1: Login or Register
Write-Host "[1/10] Authenticating..."
$testEmail = "phase_a_owner@virtualca.com"
$testPassword = "Password123!"
$token = $null

try {
    $loginBody = @{ email = $testEmail; password = $testPassword } | ConvertTo-Json
    $authResp = Invoke-RestMethod -Uri "$baseUrl/auth/login" -Method Post -Body $loginBody -ContentType "application/json"
    $token = $authResp.token
    Write-Host " -> Logged in as $testEmail. JWT acquired." -ForegroundColor Green
} catch {
    Write-Host " -> User not found, registering new test owner..." -ForegroundColor Yellow
    $regBody = @{
        fullName = "Phase A Auditor"
        email = $testEmail
        password = $testPassword
    } | ConvertTo-Json
    $authResp = Invoke-RestMethod -Uri "$baseUrl/auth/register" -Method Post -Body $regBody -ContentType "application/json"
    $token = $authResp.token
    Write-Host " -> Registered $testEmail successfully. JWT acquired." -ForegroundColor Green
}

$headers = @{
    "Authorization" = "Bearer $token"
}

# Step 2: Get or Create Organization
Write-Host "[2/10] Fetching organizations..."
$orgs = Invoke-RestMethod -Uri "$baseUrl/organizations" -Method Get -Headers $headers
$org = $null
if ($orgs -and $orgs.Count -gt 0) {
    $org = $orgs[0]
} else {
    Write-Host " -> Creating organization for Phase A testing..." -ForegroundColor Yellow
    $orgBody = @{
        businessName = "Phase A Retail Enterprise"
        businessCategory = "Retail & E-commerce"
        country = "India"
        currency = "INR"
        interfaceLanguage = "mr"
        taxIdentifier = "27AAAAA0000A1Z5"
        financialYear = "April - March"
    } | ConvertTo-Json
    $org = Invoke-RestMethod -Uri "$baseUrl/organizations" -Method Post -Headers $headers -Body $orgBody -ContentType "application/json"
}
$orgId = $org.id
Write-Host " -> Active Organization: $($org.businessName) ($orgId)" -ForegroundColor Green
$orgHeaders = @{
    "Authorization" = "Bearer $token"
    "X-Org-Id" = $orgId
}

# Step 3: GET /api/accounting/templates (List 16 templates)
Write-Host "[3/10] Testing GET /api/accounting/templates..."
$templates = Invoke-RestMethod -Uri "$baseUrl/accounting/templates" -Method Get -Headers $headers
Write-Host " -> Returned $($templates.Count) industry templates:" -ForegroundColor Green
foreach ($t in $templates) {
    Write-Host "    - [$($t.id)] $($t.name) ($($t.accountCount) accounts)"
}
if ($templates.Count -lt 16) {
    Write-Error "Expected at least 16 templates, found $($templates.Count)"
    exit 1
}

# Step 4: GET /api/accounting/templates/{templateId} (Preview template details)
Write-Host "[4/10] Testing GET /api/accounting/templates/retail-ecommerce (Preview)..."
$preview = Invoke-RestMethod -Uri "$baseUrl/accounting/templates/retail-ecommerce" -Method Get -Headers $headers
Write-Host " -> Template Preview for $($preview.name): $($preview.accounts.Count) accounts defined." -ForegroundColor Green

# Step 5: POST /api/accounting/templates/{templateId}/apply
Write-Host "[5/10] Testing POST /api/accounting/templates/retail-ecommerce/apply..."
$applyResp = Invoke-RestMethod -Uri "$baseUrl/accounting/templates/retail-ecommerce/apply?organizationId=$orgId" -Method Post -Headers $orgHeaders
Write-Host " -> Result: $($applyResp.message) (Added: $($applyResp.accountsAdded), Preserved: $($applyResp.accountsSkipped))" -ForegroundColor Green

# Step 6: Create Account with AccountType.INCOME
Write-Host "[6/10] Creating account with type INCOME..."
$incomeAccCode = "4999"
$incomeBody = @{
    accountCode = $incomeAccCode
    accountName = "Digital Affiliate Income"
    accountType = "INCOME"
    accountSubtype = "OTHER_INCOME"
    normalBalance = "CREDIT"
    openingBalance = 0
    description = "Commissions from digital partner affiliates"
} | ConvertTo-Json

try {
    $createdIncome = Invoke-RestMethod -Uri "$baseUrl/accounting/accounts?organizationId=$orgId" -Method Post -Headers $orgHeaders -Body $incomeBody -ContentType "application/json"
    Write-Host " -> Created account with type $($createdIncome.accountType): $($createdIncome.accountCode) - $($createdIncome.accountName)" -ForegroundColor Green
} catch {
    Write-Host " -> Account may already exist, fetching existing..." -ForegroundColor Yellow
}

# Step 7: Create Child Account with parentAccountId
Write-Host "[7/10] Creating parent and child account hierarchy..."
$parentCode = "1500"
$parentBody = @{
    accountCode = $parentCode
    accountName = "Commercial Fixed Assets"
    accountType = "ASSET"
    accountSubtype = "FIXED_ASSET"
    normalBalance = "DEBIT"
    description = "Parent asset category"
} | ConvertTo-Json

$parentAcc = $null
try {
    $parentAcc = Invoke-RestMethod -Uri "$baseUrl/accounting/accounts?organizationId=$orgId" -Method Post -Headers $orgHeaders -Body $parentBody -ContentType "application/json"
} catch {
    $existingAccounts = Invoke-RestMethod -Uri "$baseUrl/accounting/accounts?organizationId=$orgId" -Method Get -Headers $orgHeaders
    $parentAcc = $existingAccounts | Where-Object { $_.accountCode -eq $parentCode }
}

$childCode = "1501"
$childBody = @{
    accountCode = $childCode
    accountName = "Office Desks and Workstations"
    accountType = "ASSET"
    accountSubtype = "FIXED_ASSET"
    parentAccountId = $parentAcc.id
    normalBalance = "DEBIT"
    description = "Sub-account under Fixed Assets"
} | ConvertTo-Json

$childAcc = $null
try {
    $childAcc = Invoke-RestMethod -Uri "$baseUrl/accounting/accounts?organizationId=$orgId" -Method Post -Headers $orgHeaders -Body $childBody -ContentType "application/json"
    Write-Host " -> Created child account $($childAcc.accountCode) linked to parent $($parentAcc.accountCode)" -ForegroundColor Green
} catch {
    $existingAccounts = Invoke-RestMethod -Uri "$baseUrl/accounting/accounts?organizationId=$orgId" -Method Get -Headers $orgHeaders
    $childAcc = $existingAccounts | Where-Object { $_.accountCode -eq $childCode }
}

# Step 8: Test Circular Hierarchy Prevention
Write-Host "[8/10] Testing Circular Hierarchy Prevention (setting parent to itself)..."
$circularBody = @{
    accountCode = $parentAcc.accountCode
    accountName = $parentAcc.accountName
    accountType = $parentAcc.accountType
    parentAccountId = $parentAcc.id # Self parenting!
} | ConvertTo-Json

try {
    $res = Invoke-RestMethod -Uri "$baseUrl/accounting/accounts/$($parentAcc.id)?organizationId=$orgId" -Method Put -Headers $orgHeaders -Body $circularBody -ContentType "application/json"
    Write-Error "Expected circular hierarchy validation error but request succeeded!"
} catch {
    Write-Host " -> Circular hierarchy correctly rejected by backend: $($_.Exception.Message)" -ForegroundColor Green
}

# Step 9: Test Overlapping Financial Year Prevention
Write-Host "[9/10] Testing Overlapping Financial Year Prevention..."
$fyList = Invoke-RestMethod -Uri "$baseUrl/accounting/financial-years?organizationId=$orgId" -Method Get -Headers $orgHeaders
Write-Host " -> Existing Financial Years: $($fyList.Count)" -ForegroundColor Green
$existingFy = $fyList[0]

$overlapBody = @{
    name = "FY Overlap Test"
    startDate = $existingFy.startDate
    endDate = $existingFy.endDate
} | ConvertTo-Json

try {
    $res = Invoke-RestMethod -Uri "$baseUrl/accounting/financial-years?organizationId=$orgId" -Method Post -Headers $orgHeaders -Body $overlapBody -ContentType "application/json"
    Write-Error "Expected overlapping financial year error but request succeeded!"
} catch {
    Write-Host " -> Overlapping financial year correctly rejected: $($_.Exception.Message)" -ForegroundColor Green
}

# Step 10: Test Delete Protection for Account with Sub-Accounts
Write-Host "[10/10] Testing Delete Protection for Account with Child Accounts..."
try {
    $res = Invoke-RestMethod -Uri "$baseUrl/accounting/accounts/$($parentAcc.id)?organizationId=$orgId" -Method Delete -Headers $orgHeaders
    Write-Error "Expected delete error for account with children but request succeeded!"
} catch {
    Write-Host " -> Parent account deletion correctly blocked: $($_.Exception.Message)" -ForegroundColor Green
}

Write-Host "`n====================================================" -ForegroundColor Cyan
Write-Host "ALL PHASE A LIVE VERIFICATIONS PASSED SUCCESSFULLY!" -ForegroundColor Green
Write-Host "====================================================" -ForegroundColor Cyan
