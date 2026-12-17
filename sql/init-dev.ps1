# For a new local development database only. See README.md for setup.
[CmdletBinding()]
param(
    [ValidatePattern('^feiying_dev(_[a-z0-9]+)?$')]
    [string]$Database = 'feiying_dev',
    [ValidateRange(1, 65535)]
    [int]$Port = 3306,
    [string]$User = 'root'
)
$ErrorActionPreference = 'Stop'
$mysql = (Get-Command mysql -CommandType Application -ErrorAction Stop).Source
if (-not $env:DB_PASSWORD) { throw 'Set DB_PASSWORD in the current terminal before running this script.' }

# The 20260904 migrations and nullable phone column are already in the base schema.
# The guide QR migration references the official article column.
$files = @(
    'ry_20250522.sql'
    'feiying_schema.sql'
    'feiying_menu.sql'
    'feiying_migration_20260905_commerce.sql'
    'feiying_migration_20260906_admin_session.sql'
    'feiying_migration_20260906_footprint.sql'
    'feiying_migration_20260906_notice_dict.sql'
    'feiying_migration_20260913_wechat.sql'
    'feiying_migration_20260916_equipment_video.sql'
    'feiying_migration_20260919_activity_end_place.sql'
    'feiying_migration_20260919_activity_gallery.sql'
    'feiying_migration_20260919_activity_notices.sql'
    'feiying_migration_20260919_official_article.sql'
    'feiying_migration_20260919_guide_qr.sql'
    'feiying_migration_20260919_member_care.sql'
    'feiying_migration_20260919_rich_content.sql'
    'feiying_migration_20260919_route_overview.sql'
    'feiying_migration_20260919_signup_companions.sql'
    'feiying_migration_20260920_activity_waypoints.sql'
    'feiying_migration_20260920_companion_identity.sql'
    'feiying_migration_20260923_operations.sql'
    'feiying_migration_20260924_scope.sql'
    'feiying_migration_20260926_activity_schedule.sql'
    'feiying_migration_20260926_remaining_scope.sql'
    'feiying_migration_20260927_design_commerce.sql'
    'feiying_migration_20260928_activity_recruit_closure.sql'
    'feiying_migration_20260928_desert_category.sql'
    'feiying_migration_20260928_member_password.sql'
    'feiying_migration_20260928_signup_refund.sql'
    'feiying_migration_20261004_activity_draft.sql'
    'feiying_migration_20261028_historical_reviews.sql'
    'feiying_migration_20261029_official_shares.sql'
    'feiying_migration_20261031_review_completion.sql'
    'feiying_migration_20261102_business_features.sql'
    'feiying_migration_20261104_risk_notice.sql'
    'feiying_migration_20261105_content_features.sql'
    'feiying_migration_20261105_discover_feature.sql'
    'feiying_migration_20261107_short_drive_category.sql'
    'feiying_migration_20261202_member_nickname.sql'
    'feiying_migration_20261203_member_brand.sql'
    'feiying_migration_20261203_member_brand_correction.sql'
    'feiying_migration_20261206_referral_rate.sql'
    'feiying_migration_20261209_payment_merchant.sql'
)

# Load all inputs first. Run a single batch without --force so CREATE DATABASE
# stops the client before any schema script can run against an existing DB.
$batch = @("CREATE DATABASE $Database CHARACTER SET utf8mb4;", "USE $Database;")
foreach ($file in $files) {
    $batch += [IO.File]::ReadAllText((Join-Path $PSScriptRoot $file), [Text.Encoding]::UTF8)
}
$previousPassword = $env:MYSQL_PWD
$previousEncoding = $OutputEncoding
try {
    $env:MYSQL_PWD = $env:DB_PASSWORD
    $OutputEncoding = [Text.UTF8Encoding]::new($false)
    ($batch -join "`n") | & $mysql --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$Port" "--user=$User" --default-character-set=utf8mb4 --batch --silent
    if ($LASTEXITCODE -ne 0) { throw 'Initialization stopped. Inspect the MySQL error before trying a fresh database name.' }
    Write-Host "Initialized $Database from $($files.Count) SQL files."
} finally {
    $env:MYSQL_PWD = $previousPassword
    $OutputEncoding = $previousEncoding
}
