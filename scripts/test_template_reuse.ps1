$baseUrl = "http://localhost:8080/api"
$loginBody = @{ email = "phase_a_owner@virtualca.com"; password = "Password123!" } | ConvertTo-Json
$authResp = Invoke-RestMethod -Uri "$baseUrl/auth/login" -Method Post -Body $loginBody -ContentType "application/json"
$token = $authResp.token
$headers = @{ "Authorization" = "Bearer $token" }
$orgs = Invoke-RestMethod -Uri "$baseUrl/organizations" -Method Get -Headers $headers
$orgId = $orgs[0].id
$orgHeaders = @{ "Authorization" = "Bearer $token"; "X-Org-Id" = $orgId }

Write-Host "Applying IT & Software template to organization with existing accounts..."
$applyResp = Invoke-RestMethod -Uri "$baseUrl/accounting/templates/it-software/apply?organizationId=$orgId" -Method Post -Headers $orgHeaders
Write-Host "Result:" -ForegroundColor Green
$applyResp | Format-List

