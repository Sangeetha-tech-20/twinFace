param(
    [string]$AppPassword = "ChangeMeForLocalOnly123!"
)

$mysql = "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"
$rootPassword = Read-Host "Enter MySQL root password" -AsSecureString
$ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($rootPassword)
$plainPassword = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
[Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)

$sql = @"
CREATE DATABASE IF NOT EXISTS twinspace CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'twinspace_app'@'localhost' IDENTIFIED BY '$AppPassword';
ALTER USER 'twinspace_app'@'localhost' IDENTIFIED BY '$AppPassword';
GRANT ALL PRIVILEGES ON twinspace.* TO 'twinspace_app'@'localhost';
FLUSH PRIVILEGES;
"@

$escapedPassword = $plainPassword.Replace('"', '\"')
$sql | & $mysql "-uroot" "-p$escapedPassword"

if ($LASTEXITCODE -ne 0) {
    throw "MySQL setup failed. Verify the root password and MySQL service."
}

Write-Output "TwinSpace MySQL database and application user are ready."
